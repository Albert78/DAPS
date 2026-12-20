package de.dh.daps.core.pump

import android.content.Intent
import android.util.Log
import de.dh.daps.common.PUMP_BATTERY_LOW_THRESHOLD
import de.dh.daps.common.PUMP_RESERVOIR_LOW_THRESHOLD
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinHistory
import de.dh.daps.common.domain.model.therapy.InsulinProfile
import de.dh.daps.common.domain.pump.BolusStatus
import de.dh.daps.common.domain.pump.InsulinPump
import de.dh.daps.common.domain.pump.PumpLifecycleState
import de.dh.daps.common.infrastructure.SystemWakeService
import de.dh.daps.common.infrastructure.WakeupHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Implementation of [PumpManager].
 */
class PumpManagerImpl(
    private val scope: CoroutineScope,
    private val wakeService: SystemWakeService
) : PumpManager, WakeupHandler {
    private val _pumpIssues = MutableStateFlow<Set<PumpIssue>>(setOf(PumpIssue.NoPumpBound))
    override val pumpIssues: StateFlow<Set<PumpIssue>> = _pumpIssues.asStateFlow()

    private val _activeInsulinPump = MutableStateFlow<InsulinPump?>(null)
    override val activeInsulinPump: StateFlow<InsulinPump?> = _activeInsulinPump.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val isMaintenanceMode: StateFlow<Boolean> = activeInsulinPump
        .flatMapLatest { pump -> pump?.connectionState?.map { it.isMaintenanceMode } ?: flowOf(false) }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    override var pumpCoordinator: PumpCoordinator? = null
        private set

    private var fallbackRequestedHistoryStart: Timestamp = Timestamp.now().minusHours(InsulinPump.DEFAULT_REQUESTED_HISTORY_HOURS)

    override var requestedHistoryStart: Timestamp
        get() = pumpCoordinator?.requestedHistoryStart ?: fallbackRequestedHistoryStart
        set(value) {
            fallbackRequestedHistoryStart = value
            pumpCoordinator?.requestedHistoryStart = value
        }

    private var pumpMonitorJob: Job? = null
    private var historyUpdateListener: (suspend (InsulinHistory) -> Unit)? = null
    private var bolusStatusUpdateListener: (suspend (BolusStatus) -> Unit)? = null

    init {
        wakeService.registerHandler(WAKE_TAG, this)
    }

    override var insulinPump: InsulinPump?
        get() = _activeInsulinPump.value
        set(value) {
            _activeInsulinPump.value = value
            pumpMonitorJob?.cancel()
            pumpCoordinator?.shutdown()
            pumpCoordinator = if (value == null) {
                _pumpIssues.value = setOf(PumpIssue.NoPumpBound)
                null
            } else {
                removeIssue(PumpIssue.NoPumpBound)
                val pc = PumpCoordinator.create(
                    pump = value,
                    withBusyState = { block -> wakeService.withBusyStateSuspend(WAKE_TAG, block) },
                    onRequestWakeup = { timestamp -> wakeService.scheduleWakeup(WAKE_TAG, WAKEUP_PUMP_COORDINATOR, timestamp) },
                    onJobError = { job, jobErrorCode -> handleJobError(job, jobErrorCode) },
                    scope = scope + SupervisorJob() + Dispatchers.Default
                )
                pc.requestedHistoryStart = fallbackRequestedHistoryStart
                pumpMonitorJob = scope.launch {
                    // Connection and error tracking
                    launch {
                        combine(
                            pc.lastConnectionTime,
                            pc.pumpCoordinatorState,
                            pc.syncStatus,
                            pc.pumpCommunicationErrorSince,
                            ::PumpMonitorState
                        ).collectLatest { (lastConn, coordinatorState, syncStatus, errorSince) ->
                            // Track coordinator error
                            if (coordinatorState == PumpCoordinatorState.Error) {
                                val errorSync = syncStatus as? PumpSyncStatus.Error
                                setCoordinatorErrorIssue(errorSync?.errorSince ?: Timestamp.now(), errorSync?.cause)
                            } else {
                                removeCoordinatorErrorIssue()

                                // When we reset the coordinator error, we also want to "clean" the logged
                                // protocol issues. If we want to further analyze those issues,
                                // this must have done before resetting the coordinator error.
                                removeCommandFailedIssues()
                                removeIssue(PumpIssue.Other)
                            }

                            if (lastConn.isValid() && !errorSince.isValid()) {
                                val timeoutAt = lastConn.plusMinutes(STALE_CONNECTION_TIMEOUT_MINUTES)
                                val msUntilStale = timeoutAt - Timestamp.now()
                                if (msUntilStale > 0) {
                                    removeIssue(PumpIssue.ConnectionMissing)
                                    // Wait for stale connection - will be canceled if one of our input flows changes
                                    delay(msUntilStale.milliseconds)
                                }
                            }
                            // In all other cases, we didn't have a valid connection until stale timeout
                            setIssue(PumpIssue.ConnectionMissing)
                        }
                    }

                    // Pump status - normal pump lifecycle values: Suspended, Battery, Reservoir
                    launch {
                        pc.pump.pumpStatus.collect { status ->
                            if (status.pumpSuspended) {
                                setIssue(PumpIssue.Inoperative)
                            } else {
                                removeIssue(PumpIssue.Inoperative)
                            }

                            if (status.batteryRemainingPercent < PUMP_BATTERY_LOW_THRESHOLD) {
                                setIssue(PumpIssue.LowBattery)
                            } else if (!pc.pump.alerts.value.batteryLow) {
                                removeIssue(PumpIssue.LowBattery)
                            }

                            if (status.reservoirRemainingUnits > InsulinAmount.ZERO && status.reservoirRemainingUnits <= PUMP_RESERVOIR_LOW_THRESHOLD) {
                                setIssue(PumpIssue.LowInsulin)
                            } else if (!pc.pump.alerts.value.reservoirLow) {
                                removeIssue(PumpIssue.LowInsulin)
                            }
                        }
                    }

                    // Pump status - pump lifecycle
                    launch {
                        pc.pump.pumpStatus.collect { status ->
                            val isExpired = when (val lifecycle = status.lifecycleState) {
                                is PumpLifecycleState.Patch -> lifecycle.isExpired
                                is PumpLifecycleState.Durable -> false
                            }
                            if (isExpired) {
                                setIssue(PumpIssue.Expired)
                            } else {
                                removeIssue(PumpIssue.Expired)
                            }
                        }
                    }

                    // Pump alerts
                    launch {
                        pc.pump.alerts.collect { alerts ->
                            if (alerts.batteryLow) {
                                setIssue(PumpIssue.LowBattery)
                            } else if (pc.pump.pumpStatus.value.batteryRemainingPercent > PUMP_BATTERY_LOW_THRESHOLD || pc.pump.pumpStatus.value.batteryRemainingPercent <= 0) {
                                removeIssue(PumpIssue.LowBattery)
                            }

                            if (alerts.reservoirLow) {
                                setIssue(PumpIssue.LowInsulin)
                            } else if (pc.pump.pumpStatus.value.reservoirRemainingUnits > PUMP_RESERVOIR_LOW_THRESHOLD || pc.pump.pumpStatus.value.reservoirRemainingUnits <= InsulinAmount.ZERO) {
                                removeIssue(PumpIssue.LowInsulin)
                            }

                            if (alerts.occlusion) {
                                setIssue(PumpIssue.Occlusion)
                            } else {
                                removeIssue(PumpIssue.Occlusion)
                            }
                        }
                    }

                    // Connection state: Maintenance mode and stale bluetooth bond
                    launch {
                        var maintenanceSince: Timestamp? = null
                        pc.pump.connectionState.collect { connState ->
                            if (connState.isMaintenanceMode) {
                                val since = maintenanceSince ?: Timestamp.now().also { maintenanceSince = it }
                                setMaintenanceIssue(since)
                            } else {
                                maintenanceSince = null
                                removeMaintenanceIssue()
                            }

                            if (connState.requiresStaleBondRemoval) {
                                setIssue(PumpIssue.StaleBluetoothBond)
                            } else {
                                removeIssue(PumpIssue.StaleBluetoothBond)
                            }
                        }
                    }

                    // Sync history
                    launch {
                        pc.pump.history.collect { history ->
                            history?.let { historyUpdateListener?.invoke(it) }
                        }
                    }

                    // Bolus status
                    launch {
                        pc.pump.bolusStatus.collect { status ->
                            bolusStatusUpdateListener?.invoke(status)
                        }
                    }
                }
                pc
            }
        }

    override fun setTargetTempBasal(percent: Int, duration: Minutes) {
        pumpCoordinator?.setTargetTempBasal(percent, duration)
    }

    override fun cancelTempBasal() {
        pumpCoordinator?.cancelTempBasal()
    }

    override fun setTargetSuspend(suspended: Boolean) {
        pumpCoordinator?.setTargetSuspend(suspended)
    }

    override fun setTargetProfile(profile: InsulinProfile) {
        pumpCoordinator?.setTargetProfile(profile)
    }

    override fun deliverBolus(amount: InsulinAmount, bolusId: String?, expiresAt: Timestamp?) {
        pumpCoordinator?.deliverBolus(amount, bolusId, expiresAt)
    }

    override fun stopBolus() {
        pumpCoordinator?.stopBolus()
    }

    override fun requestSync() {
        pumpCoordinator?.triggerSync()
    }

    override fun cancelJobs(predicate: (BolusJob) -> Boolean) {
        pumpCoordinator?.cancelBolusJobs(predicate)
    }

    override suspend fun waitForJobsOrError(timeout: Duration) {
        pumpCoordinator?.waitForJobsOrError(timeout)
    }

    override fun wakeup() {
        pumpCoordinator?.wakeup()
    }

    override fun reset() {
        _pumpIssues.value = if (insulinPump == null) setOf(PumpIssue.NoPumpBound) else emptySet()
        pumpCoordinator?.reset()
        _activeInsulinPump.value?.resetError()
    }

    override fun stop() {
        insulinPump = null
        _pumpIssues.value = setOf(PumpIssue.NoPumpBound)
    }

    override fun hasPendingJobs(): Boolean {
        return pumpCoordinator?.hasPendingJobs() ?: false
    }

    override fun getPendingJobsCount(): Int {
        return pumpCoordinator?.getPendingJobsCount() ?: 0
    }

    override fun setOnHistoryUpdateListener(listener: suspend (InsulinHistory) -> Unit) {
        historyUpdateListener = listener
        scope.launch {
            // Call the listener once with the current history value
            pumpCoordinator?.pump?.history?.value?.let { listener(it) }
        }
    }

    override fun setOnBolusStatusUpdateListener(listener: suspend (BolusStatus) -> Unit) {
        bolusStatusUpdateListener = listener
        scope.launch {
            // Call the listener once with the current bolus status value
            pumpCoordinator?.pump?.bolusStatus?.value?.let { listener(it) }
        }
    }

    override suspend fun onWakeup(wakeupId: UInt?, intent: Intent?) {
        if (wakeupId == WAKEUP_PUMP_COORDINATOR) {
            wakeup()
        }
    }

    private fun setIssue(issue: PumpIssue) {
        if (issue !in _pumpIssues.value) {
            _pumpIssues.value += issue
        }
    }

    private fun removeIssue(issue: PumpIssue) {
        if (issue in _pumpIssues.value) {
            _pumpIssues.value -= issue
        }
    }

    private fun setMaintenanceIssue(since: Timestamp) {
        _pumpIssues.value = _pumpIssues.value.filterNot { it is PumpIssue.Maintenance }.toSet() + PumpIssue.Maintenance(since)
    }

    private fun removeMaintenanceIssue() {
        _pumpIssues.value = _pumpIssues.value.filterNot { it is PumpIssue.Maintenance }.toSet()
    }

    private fun setCoordinatorErrorIssue(since: Timestamp, cause: JobErrorCode?) {
        _pumpIssues.value = _pumpIssues.value.filterNot { it is PumpIssue.CoordinatorError }.toSet() + PumpIssue.CoordinatorError(since, cause)
    }

    private fun removeCoordinatorErrorIssue() {
        _pumpIssues.value = _pumpIssues.value.filterNot { it is PumpIssue.CoordinatorError }.toSet()
    }

    private fun removeCommandFailedIssues() {
        _pumpIssues.value = _pumpIssues.value.filterNot { it is PumpIssue.CommandFailed }.toSet()
    }

    private fun handleJobError(job: BolusJob, jobErrorCode: JobErrorCode) {
        when (jobErrorCode) {
            JobErrorCode.Expired,
            is JobErrorCode.ConnectionFailed -> setIssue(PumpIssue.ConnectionMissing)
            is JobErrorCode.CommandFailed -> {
                Log.e(TAG, "Pump bolus command failed with status ${jobErrorCode.status} for job $job")
                setIssue(PumpIssue.CommandFailed(jobErrorCode.status))
            }
            is JobErrorCode.TechnicalError -> {
                Log.e(TAG, "Pump technical error: ${jobErrorCode.message} for job $job")
                setIssue(PumpIssue.Other)
            }
        }
    }

    private data class PumpMonitorState(
        val lastConn: Timestamp,
        val state: PumpCoordinatorState,
        val syncStatus: PumpSyncStatus,
        val errorSince: Timestamp
    )

    companion object {
        private const val TAG = "PumpManager"
        private const val WAKE_TAG = "PUMP"
        val WAKEUP_PUMP_COORDINATOR = 0u
        private const val STALE_CONNECTION_TIMEOUT_MINUTES = 20
    }
}