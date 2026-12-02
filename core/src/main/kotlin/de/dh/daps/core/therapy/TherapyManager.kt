package de.dh.daps.core.therapy

import android.content.Intent
import android.util.Log
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.BgBlock
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.CurrentTherapySettings
import de.dh.daps.common.domain.model.therapy.DayProfileTimeline
import de.dh.daps.common.domain.model.therapy.DeferredBolus
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinHistory
import de.dh.daps.common.domain.model.therapy.InsulinProfile
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.ScheduledTherapyAdjustment
import de.dh.daps.common.domain.model.therapy.TherapyAdjustment
import de.dh.daps.common.domain.model.therapy.TherapySnapshot
import de.dh.daps.common.domain.model.therapy.toOverlay
import de.dh.daps.common.domain.model.therapy.toOverlayOrNull
import de.dh.daps.common.domain.pump.BolusDeliveryState
import de.dh.daps.common.domain.pump.BolusStatus
import de.dh.daps.common.infrastructure.SystemWakeService
import de.dh.daps.common.infrastructure.WakeupHandler
import de.dh.daps.core.aps.DeferredBolusUpdate
import de.dh.daps.core.pump.PumpManager
import de.dh.daps.core.repository.TherapyRepository
import de.dh.daps.core.repository.TreatmentRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlin.math.round
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Represents an active lock on therapy-related operations.
 * This lock must be held and passed to critical functions in [TherapyManager].
 */
data class TreatmentLock(val tag: String)

sealed class LockResult {
    data object Success : LockResult()
    data class Busy(val owner: String) : LockResult()
}

/**
 * Central manager for all therapy-related operations and decisions in the APS system.
 *
 * This class serves as the main interface for both the automated system (APS Core) and the user
 * interface to execute treatments and manage therapy settings.
 *
 * ### Functional Areas:
 * - **Therapy Settings Management**: Access and modification of insulin profiles, factors (ISF, CR),
 *   basal rates, and blood glucose targets.
 * - **Insulin Delivery**: Execution of bolus and temporary basal rate commands via the [PumpManager].
 * - **Job Management**: Coordination and cleanup of pending insulin delivery tasks.
 *
 * ### Locking System (Concurrency Protection):
 * To prevent race conditions and conflicting treatments (e.g., the system setting a basal rate
 * while the user is delivering a bolus), critical functions require a [TreatmentLock].
 *
 * Callers must acquire this lock via [tryAcquire]. If successful, they receive a [TreatmentLock]
 * token that must be passed to all critical methods. These methods verify the lock's validity
 * via [checkLock] before execution.
 */
class TherapyManager(
    private val therapyRepository: TherapyRepository,
    private val treatmentRepository: TreatmentRepository,
    private val pumpManager: PumpManager,
    private val scope: CoroutineScope,
    private val wakeService: SystemWakeService? = null
) {
    private val mutex = Mutex()
    private val executionMutex = Mutex()
    private var currentExecutionOwner: String? = null

    private var initScope: CoroutineScope? = null

    /**
     * Flow of current therapy settings ([CurrentTherapySettings]).
     *
     * **Emission Behavior (When does it emit?):**
     * - Emits a new [CurrentTherapySettings] object whenever therapy settings, insulin profiles,
     *   or alert profiles are updated in the database.
     * - Emits the latest value immediately upon subscription (if valid settings exist).
     *
     * **Waiting / Suspension Behavior (When does it suspend/wait?):**
     * - Filters out `null` values (`mapNotNull`). If no valid therapy settings exist in the database
     *   yet (e.g., during app startup before settings are initialized), the Flow emits nothing and waits.
     * - After emitting the current state, collectors suspend and wait until a new update to therapy
     *   settings is persisted.
     */
    val currentTherapySettings: Flow<CurrentTherapySettings> = therapyRepository.currentTherapySettingsNotNull

    /**
     * Hot [StateFlow] representing the current self-contained [TherapySnapshot].
     *
     * Combines [TherapyRepository.currentTherapySettings] and
     * [TherapyRepository.allScheduledTherapyAdjustments] into a complete snapshot including
     * day profiles and active overlays.
     *
     * **Emission Behavior (When does it emit?):**
     * - Emits a new [TherapySnapshot] whenever therapy settings (active profile, ISF, CR, target BG,
     *   alert profile) or scheduled therapy adjustments (temporary overrides, temp basal rates) change.
     * - As a [StateFlow], it retains the latest value in `.value` and immediately emits it to any new collector.
     * - Emits `null` as the initial value if therapy settings are not yet available in the database.
     * - Only emits distinct values (consecutive duplicate snapshots are deduplicated).
     *
     * **Waiting / Suspension Behavior (When does it suspend/wait?):**
     * - Runs eagerly in [scope] (`SharingStarted.Eagerly`), updating in the background even with no active collectors.
     * - If therapy settings have not been loaded yet, collectors will receive `null` initially rather than suspending.
     * - Collectors suspend and wait after receiving a value until a new, distinct snapshot is produced.
     */
    val therapySnapshot: StateFlow<TherapySnapshot?> = combine(
        therapyRepository.currentTherapySettings,
        therapyRepository.allScheduledTherapyAdjustments
    ) { currentSettings, scheduledAdjustments ->
        if (currentSettings == null) {
            return@combine null
        }
        val dayProfile = DayProfileTimeline.create(
            insulinProfile = currentSettings.insulinProfile,
            defaultBgBlocks = currentSettings.defaultBgBlocks
        )
        val overlays = listOfNotNull(currentSettings.toOverlayOrNull()) + scheduledAdjustments.map { it.toOverlay() }
        TherapySnapshot(
            insulinProfileName = currentSettings.insulinProfile.name,
            activeInsulinProfileId = currentSettings.insulinProfile.id,
            insulinSettings = currentSettings.insulinProfile.insulinSettings,
            dayProfile = dayProfile,
            defaultAlertProfile = currentSettings.defaultAlertProfile,
            activeOverlays = overlays
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    /**
     * [Flow] emitting non-null [TherapySnapshot]s, filtering out any initial or transient `null` states.
     *
     * **Emission Behavior (When does it emit?):**
     * - Emits a valid [TherapySnapshot] whenever [therapySnapshot] updates with a non-null value.
     * - Emits immediately upon collection if [therapySnapshot] currently holds a valid non-null snapshot.
     *
     * **Waiting / Suspension Behavior (When does it suspend/wait?):**
     * - Filters out `null` values (`filterNotNull`).
     * - If [therapySnapshot] is currently `null` (e.g., during app startup before settings are loaded from the database),
     *   the Flow emits nothing and collectors suspend until valid therapy settings become available.
     * - After emitting a snapshot, collectors suspend and wait until the next non-null snapshot update.
     */
    val therapySnapshotNotNull: Flow<TherapySnapshot> = therapySnapshot.filterNotNull()

    /**
     * Wires up the therapy manager with external components, sync history.
     */
    suspend fun startInitialization() {
        stop()
        val currentScope = CoroutineScope(scope.coroutineContext + SupervisorJob())
        initScope = currentScope

        pumpManager.setOnHistoryUpdateListener { history ->
            updatePumpHistory(history)
        }

        pumpManager.setOnBolusStatusUpdateListener { bolusStatus ->
            updateBolusStatus(bolusStatus)
        }

        pumpManager.requestSync()

        wakeService?.registerHandler(WAKEUP_TAG_ADJUSTMENT, object : WakeupHandler {
            override fun onWakeup(wakeupId: UInt?, intent: Intent?) {
                currentScope.launch {
                    checkAndApplyTherapyAdjustmentTiming()
                }
            }
        })

        checkAndApplyTherapyAdjustmentTiming()

        currentScope.launch {
            combine(
                currentTherapySettings.map { it.insulinProfile },
                pumpManager.activeInsulinPump
            ) { profile, activePump ->
                if (activePump != null) profile to activePump else null
            }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { (effectiveProfile, _) ->
                    pumpManager.setTargetProfile(effectiveProfile)
                }
        }
    }

    fun stop() {
        initScope?.cancel()
        initScope = null
        pumpManager.setOnHistoryUpdateListener {}
        pumpManager.setOnBolusStatusUpdateListener {}
        wakeService?.cancelWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_START)
        wakeService?.cancelWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_END)
        wakeService?.unregisterHandler(WAKEUP_TAG_ADJUSTMENT)
    }

    suspend fun checkAndApplyTherapyAdjustmentTiming() {
        mutex.withLock {
            var currentSettings = runCatching { getCurrentTherapySettings() }.getOrNull() ?: return@withLock
            val now = Timestamp.now()

            // 1. Check active therapy adjustment expiration & wakeups
            val activeEndTime = currentSettings.adjustmentEndTime
            if (activeEndTime != null && now >= activeEndTime) {
                // Adjustment expired -> reset to neutral / standard
                therapyRepository.updateCurrentTherapySettings(
                    insulinProfileId = currentSettings.insulinProfile.id,
                    defaultBgBlocks = currentSettings.defaultBgBlocks,
                    insulinAdjustmentPercentage = 0,
                    targetBgOverride = null,
                    lowThresholdOverride = null,
                    alertProfileOverrideId = null,
                    adjustmentHint = null,
                    adjustmentEndTime = null
                )
                wakeService?.cancelWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_END)
                Log.d(TAG, "Therapy adjustment expired and reset to neutral")
                currentSettings = getCurrentTherapySettings()
            } else if (activeEndTime != null && now < activeEndTime) {
                // Adjustment is active -> schedule end wakeup
                wakeService?.scheduleWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_END, activeEndTime)
                Log.d(TAG, "Therapy adjustment is active, scheduled end wakeup for $activeEndTime")
            } else {
                // No active adjustment with end time -> cancel active end wakeup
                wakeService?.cancelWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_END)
            }

            // 2. Check scheduled therapy adjustment timing, transition & wakeups
            val scheduled = runCatching { getScheduledTherapyAdjustment() }.getOrNull()
            if (scheduled != null) {
                if (now >= scheduled.endTime) {
                    // Scheduled adjustment expired before activation -> remove
                    therapyRepository.deleteAllScheduledTherapyAdjustments()
                    wakeService?.cancelWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_START)
                    Log.d(TAG, "Scheduled therapy adjustment expired before activation and was removed")
                } else if (now >= scheduled.startTime) {
                    // Start time reached -> activate scheduled adjustment as current adjustment
                    therapyRepository.updateCurrentTherapySettings(
                        insulinProfileId = currentSettings.insulinProfile.id,
                        defaultBgBlocks = currentSettings.defaultBgBlocks,
                        insulinAdjustmentPercentage = scheduled.percentage,
                        targetBgOverride = scheduled.targetBgOverride,
                        lowThresholdOverride = scheduled.lowThresholdOverride,
                        alertProfileOverrideId = scheduled.alertProfileOverrideId,
                        adjustmentHint = scheduled.adjustmentHint,
                        adjustmentEndTime = scheduled.endTime
                    )
                    therapyRepository.deleteAllScheduledTherapyAdjustments()
                    wakeService?.cancelWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_START)
                    wakeService?.scheduleWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_END, scheduled.endTime)
                    Log.d(TAG, "Scheduled therapy adjustment activated (valid until ${scheduled.endTime})")
                } else {
                    // Scheduled adjustment is pending in the future -> schedule start wakeup
                    wakeService?.scheduleWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_START, scheduled.startTime)
                    Log.d(TAG, "Scheduled therapy adjustment pending, scheduled start wakeup for ${scheduled.startTime}")
                }
            } else {
                // No scheduled adjustment pending -> cancel start wakeup
                wakeService?.cancelWakeup(WAKEUP_TAG_ADJUSTMENT, WAKEUP_ID_START)
            }
        }
    }

    // -----------------------------------------------------------------------------------------
    // --- Section: Therapy Settings Management ---
    // -----------------------------------------------------------------------------------------

    suspend fun getCurrentTherapySettings(): CurrentTherapySettings = therapyRepository.getCurrentTherapySettings()

    /**
     * Returns the current self-contained [TherapySnapshot] containing the 24-hour day profile timeline
     * and any currently active or scheduled overlays.
     * Waits for the first non-null value with the given timeout.
     *
     * @param timeout Maximum duration in milliseconds to wait for the snapshot to be loaded from database.
     * @return The active [TherapySnapshot].
     * @throws kotlinx.coroutines.TimeoutCancellationException if no valid therapy snapshot is emitted within [timeout].
     */
    suspend fun getTherapySnapshot(timeout: Duration = 10_000L.milliseconds): TherapySnapshot {
        return withTimeout(timeout) {
            therapySnapshotNotNull.first()
        }
    }

    /**
     * Gets the planned basal rate at the given timestamp.
     */
    suspend fun getBasalPerHour(timestamp: Timestamp): InsulinAmount =
        getTherapySnapshot().getSettingsAt(timestamp).basalRate

    /**
     * Gets the carbohydrate to insulin ratio to be used for calculations at the given timestamp.
     * The CR is a measure of how many grams of carbohydrates are covered by one unit of insulin.
     * Unit: Grams of carbs.
     */
    suspend fun getCrFactor(timestamp: Timestamp): Double =
        getTherapySnapshot().getSettingsAt(timestamp).cr

    /**
     * Gets the insulin sensitivity factor to be used for calculations for the given timestamp.
     * The ISF (sometimes also called the correction factor, CF) is a measure of how much a single
     * unit of insulin lowers blood glucose levels.
     * Unit: Blood glucose delta.
     */
    suspend fun getIsfFactor(timestamp: Timestamp = Timestamp.now()): BgDelta =
        getTherapySnapshot().getSettingsAt(timestamp).isf

    suspend fun getBgSettings(timestamp: Timestamp = Timestamp.now()): Pair<BgValue, BgValue> {
        val settings = getTherapySnapshot().getSettingsAt(timestamp)
        return Pair(settings.targetBg, settings.lowThreshold)
    }

    /**
     * Gets the maximum target BG and maximum low threshold BG settings within the given time interval [from, to].
     */
    suspend fun getMaxBgSettings(from: Timestamp, to: Timestamp): Pair<BgValue, BgValue> {
        return getTherapySnapshot().getMaxBgSettings(from, to)
    }

    suspend fun updateDefaultBgBlocks(blocks: List<BgBlock>) {
        mutex.withLock {
            val currentSettings = getCurrentTherapySettings()
            therapyRepository.updateCurrentTherapySettings(
                insulinProfileId = currentSettings.insulinProfile.id,
                defaultBgBlocks = blocks,
                insulinAdjustmentPercentage = currentSettings.insulinAdjustmentPercentage,
                targetBgOverride = currentSettings.targetBgOverride,
                lowThresholdOverride = currentSettings.lowThresholdOverride,
                alertProfileOverrideId = currentSettings.alertProfileOverrideId,
                adjustmentHint = currentSettings.adjustmentHint,
                adjustmentEndTime = currentSettings.adjustmentEndTime
            )
        }
    }

    suspend fun getPumpInsulinType(): InsulinType {
        val activePump = pumpManager.activeInsulinPump.value ?: pumpManager.insulinPump
        val insulinTypeId = activePump?.insulinConfig?.value?.insulinTypeId
        val allTypes = treatmentRepository.getAllInsulinTypes()
        if (!insulinTypeId.isNullOrBlank()) {
            val type = allTypes.firstOrNull { it.id == insulinTypeId }
            if (type != null) {
                return type
            }
        }
        return allTypes.firstOrNull() ?: throw IllegalStateException("No insulin type configured in database")
    }

    suspend fun getPumpCapabilities() = pumpManager.insulinPump?.pumpCapabilities?.value

    /**
     * Observes all available insulin types.
     */
    fun observeInsulinTypes(): Flow<List<InsulinType>> = treatmentRepository.observeInsulinTypes()

    /**
     * Observes the currently configured [InsulinType] of the active pump.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observePumpInsulinType(): Flow<InsulinType> {
        return pumpManager.activeInsulinPump.flatMapLatest { activePump ->
            val typeIdFlow = activePump?.insulinConfig?.map { it.insulinTypeId } ?: flowOf(null)
            combine(
                typeIdFlow,
                treatmentRepository.observeInsulinTypes()
            ) { typeId, allTypes ->
                if (!typeId.isNullOrBlank()) {
                    allTypes.firstOrNull { it.id == typeId }
                } else null
            }
        }.map { type ->
            type ?: treatmentRepository.getAllInsulinTypes().firstOrNull()
            ?: throw IllegalStateException("No insulin type configured in database")
        }
    }

    /**
     * Gets all available insulin types.
     */
    suspend fun getAllInsulinTypes(): List<InsulinType> = treatmentRepository.getAllInsulinTypes()

    /**
     * Adds or updates an insulin type.
     */
    suspend fun addInsulinType(insulinType: InsulinType) {
        treatmentRepository.insertOrUpdateInsulinType(insulinType)
    }

    /**
     * Checks if an insulin type is currently in use (either set on the active pump or present in history).
     */
    suspend fun isInsulinTypeInUse(insulinTypeId: String): Boolean {
        val activePump = pumpManager.activeInsulinPump.value ?: pumpManager.insulinPump
        val isUsedInPump = activePump?.insulinConfig?.value?.insulinTypeId == insulinTypeId
        val isUsedInHistory = treatmentRepository.isInsulinTypeUsedInHistory(insulinTypeId)
        return isUsedInPump || isUsedInHistory
    }

    /**
     * Observes IDs of insulin types currently in use (either set on active pump or present in history).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeUsedInsulinTypeIds(): Flow<Set<String>> {
        return pumpManager.activeInsulinPump.flatMapLatest { activePump ->
            val pumpTypeFlow = activePump?.insulinConfig?.map { it.insulinTypeId } ?: flowOf(null)
            combine(
                treatmentRepository.observeUsedInsulinTypeIds(),
                pumpTypeFlow
            ) { historyUsedIds, pumpTypeId ->
                if (!pumpTypeId.isNullOrBlank()) {
                    historyUsedIds + pumpTypeId
                } else {
                    historyUsedIds
                }
            }
        }
    }

    /**
     * Deletes an insulin type if allowed (not in use on pump or in history, and not the last type)
     * and strips it from all insulin profiles.
     */
    suspend fun deleteInsulinType(insulinType: InsulinType) {
        if (isInsulinTypeInUse(insulinType.id)) {
            throw IllegalStateException("Insulin type '${insulinType.name}' cannot be deleted because it is currently in use.")
        }
        val allTypes = treatmentRepository.getAllInsulinTypes()
        if (allTypes.size <= 1) {
            throw IllegalStateException("Cannot delete insulin type '${insulinType.name}' because it is the only insulin type.")
        }

        // Clean up references in all insulin profiles
        val profiles = therapyRepository.getAllInsulinProfiles()
        for (profile in profiles) {
            if (profile.insulinSettings.any { it.insulinType.id == insulinType.id }) {
                val updatedSettings = profile.insulinSettings.filter { it.insulinType.id != insulinType.id }
                therapyRepository.updateInsulinProfile(profile.copy(insulinSettings = updatedSettings))
            }
        }

        treatmentRepository.deleteInsulinType(insulinType)
    }

    val allInsulinProfiles: Flow<List<InsulinProfile>> = therapyRepository.allInsulinProfiles

    /**
     * Updates the current therapy settings based on a selected profile.
     * This will create a copy of the profile's therapy data as the active configuration.
     */
    suspend fun selectInsulinProfile(profile: InsulinProfile) {
        mutex.withLock {
            val currentSettings = getCurrentTherapySettings()
            therapyRepository.updateCurrentTherapySettings(
                insulinProfileId = profile.id,
                defaultBgBlocks = currentSettings.defaultBgBlocks,
                insulinAdjustmentPercentage = currentSettings.insulinAdjustmentPercentage,
                targetBgOverride = currentSettings.targetBgOverride,
                lowThresholdOverride = currentSettings.lowThresholdOverride,
                alertProfileOverrideId = currentSettings.alertProfileOverrideId,
                adjustmentHint = currentSettings.adjustmentHint,
                adjustmentEndTime = currentSettings.adjustmentEndTime
            )
        }
    }

    suspend fun setTherapyAdjustment(
        percentage: Int,
        targetBg: BgValue?,
        lowThreshold: BgValue?,
        alertProfileOverrideId: Long? = null,
        adjustmentHint: String? = null,
        adjustmentEndTime: Timestamp? = null
    ) {
        mutex.withLock {
            val currentSettings = getCurrentTherapySettings()

            therapyRepository.updateCurrentTherapySettings(
                insulinProfileId = currentSettings.insulinProfile.id,
                defaultBgBlocks = currentSettings.defaultBgBlocks,
                insulinAdjustmentPercentage = percentage,
                targetBgOverride = targetBg,
                lowThresholdOverride = lowThreshold,
                alertProfileOverrideId = alertProfileOverrideId,
                adjustmentHint = adjustmentHint,
                adjustmentEndTime = adjustmentEndTime
            )
        }
        checkAndApplyTherapyAdjustmentTiming()
    }

    suspend fun setInsulinAdjustmentPercentage(percentage: Int) {
        mutex.withLock {
            val currentSettings = getCurrentTherapySettings()
            therapyRepository.updateCurrentTherapySettings(
                insulinProfileId = currentSettings.insulinProfile.id,
                defaultBgBlocks = currentSettings.defaultBgBlocks,
                insulinAdjustmentPercentage = percentage,
                targetBgOverride = currentSettings.targetBgOverride,
                lowThresholdOverride = currentSettings.lowThresholdOverride,
                alertProfileOverrideId = currentSettings.alertProfileOverrideId,
                adjustmentHint = currentSettings.adjustmentHint,
                adjustmentEndTime = currentSettings.adjustmentEndTime
            )
        }
    }

    suspend fun setTargetBgOverride(target: BgValue?) {
        mutex.withLock {
            val currentSettings = getCurrentTherapySettings()
            therapyRepository.updateCurrentTherapySettings(
                insulinProfileId = currentSettings.insulinProfile.id,
                defaultBgBlocks = currentSettings.defaultBgBlocks,
                insulinAdjustmentPercentage = currentSettings.insulinAdjustmentPercentage,
                targetBgOverride = target,
                lowThresholdOverride = currentSettings.lowThresholdOverride,
                alertProfileOverrideId = currentSettings.alertProfileOverrideId,
                adjustmentHint = currentSettings.adjustmentHint,
                adjustmentEndTime = currentSettings.adjustmentEndTime
            )
        }
    }

    suspend fun setLowThresholdOverride(threshold: BgValue?) {
        mutex.withLock {
            val currentSettings = getCurrentTherapySettings()
            therapyRepository.updateCurrentTherapySettings(
                insulinProfileId = currentSettings.insulinProfile.id,
                defaultBgBlocks = currentSettings.defaultBgBlocks,
                insulinAdjustmentPercentage = currentSettings.insulinAdjustmentPercentage,
                targetBgOverride = currentSettings.targetBgOverride,
                lowThresholdOverride = threshold,
                alertProfileOverrideId = currentSettings.alertProfileOverrideId,
                adjustmentHint = currentSettings.adjustmentHint,
                adjustmentEndTime = currentSettings.adjustmentEndTime
            )
        }
    }

    // --- Scheduled Therapy Adjustments ---

    val allScheduledTherapyAdjustments: Flow<List<ScheduledTherapyAdjustment>> =
        therapyRepository.allScheduledTherapyAdjustments

    fun observeScheduledTherapyAdjustment(): Flow<ScheduledTherapyAdjustment?> =
        allScheduledTherapyAdjustments.map { it.firstOrNull() }

    suspend fun getScheduledTherapyAdjustment(): ScheduledTherapyAdjustment? =
        therapyRepository.getAllScheduledTherapyAdjustments().firstOrNull()

    suspend fun saveScheduledTherapyAdjustment(adjustment: ScheduledTherapyAdjustment): Long {
        // Enforce singleton: clear any existing scheduled adjustment first, then insert new record
        therapyRepository.deleteAllScheduledTherapyAdjustments()
        val newAdjustment = adjustment.copy(id = ID_UNDEFINED)
        val id = therapyRepository.saveScheduledTherapyAdjustment(newAdjustment)
        checkAndApplyTherapyAdjustmentTiming()
        return id
    }

    suspend fun deleteScheduledTherapyAdjustment() {
        therapyRepository.deleteAllScheduledTherapyAdjustments()
        checkAndApplyTherapyAdjustmentTiming()
    }

    // --- Therapy Adjustment Presets ---

    val allTherapyAdjustments: Flow<List<TherapyAdjustment>> = therapyRepository.allTherapyAdjustments

    suspend fun getAllTherapyAdjustments(): List<TherapyAdjustment> =
        therapyRepository.getAllTherapyAdjustments()

    suspend fun getTherapyAdjustmentById(id: Long): TherapyAdjustment? =
        therapyRepository.getTherapyAdjustmentById(id)

    suspend fun saveTherapyAdjustment(adjustment: TherapyAdjustment): Long {
        return if (adjustment.id == ID_UNDEFINED) {
            therapyRepository.insertTherapyAdjustment(adjustment)
        } else {
            therapyRepository.updateTherapyAdjustment(adjustment)
            adjustment.id
        }
    }

    suspend fun deleteTherapyAdjustment(id: Long) {
        therapyRepository.deleteTherapyAdjustment(id)
    }

    // -----------------------------------------------------------------------------------------
    // --- Section: Critical Insulin & Carb Management (Requires Lock) ---
    // -----------------------------------------------------------------------------------------

    /**
     * Verifies that the provided lock matches the current execution owner.
     * @throws IllegalStateException if the lock is invalid or not held.
     */
    private fun checkLock(treatmentLock: TreatmentLock) {
        if (currentExecutionOwner != treatmentLock.tag) {
            throw IllegalStateException("Execution lock not held by ${treatmentLock.tag} (current owner: $currentExecutionOwner)")
        }
    }

    /**
     * Triggered when the history of actual bolus and basal values was updated.
     */
    suspend fun updatePumpHistory(history: InsulinHistory) {
        val activePump = pumpManager.activeInsulinPump.value ?: pumpManager.insulinPump
        val bolusDurationPerUnit = activePump?.insulinConfig?.value?.bolusDeliveryDurationPerUnit ?: 30.seconds
        val nextRequestedStart = treatmentRepository.mergeInsulinHistory(
            history = history,
            insulinType = getPumpInsulinType(),
            bolusDeliveryDurationPerUnit = bolusDurationPerUnit
        )
        if (nextRequestedStart != null) {
            pumpManager.requestedHistoryStart = nextRequestedStart
        }
    }

    /**
     * Triggered when the bolus status of the pump was updated.
     */
    suspend fun updateBolusStatus(bolusStatus: BolusStatus) {
        val appId = bolusStatus.bolusId?.toLongOrNull() ?: return

        when (bolusStatus.state) {
            BolusDeliveryState.DELIVERING -> {
                if (bolusStatus.timestamp.isValid()) {
                    treatmentRepository.updateScheduledBolusTimestamp(appId, bolusStatus.timestamp)
                }
            }
            BolusDeliveryState.COMPLETED -> {
                val confirmed = treatmentRepository.confirmScheduledBolus(
                    id = appId,
                    timestamp = bolusStatus.timestamp,
                    deliveredAmount = bolusStatus.deliveredAmount
                )
                if (confirmed) {
                    Log.i(TAG, "Confirmed scheduled bolus application #$appId")
                }
            }
            BolusDeliveryState.STOPPED -> {
                if (bolusStatus.deliveredAmount > InsulinAmount.ZERO) {
                    val confirmed = treatmentRepository.confirmScheduledBolus(
                        id = appId,
                        timestamp = bolusStatus.timestamp,
                        deliveredAmount = bolusStatus.deliveredAmount
                    )
                    if (confirmed) {
                        Log.i(TAG, "Confirmed partially delivered bolus application #$appId with ${bolusStatus.deliveredAmount}")
                    }
                } else {
                    treatmentRepository.cancelInsulinApplication(appId)
                    Log.i(TAG, "Cancelled stopped bolus application #$appId (0 U delivered)")
                }
            }
            else -> {}
        }
    }

    /**
     * Initiates a bolus delivery.
     *
     * @param treatmentLock The lock held by the caller.
     * @param amount The amount of insulin to deliver.
     * @param handledDeferredBoluses Optional deferred boluses that were handled by this delivery.
     * @param expiresAt Optional timestamp after which the bolus request expires.
     */
    suspend fun issueBolus(
        treatmentLock: TreatmentLock,
        amount: InsulinAmount,
        meal: MealEntry? = null,
        handledDeferredBoluses: List<DeferredBolus>? = null,
        correctionPart: InsulinAmount = InsulinAmount.ZERO,
        basalPart: InsulinAmount = InsulinAmount.ZERO,
        expiresAt: Timestamp? = null
    ) {
        checkLock(treatmentLock)

        if (pumpManager.activeInsulinPump.value == null) {
            Log.w(TAG, "Cannot issue pump bolus: No insulin pump configured.")
            return
        }

        val minBolusAmount = getPumpCapabilities()?.minBolusAmount
        if (minBolusAmount != null && amount < minBolusAmount) {
            Log.i(TAG, "Skipping bolus which is too low for pump (amount=$amount, minBolusAmount=$minBolusAmount)")
            return
        }
        val minBolusIncrement = getPumpCapabilities()?.minBolusIncrement
        val roundedAmount = if (minBolusIncrement == null) amount else (minBolusIncrement * round(amount.iu / minBolusIncrement.iu))
        if (roundedAmount != amount) {
            Log.i(TAG, "Rounded bolus amount to nearest pump increment (requested=$amount, minBolusIncrement=$minBolusIncrement, roundedAmount=$roundedAmount)")
        }

        // Record insulin administration in meals
        val isMealBolus = meal != null || (handledDeferredBoluses?.any { it.mealId != null } == true)
        if (meal != null && meal.id != ID_UNDEFINED) {
            val mealInsulin = (roundedAmount - correctionPart - basalPart).coerceAtLeast(InsulinAmount.ZERO)
            if (mealInsulin > InsulinAmount.ZERO) {
                treatmentRepository.addAdministeredInsulinToMeal(meal.id, mealInsulin)
            }
        }
        handledDeferredBoluses?.forEach { deferredBolus ->
            val mealId = deferredBolus.mealId
            if (mealId != null && mealId != ID_UNDEFINED && (meal == null || meal.id != mealId)) {
                treatmentRepository.addAdministeredInsulinToMeal(mealId, deferredBolus.amount)
            }
        }
        // Remove deferred boluses
        handledDeferredBoluses?.let {
            treatmentRepository.removeDeferredBoluses(it)
        }
        // Preserve delivery metadata until history sync
        val scheduledEntry = treatmentRepository.addScheduledPumpInsulinEntry(
            timestamp = Timestamp.now(),
            amount = roundedAmount,
            insulinType = getPumpInsulinType(),
            basal = basalPart > InsulinAmount.ZERO,
            correction = correctionPart > InsulinAmount.ZERO,
            meal = isMealBolus
        )
        val bolusId = if (scheduledEntry.id != 0L) scheduledEntry.id.toString() else null

        pumpManager.deliverBolus(roundedAmount, bolusId, expiresAt = expiresAt)
    }

    /**
     * Sets a temporary basal rate on the pump.
     *
     * @param treatmentLock The lock held by the caller.
     * @param duration The duration for the temporary basal rate.
     * @param percent The relative basal rate in percent.
     */
    fun setTempBasal(treatmentLock: TreatmentLock, duration: Minutes, percent: Int) {
        checkLock(treatmentLock)
        if (pumpManager.activeInsulinPump.value == null) {
            Log.w(TAG, "Cannot set temp basal: No insulin pump configured.")
            return
        }
        pumpManager.setTargetTempBasal(percent = percent, duration = duration)
    }

    /**
     * Cancels any active temporary basal rate on the pump.
     */
    fun clearTempBasal(treatmentLock: TreatmentLock) {
        checkLock(treatmentLock)
        if (pumpManager.activeInsulinPump.value == null) return
        pumpManager.cancelTempBasal()
    }

    /**
     * Cancels any active bolus delivery on the pump.
     */
    fun cancelBolus(treatmentLock: TreatmentLock) {
        checkLock(treatmentLock)
        if (pumpManager.activeInsulinPump.value == null) return
        pumpManager.stopBolus()
    }

    /**
     * Sets the suspend state on the insulin pump.
     *
     * @param suspended `true` to suspend delivery, `false` to resume delivery.
     */
    fun setSuspend(suspended: Boolean) {
        pumpManager.setTargetSuspend(suspended)
    }

    suspend fun addDeferredBolus(treatmentLock: TreatmentLock, deferredBolus: DeferredBolus) {
        checkLock(treatmentLock)
        treatmentRepository.addDeferredBolus(deferredBolus)
    }

    suspend fun getDeferredBoluses(): List<DeferredBolus> {
        return treatmentRepository.getDeferredBoluses()
    }

    suspend fun purgeExpiredDeferredBoluses(treatmentLock: TreatmentLock) {
        checkLock(treatmentLock)
        treatmentRepository.purgeExpiredDeferredBoluses()
    }

    suspend fun updateDeferredBolus(treatmentLock: TreatmentLock, deferredBolus: DeferredBolus) {
        checkLock(treatmentLock)
        treatmentRepository.updateDeferredBolus(deferredBolus)
    }

    suspend fun removeDeferredBolus(treatmentLock: TreatmentLock, deferredBolus: DeferredBolus) {
        checkLock(treatmentLock)
        treatmentRepository.removeDeferredBolus(deferredBolus)
    }

    suspend fun applyDeferredBolusUpdates(treatmentLock: TreatmentLock, updates: List<DeferredBolusUpdate>) {
        checkLock(treatmentLock)
        val minBolusIncrement = pumpManager.insulinPump?.pumpCapabilities?.value?.minBolusIncrement ?: InsulinAmount.ZERO
        val allDeferred = treatmentRepository.getDeferredBoluses()

        for (update in updates) {
            val bolus = allDeferred.find { it.id == update.id } ?: continue
            if (update.newAmount > minBolusIncrement) {
                treatmentRepository.updateDeferredBolus(bolus.copy(amount = update.newAmount))
            } else {
                treatmentRepository.removeDeferredBolus(bolus)
            }
        }
    }

    /**
     * Causes the insulin pump to execute its pending jobs and to do a history sync.
     * @return Number of pending jobs.
     */
    suspend fun waitForPumpSync(treatmentLock: TreatmentLock): Int {
        checkLock(treatmentLock)
        pumpManager.requestSync()
        pumpManager.waitForJobsOrError()
        return pumpManager.getPendingJobsCount()
    }

    /**
     * Waits for pending pump jobs to complete if there are any.
     * Unlike [waitForPumpSync], this does not trigger a full status/history sync
     * if there are no pending jobs in the queue.
     * @return Number of pending jobs.
     */
    suspend fun waitForPendingPumpJobs(treatmentLock: TreatmentLock): Int {
        checkLock(treatmentLock)
        if (pumpManager.hasPendingJobs()) {
            pumpManager.waitForJobsOrError()
        }
        return pumpManager.getPendingJobsCount()
    }

    /**
     * Tries to acquire a lock for a specific execution block.
     * The lock must be acquired, if either
     * - the following process needs consistent data for the ongoing process (e.g. MealCorrectionBolus screen,
     *   where the bolus decision needs a stable carbs and insulin situation until commit)
     * or
     * - the following process needs to change critical data which might interfere with a
     *   potential ongoing other process (like issuing a bolus will interfere with an ongoing
     *   core calculation).
     * Most of the critical functions require the lock in their method signature.
     * If the lock is already held by another system part, returns [LockResult.Busy].
     * Otherwise, executes the block and returns [LockResult.Success].
     */
    suspend fun tryAcquire(tag: String, block: suspend (TreatmentLock) -> Unit): LockResult {
        if (!executionMutex.tryLock()) {
            return LockResult.Busy(currentExecutionOwner ?: "Unknown")
        }
        val treatmentLock = TreatmentLock(tag)
        currentExecutionOwner = tag
        return try {
            block(treatmentLock)
            LockResult.Success
        } finally {
            currentExecutionOwner = null
            executionMutex.unlock()
        }
    }

    companion object {
        val TAG = TherapyManager::class.simpleName
        private const val WAKEUP_TAG_ADJUSTMENT = "TherapyAdjustment"
        private val WAKEUP_ID_START = 1u
        private val WAKEUP_ID_END = 2u
    }
}