package de.dh.daps.plugin.simbody

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import de.dh.daps.common.domain.calculation.CarbCurveComponent
import de.dh.daps.common.domain.calculation.InsulinCurve
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.data.Block
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinOrigin
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.common.domain.model.data.getAmountForMinute
import de.dh.daps.common.domain.model.therapy.getDefaultMealTypes
import de.dh.daps.common.domain.model.therapy.getDefaultStandardMealType
import de.dh.daps.plugin.simbody.SimBodyInsulinPump.Companion.SIM_PUMP_MIN_BOLUS_INCREMENT
import de.dh.daps.plugin.simbody.model.BodyProfile
import de.dh.daps.plugin.simbody.repository.db.SimBodyDao
import de.dh.daps.plugin.simbody.repository.db.SimEventEntity
import de.dh.daps.plugin.simbody.repository.db.SimHistoryEntity
import de.dh.daps.plugin.simbody.repository.db.SimulationStateEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray

data class Impacts(
    val carbImpact: Double,
    val insulinImpact: Double,
    val endogenousImpact: Double,
    val exerciseImpact: Double,
    val stressImpact: Double,
    val currentTimestamp: Timestamp
)

data class SimInsulinApplication(
    val timestamp: Timestamp,
    val amount: InsulinAmount,
    val peak: Minutes,
    val dia: Minutes
)

/**
 * Models a diabetic's body for simulation purposes.
 * It tracks blood glucose levels influenced by meals, insulin, exercise, and health states.
 */
class BodyModel(
    val initialProfile: BodyProfile,
    private val simBodyDao: SimBodyDao? = null,
    context: Context
) {
    private val scope = CoroutineScope(Dispatchers.IO)

    // Simulation Defaults (independent of database)
    private val defaultInsulinType = InsulinType(
        id = "sim-aspart-id",
        name = "Sim Aspart",
        activeSubstance = "Insulin aspart",
        dia = Minutes.ofHours(5),
        peak = Minutes(75)
    )

    private val defaultMealType = getDefaultStandardMealType(context)

    // Inputs (historical data) - using Compose state for UI updates
    val meals = mutableStateListOf<MealEntry>()
    val insulinApplications = mutableStateListOf<SimInsulinApplication>()
    val impactHistory = mutableStateListOf<Impacts>()

    // Health factors (external influences, controlled via UI)
    private val _exerciseIntensity = MutableStateFlow(0.0)
    var exerciseIntensity: Double
        get() = _exerciseIntensity.value
        set(value) {
            _exerciseIntensity.value = value
            persistState()
        }
    val exerciseIntensityFlow: StateFlow<Double> = _exerciseIntensity.asStateFlow()

    private val _illnessFactor = MutableStateFlow(1.0)
    var illnessFactor: Double
        get() = _illnessFactor.value
        set(value) {
            _illnessFactor.value = value
            persistState()
        }
    val illnessFactorFlow: StateFlow<Double> = _illnessFactor.asStateFlow()

    private val _stressLevel = MutableStateFlow(0.0)
    var stressLevel: Double
        get() = _stressLevel.value
        set(value) {
            _stressLevel.value = value
            persistState()
        }
    val stressLevelFlow: StateFlow<Double> = _stressLevel.asStateFlow()

    private val _isSensorEnabled = MutableStateFlow(true)
    var isSensorEnabled: Boolean
        get() = _isSensorEnabled.value
        set(value) {
            _isSensorEnabled.value = value
            persistState()
        }
    val isSensorEnabledFlow: StateFlow<Boolean> = _isSensorEnabled.asStateFlow()

    private val _sensorNoiseFactor = MutableStateFlow(0.0)
    var sensorNoiseFactor: Double
        get() = _sensorNoiseFactor.value
        set(value) {
            _sensorNoiseFactor.value = value
            persistState()
        }
    val sensorNoiseFactorFlow: StateFlow<Double> = _sensorNoiseFactor.asStateFlow()

    // Simulated Person Profile (metabolic parameters)
    private val _activeProfile = MutableStateFlow(initialProfile)
    var activeProfile: BodyProfile
        get() = _activeProfile.value
        private set(value) { _activeProfile.value = value }
    val activeProfileFlow: StateFlow<BodyProfile> = _activeProfile.asStateFlow()

    val isf: Double
        get() = activeProfile.isfBlocks.getAmountForMinute(Timestamp.now().minutesSinceMidnight())

    val cr: Double
        get() = activeProfile.crBlocks.getAmountForMinute(Timestamp.now().minutesSinceMidnight())

    val liverGlucoseOutputGph: Double
        get() = activeProfile.liverGlucoseOutputBlocks.getAmountForMinute(Timestamp.now().minutesSinceMidnight())

    val iob: InsulinAmount
        get() {
            val now = Timestamp.now()
            return insulinApplications.fold(InsulinAmount.ZERO) { acc, bolus ->
                val curve = InsulinCurve(
                    diaMinutes = bolus.dia.value.toDouble(),
                    peakMinutes = bolus.peak.value.toDouble()
                )
                val timeSinceBolus = (now - bolus.timestamp) / 60000.0
                acc + bolus.amount * (1.0 - curve.spentFraction(timeSinceBolus)).coerceAtLeast(0.0)
            }
        }

    val cob: Double
        get() {
            val now = Timestamp.now()
            return meals.sumOf { meal ->
                meal.mealType.components.sumOf { comp ->
                    val curve = CarbCurveComponent(
                        peakMinutes = comp.peakMinutes.value.toDouble(),
                        delayMinutes = comp.delayMinutes.value.toDouble(),
                        decayMinutes = comp.decayMinutes.value.toDouble()
                    )
                    val timeSinceMeal = (now - meal.timestamp) / 60000.0
                    meal.carbGrams * (comp.weight / 100.0) * (1.0 - curve.absorbedFraction(timeSinceMeal)).coerceAtLeast(0.0)
                }
            }
        }

    fun setProfile(profile: BodyProfile) {
        activeProfile = profile
    }

    // Loading state
    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: Boolean get() = _isLoaded.value
    val isLoadedFlow: StateFlow<Boolean> = _isLoaded.asStateFlow()

    // Current state
    private val _bloodGlucose = MutableStateFlow(0.0)
    var bloodGlucose: Double
        get() = _bloodGlucose.value
        set(value) {
            _bloodGlucose.value = value
            // Explicitly persist a history entry when BG is set manually
            scope.launch {
                persistHistory(Timestamp.now(), value)
            }
            persistState()
        }
    val bloodGlucoseFlow: StateFlow<Double> = _bloodGlucose.asStateFlow()

    /**
     * Retrieves the blood glucose value from the past (delayed).
     * Falls back to current blood glucose if no past entry is available.
     */
    suspend fun getDelayedBloodGlucose(
        delayMinutes: Int,
        referenceTimestamp: Timestamp = Timestamp.now()
    ): Double {
        val dao = simBodyDao ?: return bloodGlucose
        val targetTimestamp = referenceTimestamp.minusMinutes(delayMinutes)

        // Try to find the value closest to the target time
        val delayedEntry = dao.getHistoryNear(targetTimestamp)
        if (delayedEntry != null) {
            return delayedEntry.bg_mg_dl
        }

        // Fallback: earliest available value or current blood glucose
        return dao.getEarliestHistoryEntry()?.bg_mg_dl ?: bloodGlucose
    }

    private val _lastSimulationTimestamp = MutableStateFlow(Timestamp.now())
    var lastSimulationTimestamp: Timestamp
        get() = _lastSimulationTimestamp.value
        set(value) {
            _lastSimulationTimestamp.value = value
            persistState()
        }

    fun loadState() {
        val dao = simBodyDao ?: run {
            _isLoaded.value = true
            return
        }
        scope.launch {
            try {
                // Load simulation state (UI settings)
                val state = dao.getSimulationState()
                if (state != null) {
                    _lastSimulationTimestamp.value = state.last_simulation_timestamp
                    _exerciseIntensity.value = state.exercise_intensity
                    _stressLevel.value = state.stress_level
                    _illnessFactor.value = state.illness_factor
                    _isSensorEnabled.value = state.is_sensor_enabled
                    _sensorNoiseFactor.value = state.sensor_noise_factor
                } else {
                    // First run or reset defaults
                    // Set last simulation timestamp to 5 minutes ago so heartbeat triggers immediately on start
                    _lastSimulationTimestamp.value = Timestamp.now().minusMinutes(5)
                    _exerciseIntensity.value = 0.0
                    _stressLevel.value = 0.0
                    _illnessFactor.value = 1.0
                    _isSensorEnabled.value = true
                    _sensorNoiseFactor.value = 0.0
                }

                // Load latest BG from history
                val latestHistory = dao.getLatestHistoryEntry()
                if (latestHistory != null) {
                    _bloodGlucose.value = latestHistory.bg_mg_dl
                } else {
                    _bloodGlucose.value = 120.0
                }

                // Load active profile if exists
                val activeEntity = dao.getActiveBodyProfile()
                if (activeEntity != null) {
                    activeProfile = BodyProfile(
                        crBlocks = parseBlocks(activeEntity.cr_blocks),
                        isfBlocks = parseBlocks(activeEntity.isf_blocks),
                        liverGlucoseOutputBlocks = parseBlocks(activeEntity.liver_glucose_output_blocks)
                    )
                } else {
                    activeProfile = initialProfile
                }

                val threshold = Timestamp.now().minusHours(10)

                // Load events (meals and boluses) from the last 10 hours
                val events = dao.getEventsSince(threshold)

                val loadedMeals = events.filter { it.type == "MEAL" }.map { event ->
                    MealEntry(
                        timestamp = event.timestamp,
                        carbGrams = event.amount.iu,
                        mealType = if (event.detail_id == defaultMealType.id) defaultMealType else defaultMealType
                    )
                }
                meals.clear()
                meals.addAll(loadedMeals)

                val loadedInsulin = events.filter { it.type == "BOLUS" }.map { event ->
                    val type = defaultInsulinType
                    SimInsulinApplication(
                        timestamp = event.timestamp,
                        amount = event.amount,
                        peak = type.peak,
                        dia = type.dia
                    )
                }
                insulinApplications.clear()
                insulinApplications.addAll(loadedInsulin)

                // Load impact history from unified history table
                val history = dao.getHistorySince(threshold).map { entity ->
                    Impacts(
                        carbImpact = entity.carb_impact,
                        insulinImpact = entity.insulin_impact,
                        endogenousImpact = entity.endogenous_impact,
                        exerciseImpact = entity.exercise_impact,
                        stressImpact = entity.stress_impact,
                        currentTimestamp = entity.timestamp
                    )
                }
                impactHistory.clear()
                impactHistory.addAll(history)
            } catch (e: Exception) {
                android.util.Log.e("BodyModel", "Error loading state from database", e)
                // Fallback defaults if DB fails
                if (_bloodGlucose.value == 0.0) _bloodGlucose.value = 120.0
            } finally {
                _isLoaded.value = true
            }
        }
    }

    private fun parseBlocks(json: String): List<Block> {
        val array = JSONArray(json)
        val list = mutableListOf<Block>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(Block(
                duration = Minutes(obj.getInt("duration").toShort()),
                amount = obj.getDouble("amount")
            ))
        }
        return list
    }

    private fun persistState() {
        val dao = simBodyDao ?: return
        scope.launch {
            dao.updateSimulationState(
                SimulationStateEntity(
                    last_simulation_timestamp = lastSimulationTimestamp,
                    exercise_intensity = exerciseIntensity,
                    stress_level = stressLevel,
                    illness_factor = illnessFactor,
                    is_sensor_enabled = isSensorEnabled,
                    sensor_noise_factor = sensorNoiseFactor
                )
            )
        }
    }

    private suspend fun persistHistory(
        timestamp: Timestamp,
        bg: Double,
        carbImpact: Double = 0.0,
        insulinImpact: Double = 0.0,
        endogenousImpact: Double = 0.0,
        exerciseImpact: Double = 0.0,
        stressImpact: Double = 0.0
    ) {
        val dao = simBodyDao ?: return
        dao.insertHistory(
            SimHistoryEntity(
                timestamp = timestamp,
                bg_mg_dl = bg,
                carb_impact = carbImpact,
                insulin_impact = insulinImpact,
                endogenous_impact = endogenousImpact,
                exercise_impact = exerciseImpact,
                stress_impact = stressImpact
            )
        )
    }

    /**
     * Advances the simulation state to the [currentTimestamp].
     * Calculates the delta in blood glucose based on all active influences.
     */
    suspend fun advanceTo(currentTimestamp: Timestamp = Timestamp.now()) {
        val durationMs = currentTimestamp - lastSimulationTimestamp

        val durationHours = durationMs / (1000.0 * 60 * 60)

        // Calculate deltas
        val insulinImpact = calculateInsulinImpact(lastSimulationTimestamp, currentTimestamp)
        val carbImpact = calculateCarbImpact(lastSimulationTimestamp, currentTimestamp)

        // Liver production offsets normal basal insulin.
        // Liver output is in grams of carbs per hour.
        val endogenousImpact = (liverGlucoseOutputGph / cr) * isf * durationHours

        // Exercise and Stress impact on BG level directly
        val exerciseImpact = exerciseIntensity * 60.0 * durationHours
        val stressImpact = stressLevel * 30.0 * durationHours

        // Total delta calculation
        val bgDelta = carbImpact - insulinImpact + endogenousImpact - exerciseImpact + stressImpact

        val newImpact = Impacts(carbImpact, insulinImpact, endogenousImpact, exerciseImpact, stressImpact, currentTimestamp)
        impactHistory.add(0, newImpact) // Add to top for history view

        // Update BG state - bypass setter to avoid duplicate history entry
        val newMgDl = (bloodGlucose + bgDelta).coerceIn(20.0, 500.0)
        _bloodGlucose.value = newMgDl

        // Persist history entry
        persistHistory(
            timestamp = currentTimestamp,
            bg = newMgDl,
            carbImpact = newImpact.carbImpact,
            insulinImpact = newImpact.insulinImpact,
            endogenousImpact = newImpact.endogenousImpact,
            exerciseImpact = newImpact.exerciseImpact,
            stressImpact = newImpact.stressImpact
        )

        // Bypass setter to avoid redundant persistState calls
        _lastSimulationTimestamp.value = currentTimestamp
        persistState()
        cleanup(currentTimestamp)
    }

    /**
     * Removes historical data older than 10 hours to keep the simulation performant.
     */
    private fun cleanup(currentTimestamp: Timestamp) {
        val threshold = currentTimestamp.minusHours(10)

        meals.removeIf { it.timestamp < threshold }
        insulinApplications.removeIf { it.timestamp < threshold }
        impactHistory.removeIf { it.currentTimestamp < threshold }
    }

    /**
     * Simulates eating a meal.
     */
    fun eat(carbs: Double, type: MealType? = null) {
        val entry = MealEntry(
            timestamp = Timestamp.now(),
            carbGrams = carbs,
            mealType = type ?: defaultMealType
        )
        meals.add(0, entry)

        simBodyDao?.let { dao ->
            scope.launch {
                dao.insertEvent(
                    SimEventEntity(
                        type = "MEAL",
                        timestamp = entry.timestamp,
                        amount = InsulinAmount(entry.carbGrams),
                        detail_id = entry.mealType.id
                    )
                )
            }
        }
    }

    /**
     * Simulates an insulin bolus.
     */
    fun bolus(
        amount: InsulinAmount,
        type: InsulinType? = null,
        timestamp: Timestamp = Timestamp.now()
    ) {
        if (amount < SIM_PUMP_MIN_BOLUS_INCREMENT) return

        val insulinType = type ?: defaultInsulinType
        val entry = SimInsulinApplication(
            timestamp = timestamp,
            amount = amount,
            peak = insulinType.peak,
            dia = insulinType.dia
        )
        insulinApplications.add(0, entry)

        simBodyDao?.let { dao ->
            scope.launch {
                dao.insertEvent(
                    SimEventEntity(
                        type = "BOLUS",
                        timestamp = entry.timestamp,
                        amount = entry.amount,
                        detail_id = insulinType.id,
                        insulin_origin = InsulinOrigin.Pump
                    )
                )
            }
        }
    }

    private fun calculateInsulinImpact(start: Timestamp, end: Timestamp): Double {
        var totalUnitsAbsorbed = InsulinAmount.ZERO

        for (bolus in insulinApplications) {
            val curve = InsulinCurve(
                diaMinutes = bolus.dia.value.toDouble(),
                peakMinutes = bolus.peak.value.toDouble()
            )

            val timeStart = (start - bolus.timestamp) / 60000.0
            val timeEnd = (end - bolus.timestamp) / 60000.0

            val fractionStart = curve.spentFraction(timeStart)
            val fractionEnd = curve.spentFraction(timeEnd)

            totalUnitsAbsorbed += bolus.amount * (fractionEnd - fractionStart)
        }

        // Apply resistance factors
        val currentResistance = illnessFactor + (stressLevel * 0.5)
        // Exercise increases insulin sensitivity
        val currentSensitivity = 1.0 + (exerciseIntensity * 0.5)

        return (totalUnitsAbsorbed.iu * isf) * (currentSensitivity / currentResistance)
    }

    private fun calculateCarbImpact(start: Timestamp, end: Timestamp): Double {
        var totalCarbsAbsorbed = 0.0

        for (meal in meals) {
            val type = meal.mealType
            var mealAbsorbedInWindow = 0.0

            val timeStart = (start - meal.timestamp) / 60000.0
            val timeEnd = (end - meal.timestamp) / 60000.0

            for (comp in type.components) {
                val curve = CarbCurveComponent(
                    peakMinutes = comp.peakMinutes.value.toDouble(),
                    delayMinutes = comp.delayMinutes.value.toDouble(),
                    decayMinutes = comp.decayMinutes.value.toDouble()
                )
                val fStart = curve.absorbedFraction(timeStart)
                val fEnd = curve.absorbedFraction(timeEnd)
                // Weights are stored as integers (e.g. 70 for 70%)
                mealAbsorbedInWindow += meal.carbGrams * (comp.weight / 100.0) * (fEnd - fStart)
            }
            totalCarbsAbsorbed += mealAbsorbedInWindow
        }

        // Rise from carbs depends on Insulin-to-Carb ratio (CR)
        return (totalCarbsAbsorbed / cr) * isf
    }

    companion object {
        fun getSimMealTypes(context: Context): List<MealType> = getDefaultMealTypes(context)
    }
}