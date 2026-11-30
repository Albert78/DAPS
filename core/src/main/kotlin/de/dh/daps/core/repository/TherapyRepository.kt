package de.dh.daps.core.repository

import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.BgBlock
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.CurrentTherapySettings
import de.dh.daps.common.domain.model.therapy.InsulinProfile
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.ScheduledTherapyAdjustment
import de.dh.daps.common.domain.model.therapy.TherapyAdjustment
import de.dh.daps.common.domain.model.therapy.getDefaultBgBlocks
import de.dh.daps.core.repository.db.AppDatabase
import de.dh.daps.core.repository.db.dao.MetabolicEventsDao
import de.dh.daps.core.repository.db.dao.TherapyDao
import de.dh.daps.core.repository.db.entities.CurrentTherapySettingsEntity
import de.dh.daps.core.repository.db.mappers.toDb
import de.dh.daps.core.repository.db.mappers.toEntity
import de.dh.daps.core.repository.db.mappers.toModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn

/**
 * Repository for therapy settings, profiles and active therapy data.
 */
class TherapyRepository(
    appDatabase: AppDatabase,
    repositoryScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {
    private val therapyDao: TherapyDao = appDatabase.therapyDao()
    private val metabolicEventsDao: MetabolicEventsDao = appDatabase.metabolicEventsDao()
    private val alertProfileDao = appDatabase.alertProfileDao()

    /**
     * Hot StateFlow representing current therapy settings, automatically updated
     * whenever settings, insulin profiles, or alert profiles change in DB.
     */
    val currentTherapySettings: StateFlow<CurrentTherapySettings?> = combine(
        therapyDao.observeCurrentTherapySettings(),
        therapyDao.observeAllInsulinProfiles(),
        alertProfileDao.observeAllAlertProfiles()
    ) { _, _, _ ->
        fetchCurrentTherapySettingsFromDb()
    }.stateIn(
        scope = repositoryScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    // --- Insulin Types (Lookup Helper) ---

    /**
     * Internal lookup to resolve InsulinType for CurrentTherapySettings.
     * Master CRUD for InsulinTypes is in TreatmentRepository.
     */
    private suspend fun getInsulinTypeById(id: String): InsulinType? {
        return metabolicEventsDao.getInsulinTypeById(id)?.toModel()
    }

    /**
     * Helper for initialization or scenarios where only TherapyRepository is available.
     */
    suspend fun getAllInsulinTypes(): List<InsulinType> {
        return metabolicEventsDao.getAllInsulinTypes().map { it.toModel() }
    }

    // --- Profile Operations ---

    suspend fun getAllInsulinProfiles(): List<InsulinProfile> {
        val insulinTypes = getAllInsulinTypes()
        return therapyDao.getAllInsulinProfiles().map { entity ->
            entity.toModel(insulinTypes)
        }
    }

    fun observeAllInsulinProfiles(): Flow<List<InsulinProfile>> {
        return therapyDao.observeAllInsulinProfiles().map { entities ->
            val insulinTypes = getAllInsulinTypes()
            entities.map { entity ->
                entity.toModel(insulinTypes)
            }
        }
    }

    suspend fun getInsulinProfileById(id: Long): InsulinProfile? {
        val entity = therapyDao.getInsulinProfileById(id) ?: return null
        val insulinTypes = getAllInsulinTypes()
        return entity.toModel(insulinTypes)
    }

    suspend fun insertInsulinProfile(profile: InsulinProfile): Long {
        val id = therapyDao.insertInsulinProfile(profile.toEntity())
        if (id != -1L) {
            profile.id = id
        }
        return id
    }

    suspend fun updateInsulinProfile(profile: InsulinProfile) {
        therapyDao.updateInsulinProfile(profile.toEntity())
    }

    suspend fun deleteInsulinProfile(profile: InsulinProfile) {
        therapyDao.deleteInsulinProfile(profile.id)
    }

    // --- Current Therapy Settings Operations ---

    fun observeCurrentTherapySettings(): Flow<CurrentTherapySettings> =
        currentTherapySettings.mapNotNull { it }

    suspend fun getCurrentTherapySettings(): CurrentTherapySettings {
        return getCurrentTherapySettingsOrNull()
            ?: throw IllegalStateException("No current therapy settings found in database")
    }

    suspend fun getCurrentTherapySettingsOrNull(): CurrentTherapySettings? {
        currentTherapySettings.value?.let { return it }
        return fetchCurrentTherapySettingsFromDb()
    }

    private suspend fun fetchCurrentTherapySettingsFromDb(): CurrentTherapySettings? {
        val entity = therapyDao.getCurrentTherapySettings() ?: return null
        val profile = getInsulinProfileById(entity.insulin_profile_id) ?: return null
        val defaultAlertProfile = alertProfileDao.getDefaultAlertProfile()?.toModel()
            ?: alertProfileDao.getAllAlertProfiles().firstOrNull()?.toModel()
            ?: return null
        val alertProfileOverride = entity.alert_profile_override_id?.let { alertProfileId ->
            alertProfileDao.getAlertProfileById(alertProfileId)?.toModel()
        }
        val settings = entity.toModel(
            profile = profile,
            defaultAlertProfile = defaultAlertProfile,
            alertProfileOverride = alertProfileOverride
        )

        return if (settings.defaultBgBlocks.isEmpty()) {
            settings.copy(
                defaultBgBlocks = getDefaultBgBlocks()
            )
        } else {
            settings
        }
    }

    suspend fun updateCurrentTherapySettings(
        insulinProfileId: Long,
        defaultBgBlocks: List<BgBlock> = emptyList(),
        insulinAdjustmentPercentage: Int = 0,
        targetBgOverride: BgValue? = null,
        lowThresholdOverride: BgValue? = null,
        alertProfileOverrideId: Long? = null,
        adjustmentHint: String? = null,
        adjustmentEndTime: Timestamp? = null
    ) {
        val existing = therapyDao.getCurrentTherapySettings()
        val entity = CurrentTherapySettingsEntity(
            id = existing?.id ?: ID_UNDEFINED,
            insulin_profile_id = insulinProfileId,
            default_bg_blocks = defaultBgBlocks.map { it.toDb() },
            insulin_adjustment_percentage = insulinAdjustmentPercentage,
            target_bg_override = targetBgOverride?.mgdlInt?.toShort(),
            low_threshold_override = lowThresholdOverride?.mgdlInt?.toShort(),
            alert_profile_override_id = alertProfileOverrideId,
            adjustment_hint = adjustmentHint,
            adjustment_end_time = adjustmentEndTime
        )
        if (existing == null) {
            therapyDao.insertCurrentTherapySettings(entity)
        } else {
            therapyDao.updateCurrentTherapySettings(entity)
        }
    }

    // --- Scheduled Therapy Adjustments Operations ---

    suspend fun getAllScheduledTherapyAdjustments(): List<ScheduledTherapyAdjustment> {
        val alertProfiles = alertProfileDao.getAllAlertProfiles().associateBy { it.id }
        return therapyDao.getAllScheduledTherapyAdjustments().map { entity ->
            val alertProfile = entity.alert_profile_override_id?.let { alertProfiles[it]?.toModel() }
            entity.toModel(alertProfile)
        }
    }

    fun observeAllScheduledTherapyAdjustments(): Flow<List<ScheduledTherapyAdjustment>> = combine(
        therapyDao.observeAllScheduledTherapyAdjustments(),
        alertProfileDao.observeAllAlertProfiles()
    ) { entities, alertProfiles ->
        val alertProfileMap = alertProfiles.associateBy { it.id }
        entities.map { entity ->
            val alertProfile = entity.alert_profile_override_id?.let { alertProfileMap[it]?.toModel() }
            entity.toModel(alertProfile)
        }
    }

    suspend fun getScheduledTherapyAdjustmentById(id: Long): ScheduledTherapyAdjustment? {
        val entity = therapyDao.getScheduledTherapyAdjustmentById(id) ?: return null
        val alertProfile = entity.alert_profile_override_id?.let { alertProfileId ->
            alertProfileDao.getAlertProfileById(alertProfileId)?.toModel()
        }
        return entity.toModel(alertProfile)
    }

    suspend fun saveScheduledTherapyAdjustment(adjustment: ScheduledTherapyAdjustment): Long {
        val entity = adjustment.toEntity()
        return if (entity.id == ID_UNDEFINED) {
            therapyDao.insertScheduledTherapyAdjustment(entity)
        } else {
            therapyDao.updateScheduledTherapyAdjustment(entity)
            entity.id
        }
    }

    suspend fun deleteScheduledTherapyAdjustment(id: Long) {
        therapyDao.deleteScheduledTherapyAdjustment(id)
    }

    suspend fun deleteAllScheduledTherapyAdjustments() {
        therapyDao.deleteAllScheduledTherapyAdjustments()
    }

    // --- Therapy Adjustment Presets Operations ---

    suspend fun getAllTherapyAdjustments(): List<TherapyAdjustment> {
        return therapyDao.getAllTherapyAdjustments().map { it.toModel() }
    }

    fun observeAllTherapyAdjustments(): Flow<List<TherapyAdjustment>> {
        return therapyDao.observeAllTherapyAdjustments().map { entities ->
            entities.map { it.toModel() }
        }
    }

    suspend fun getTherapyAdjustmentById(id: Long): TherapyAdjustment? {
        return therapyDao.getTherapyAdjustmentById(id)?.toModel()
    }

    suspend fun insertTherapyAdjustment(adjustment: TherapyAdjustment): Long {
        return therapyDao.insertTherapyAdjustment(adjustment.toEntity())
    }

    suspend fun updateTherapyAdjustment(adjustment: TherapyAdjustment) {
        therapyDao.updateTherapyAdjustment(adjustment.toEntity())
    }

    suspend fun deleteTherapyAdjustment(id: Long) {
        therapyDao.deleteTherapyAdjustment(id)
    }
}