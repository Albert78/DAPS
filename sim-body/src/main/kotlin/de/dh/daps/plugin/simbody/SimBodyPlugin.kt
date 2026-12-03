package de.dh.daps.plugin.simbody

import android.app.Application
import androidx.room.withTransaction
import de.dh.daps.common.domain.model.data.BgReading
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.retention.DataRetentionCategory
import de.dh.daps.common.domain.model.cgm.GlucoseSource
import de.dh.daps.common.domain.pump.InsulinPump
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinOrigin
import de.dh.daps.common.infrastructure.Plugin
import de.dh.daps.common.infrastructure.PluginContext
import de.dh.daps.plugin.simbody.backup.BodyProfileBackupDto
import de.dh.daps.plugin.simbody.backup.PumpHistoryBackupDto
import de.dh.daps.plugin.simbody.backup.PumpStateBackupDto
import de.dh.daps.plugin.simbody.backup.SimBodyBackupDto
import de.dh.daps.plugin.simbody.backup.SimEventBackupDto
import de.dh.daps.plugin.simbody.backup.SimHistoryBackupDto
import de.dh.daps.plugin.simbody.backup.SimulationStateBackupDto
import de.dh.daps.plugin.simbody.repository.db.BodyProfileEntity
import de.dh.daps.plugin.simbody.repository.db.PumpDeliveryType
import de.dh.daps.plugin.simbody.repository.db.PumpHistoryEntity
import de.dh.daps.plugin.simbody.repository.db.PumpStateEntity
import de.dh.daps.plugin.simbody.repository.db.SimBodyDatabase
import de.dh.daps.plugin.simbody.repository.db.SimEventEntity
import de.dh.daps.plugin.simbody.repository.db.SimHistoryEntity
import de.dh.daps.plugin.simbody.repository.db.SimulationStateEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * A plugin which provides a glucose source and a pump instance which are connected to a
 * "virtual human body", simulating the influence of meals and insulin.
 */
class SimBodyPlugin(
    val application: Application
) : Plugin {
    private val database = SimBodyDatabase.getInstance(application)
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    val bodyModel = BodyModel(DEFAULT_SIM_BODY_PROFILE, database.impactDao(), application)
    val pumpDevice = SimBodyPumpDevice(bodyModel, DEFAULT_SIM_INSULIN_PROFILE, database.pumpDao())
    val pumpDriver = SimBodyInsulinPumpDriver(this)
    val glucoseSourceDriver = SimBodyGlucoseSourceDriver(this)

    private val _glucoseReadings = MutableSharedFlow<BgReading>(
        replay = 1,
        extraBufferCapacity = 16
    )

    private var heartbeat: SimBodyHeartbeat? = null

    override val pluginId: String = PLUGIN_ID
    override val neededPermissions: Collection<String> = emptyList()

    override fun setup(context: PluginContext) {
        bodyModel.loadState()
        pumpDevice.loadState()
        heartbeat = SimBodyHeartbeat(
            wakeService = context.wakeService,
            bodyModel = bodyModel,
            pumpDevice = pumpDevice,
            onBgReading = { _glucoseReadings.tryEmit(it) }
        )
    }

    override fun initialize(context: PluginContext) {
        heartbeat?.start()
    }

    override suspend fun onResetToFactorySettings() = withContext(Dispatchers.IO) {
        heartbeat?.stop()
        database.clearAllTables()
        bodyModel.loadState()
        pumpDevice.loadState()
    }

    override suspend fun onSeedDefaultData() = withContext(Dispatchers.IO) {
        bodyModel.loadState()
        pumpDevice.loadState()
    }

    override suspend fun exportBackupData(
        includeHistory: Boolean,
        includeDiagnostics: Boolean
    ): Map<String, String>? = withContext(Dispatchers.IO) {
        val simBodyDao = database.impactDao()
        val pumpDao = database.pumpDao()

        val simulationState = simBodyDao.getSimulationState()?.let {
            SimulationStateBackupDto(
                lastSimulationTimestampMs = it.last_simulation_timestamp.ms,
                exerciseIntensity = it.exercise_intensity,
                stressLevel = it.stress_level,
                illnessFactor = it.illness_factor,
                isSensorEnabled = it.is_sensor_enabled,
                sensorNoiseFactor = it.sensor_noise_factor,
                sensorDrift = it.sensor_drift
            )
        }

        val pumpState = pumpDao.getPumpState()?.let {
            PumpStateBackupDto(
                batteryLevel = it.battery_level,
                reservoirLevel = it.reservoir_level,
                isOccluded = it.is_occluded,
                isPrimed = it.is_primed,
                hasHardwareError = it.has_hardware_error,
                isBroken = it.is_broken,
                isSuspended = it.is_suspended,
                lastBasalDeliveryTimestampMs = it.last_basal_delivery_timestamp.ms,
                tempBasalPercent = it.temp_basal_percent,
                tempBasalExpiryMs = it.temp_basal_expiry?.ms
            )
        }

        val bodyProfiles = simBodyDao.getActiveBodyProfile()?.let {
            listOf(
                BodyProfileBackupDto(
                    id = it.id,
                    name = it.name,
                    isfBlocks = it.isf_blocks,
                    crBlocks = it.cr_blocks,
                    liverGlucoseOutputBlocks = it.liver_glucose_output_blocks,
                    isActive = it.is_active
                )
            )
        } ?: emptyList()

        val simHistory = if (includeHistory) {
            simBodyDao.getHistorySince(Timestamp(0)).map {
                SimHistoryBackupDto(
                    timestampMs = it.timestamp.ms,
                    bgMgDl = it.bg_mg_dl,
                    carbImpact = it.carb_impact,
                    insulinImpact = it.insulin_impact,
                    endogenousImpact = it.endogenous_impact,
                    exerciseImpact = it.exercise_impact,
                    stressImpact = it.stress_impact
                )
            }
        } else emptyList()

        val simEvents = if (includeHistory) {
            simBodyDao.getEventsSince(Timestamp(0)).map {
                SimEventBackupDto(
                    id = it.id,
                    type = it.type,
                    timestampMs = it.timestamp.ms,
                    amountIu = it.amount.iu,
                    detailId = it.detail_id,
                    insulinOriginName = it.insulin_origin?.name
                )
            }
        } else emptyList()

        val pumpHistory = if (includeHistory) {
            pumpDao.getHistorySince(Timestamp(0)).map {
                PumpHistoryBackupDto(
                    id = it.id,
                    timestampMs = it.timestamp.ms,
                    amountIu = it.amount.iu,
                    deliveryTypeName = it.delivery_type.name
                )
            }
        } else emptyList()

        val backupDto = SimBodyBackupDto(
            simulationState = simulationState,
            pumpState = pumpState,
            bodyProfiles = bodyProfiles,
            simHistory = simHistory,
            simEvents = simEvents,
            pumpHistory = pumpHistory
        )

        val jsonString = json.encodeToString(backupDto)
        mapOf("simbody.json" to jsonString)
    }

    override suspend fun importBackupData(
        backupData: Map<String, String>,
        includeHistory: Boolean,
        includeDiagnostics: Boolean
    ) = withContext(Dispatchers.IO) {
        val jsonString = backupData["simbody.json"] ?: return@withContext
        val dto = runCatching {
            json.decodeFromString<SimBodyBackupDto>(jsonString)
        }.getOrNull() ?: return@withContext

        database.withTransaction {
            database.clearAllTables()

            dto.simulationState?.let { state ->
                database.impactDao().updateSimulationState(
                    SimulationStateEntity(
                        id = 0,
                        last_simulation_timestamp = Timestamp(state.lastSimulationTimestampMs),
                        exercise_intensity = state.exerciseIntensity,
                        stress_level = state.stressLevel,
                        illness_factor = state.illnessFactor,
                        is_sensor_enabled = state.isSensorEnabled,
                        sensor_noise_factor = state.sensorNoiseFactor,
                        sensor_drift = state.sensorDrift
                    )
                )
            }

            dto.pumpState?.let { state ->
                database.pumpDao().updatePumpState(
                    PumpStateEntity(
                        id = 0,
                        battery_level = state.batteryLevel,
                        reservoir_level = state.reservoirLevel,
                        is_occluded = state.isOccluded,
                        is_primed = state.isPrimed,
                        has_hardware_error = state.hasHardwareError,
                        is_broken = state.isBroken,
                        is_suspended = state.isSuspended,
                        last_basal_delivery_timestamp = Timestamp(state.lastBasalDeliveryTimestampMs),
                        temp_basal_percent = state.tempBasalPercent,
                        temp_basal_expiry = state.tempBasalExpiryMs?.let { Timestamp(it) }
                    )
                )
            }

            dto.bodyProfiles.forEach { profile ->
                database.impactDao().insertBodyProfile(
                    BodyProfileEntity(
                        id = profile.id,
                        name = profile.name,
                        isf_blocks = profile.isfBlocks,
                        cr_blocks = profile.crBlocks,
                        liver_glucose_output_blocks = profile.liverGlucoseOutputBlocks,
                        is_active = profile.isActive
                    )
                )
            }

            if (includeHistory) {
                dto.simHistory.forEach { history ->
                    database.impactDao().insertHistory(
                        SimHistoryEntity(
                            timestamp = Timestamp(history.timestampMs),
                            bg_mg_dl = history.bgMgDl,
                            carb_impact = history.carbImpact,
                            insulin_impact = history.insulinImpact,
                            endogenous_impact = history.endogenousImpact,
                            exercise_impact = history.exerciseImpact,
                            stress_impact = history.stressImpact
                        )
                    )
                }

                dto.simEvents.forEach { event ->
                    database.impactDao().insertEvent(
                        SimEventEntity(
                            id = event.id,
                            type = event.type,
                            timestamp = Timestamp(event.timestampMs),
                            amount = InsulinAmount(event.amountIu),
                            detail_id = event.detailId,
                            insulin_origin = event.insulinOriginName?.let { runCatching { InsulinOrigin.valueOf(it) }.getOrNull() }
                        )
                    )
                }

                dto.pumpHistory.forEach { history ->
                    database.pumpDao().insertHistoryEntry(
                        PumpHistoryEntity(
                            id = history.id,
                            timestamp = Timestamp(history.timestampMs),
                            amount = InsulinAmount(history.amountIu),
                            delivery_type = PumpDeliveryType.valueOf(history.deliveryTypeName)
                        )
                    )
                }
            }
        }

        bodyModel.loadState()
        pumpDevice.loadState()
    }

    override suspend fun purgeData(
        cutoffs: Map<DataRetentionCategory, Timestamp?>
    ) = withContext(Dispatchers.IO) {
        val simCutoff = cutoffs[DataRetentionCategory.GLUCOSE_READINGS] ?: cutoffs[DataRetentionCategory.THERAPY_HISTORY]
        if (simCutoff != null) {
            database.impactDao().deleteOldHistory(simCutoff)
            database.impactDao().deleteOldEvents(simCutoff)
        }
        val pumpCutoff = cutoffs[DataRetentionCategory.THERAPY_HISTORY]
        if (pumpCutoff != null) {
            database.pumpDao().deleteOldHistory(pumpCutoff)
        }
    }

    fun getGlucoseSource(): GlucoseSource = SimBodyGlucoseSource(
        glucoseReadings = _glucoseReadings.asSharedFlow(),
        onStart = { heartbeat?.triggerImmediateStep() }
    )
    fun getInsulinPump(): InsulinPump = SimBodyInsulinPump(pumpDevice)

    companion object {
        const val PLUGIN_ID = "de.dh.daps.plugin.simbody"
    }
}