package de.dh.daps.ui.screens.mealcorrectionbolus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.DEFAULT_BG_LOW_THRESHOLD_MGDL
import de.dh.daps.common.DEFAULT_BG_TARGET_MGDL
import de.dh.daps.common.DEFAULT_CR_GRAM_PER_UNIT
import de.dh.daps.common.DEFAULT_ISF_MGDL_PER_UNIT
import de.dh.daps.common.ID_MEAL_STANDARD
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.MEAL_REMINDER_MIN_FUTURE_MINUTES
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.data.max
import de.dh.daps.common.domain.model.food.FoodItem
import de.dh.daps.common.domain.model.therapy.DeferredBolus
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.common.domain.model.therapy.getDefaultStandardMealType
import de.dh.daps.core.SystemRegistry
import de.dh.daps.core.aps.BolusCalculationMath
import de.dh.daps.core.aps.BolusProjections
import de.dh.daps.core.aps.MealBolusContext
import de.dh.daps.core.therapy.TreatmentLock
import de.dh.daps.ui.common.formatters.formatTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

sealed interface SubmissionStatus {
    object NotSubmitted : SubmissionStatus
    object Submitting : SubmissionStatus
    object Success : SubmissionStatus
}

/**
 * UI-specific model for planned insulin that includes an absolute timestamp for display and execution.
 */
data class PlannedInsulinUiModel(
    val amount: InsulinAmount,
    val timestamp: Timestamp,
    val timeFromMeal: Minutes,
    val timeFromNow: Minutes,
    val partWeight: Int?
) {
    /**
     * Updates the absolute timestamp and UI offset based on a (potentially moved) meal time.
     * Maintains the anchor to the meal but ensures the dose is not in the past.
     */
    fun updateForMealTime(newMealTimestamp: Timestamp, now: Timestamp): PlannedInsulinUiModel {
        val target = newMealTimestamp + timeFromMeal
        val coerced = if (target < now) now else target
        return copy(
            timestamp = coerced,
            timeFromNow = Minutes.timeDifference(now, coerced)
        )
    }

    /**
     * Updates the UI model based on a manual change of the absolute administration time.
     * Recalculates the anchor to the meal and the UI offset.
     */
    fun updateAbsoluteTime(newTimestamp: Timestamp, mealTimestamp: Timestamp, now: Timestamp): PlannedInsulinUiModel {
        val coerced = if (newTimestamp < now) now else newTimestamp
        return copy(
            timestamp = coerced,
            timeFromMeal = Minutes.timeDifference(mealTimestamp, coerced),
            timeFromNow = Minutes.timeDifference(now, coerced)
        )
    }

    companion object {
        /**
         * Creates a new UI model from a core planned insulin definition.
         */
        fun create(
            amount: InsulinAmount,
            timeFromMeal: Minutes,
            mealTimestamp: Timestamp,
            now: Timestamp,
            partWeight: Int? = null
        ): PlannedInsulinUiModel {
            val target = mealTimestamp + timeFromMeal
            val coerced = if (target < now) now else target
            return PlannedInsulinUiModel(
                amount = amount,
                timestamp = coerced,
                timeFromMeal = timeFromMeal,
                timeFromNow = Minutes.timeDifference(now, coerced),
                partWeight = partWeight
            )
        }
    }
}

/**
 * ViewModel for the Meal Bolus screen, managing the calculation cascade and temporal dependencies.
 *
 * ## Calculation Cascade & Dependencies (Stages):
 * 1. **Initial Proposal:** Current BG -> Suggested IMI -> Suggested Meal Time (T_meal).
 * 2. **Meal Context:** T_meal -> Projections at T_meal (IOB, COB, projected BG).
 * 3. **Bolus Suggestion:** (Carbs + Meal Type) AND (Projections @ T_meal) -> Proposed Bolus Amount.
 * 4. **Insulin Plan:** Bolus Amount + Meal Type -> Insulin Distribution Plan (Relative Offsets to T_meal).
 * 5. **Execution:** T_meal + Relative Offsets -> Absolute execution timestamps.
 *
 * ## Rules for Manual Changes:
 * - **T_meal:** Changing the meal time manually updates the IMI (offset). T_meal remains relative and slides
 *   with system time via the ticker to maintain this offset until submission. A change of T_meal
 *   conceptually also changes the projections and so all calculated boluses but for UI stability,
 *   the user must trigger the projections refresh manually.
 * - **Carbs/Meal Type:** Triggers Stage 3 & 4 (recalculates bolus and plan distribution).
 * - **Bolus Amount:** Triggers Stage 4 (recalculates plan distribution based on the new amount).
 * - **Plan Offsets:** Manually changing a plan time fixes its relative offset to T_meal.
 *
 * ## Temporal Stability:
 * - Projection data (IOB, COB, BG) is kept stable until an explicit refresh is triggered (Refresh Button).
 * - The UI indicates "stale" data if the reference timestamp differs more than 4 minutes from the
 *   new meal time.
 */
/**
 * User inputs for the meal bolus.
 */
data class MealInput(
    val carbsGrams: Double = 0.0,
    val selectedMealType: MealType? = null,
    val manualBolus: InsulinAmount = InsulinAmount.ZERO,
    val mealTimestamp: Timestamp = Timestamp.now(),
    val mealTimeFromNow: Minutes = Minutes(0)
)

/**
 * Detailed bolus calculation breakdown (Stage 3).
 */
data class BolusCalculationDetails(
    val mealPart: InsulinAmount = InsulinAmount.ZERO,
    val bgCorrectionPart: InsulinAmount = InsulinAmount.ZERO,
    val iobPart: InsulinAmount = InsulinAmount.ZERO,
    val cobPart: InsulinAmount = InsulinAmount.ZERO,
    val futureCarbsPart: InsulinAmount = InsulinAmount.ZERO,
    val deferredBolusPart: InsulinAmount = InsulinAmount.ZERO,
    val proposedTotal: InsulinAmount = InsulinAmount.ZERO
) {
    val netCorrectionPart: InsulinAmount
        get() = bgCorrectionPart - iobPart + cobPart + futureCarbsPart - deferredBolusPart
}

data class ConflictingMealInfo(
    val time: String,
    val carbGrams: Double
)

data class MealCorrectionBolusUiState(
    val isLoading: Boolean = true,
    val input: MealInput = MealInput(),
    val projections: BolusProjections = BolusProjections(),
    val isProjectionsStale: Boolean = false,
    val suggestedCarbsGrams: Double = 0.0,
    val suggestedImi: Minutes? = null,
    val calculation: BolusCalculationDetails = BolusCalculationDetails(),
    val insulinPlan: List<PlannedInsulinUiModel> = emptyList(),
    val mealTypes: List<MealType> = emptyList(),
    val targetBg: BgValue = BgValue.fromMgDl(DEFAULT_BG_TARGET_MGDL),
    val lowThreshold: BgValue = BgValue.fromMgDl(DEFAULT_BG_LOW_THRESHOLD_MGDL),
    val isf: BgDelta = BgDelta.fromMgDl(DEFAULT_ISF_MGDL_PER_UNIT.toInt()),
    val cr: Double = DEFAULT_CR_GRAM_PER_UNIT,
    val isBolusPlanDialogOpen: Boolean = false,
    val isMealReminderEnabled: Boolean = false,
    val isMealReminderAllowed: Boolean = false,
    val showCloseBanner: Boolean = false,
    val submissionStatus: SubmissionStatus = SubmissionStatus.NotSubmitted,
    val conflictingMeal: ConflictingMealInfo? = null
)

class MealCorrectionBolusViewModel(
    private val registry: SystemRegistry
) : ViewModel() {
    private val _uiState = MutableStateFlow(MealCorrectionBolusUiState())
    val uiState: StateFlow<MealCorrectionBolusUiState> = _uiState.asStateFlow()

    private val therapyManager = registry.therapyManager
    private val recommendationManager = registry.recommendationManager
    private val reminderManager = registry.reminderManager
    private val treatmentRepository = registry.treatmentRepository
    private val bolusCorrectionCalculator = registry.systemOrchestrator.getBolusCorrectionCalculator()

    private var calculationJob: kotlinx.coroutines.Job? = null
    private var existingMeals: List<MealEntry> = emptyList()

    private suspend fun calculateMealBolusContext(
        mealTimestamp: Timestamp = _uiState.value.input.mealTimestamp
    ): MealBolusContext {
        val activeRecs = recommendationManager.recommendations.value
        val rescueCarbsGrams = activeRecs.carbs?.amountInGram?.toDouble() ?: 0.0
        val recommendedBolusAmount = activeRecs.bolus?.amount
        return bolusCorrectionCalculator.calculateMealBolusContext(
            mealTimestamp = mealTimestamp,
            rescueCarbsGrams = rescueCarbsGrams,
            recommendedBolusAmount = recommendedBolusAmount
        )
    }

    init {
        viewModelScope.launch {
            val now = Timestamp.now()
            existingMeals = treatmentRepository.getMeals(from = now.minusHours(10), to = now.plusHours(3))
            val isf = therapyManager.getIsfFactor(now)
            val cr = therapyManager.getCrFactor(now)
            val bgSettings = therapyManager.getBgSettings(now)
            val targetBg = bgSettings.first
            val lowThreshold = bgSettings.second
            val mealTypes = treatmentRepository.getAllMealTypes()

            val context = calculateMealBolusContext(now)

            val suggestedImi = context.suggestedImi
            val initialSuggestedCarbsGrams = context.suggestedCarbsGrams
            val hasCarbs = initialSuggestedCarbsGrams > 0.0

            _uiState.update {
                val mealTimeFromNow = if (hasCarbs) max(Minutes.ZERO, suggestedImi ?: Minutes.ZERO) else Minutes.ZERO
                val initialMealTimestamp = if (hasCarbs) now + mealTimeFromNow else now
                val isReminderAllowed = hasCarbs && initialMealTimestamp >= now + Minutes(MEAL_REMINDER_MIN_FUTURE_MINUTES.toShort())
                it.copy(
                    isLoading = false,
                    suggestedCarbsGrams = initialSuggestedCarbsGrams,
                    suggestedImi = suggestedImi,
                    input = MealInput(
                        mealTimestamp = initialMealTimestamp,
                        mealTimeFromNow = mealTimeFromNow,
                        carbsGrams = initialSuggestedCarbsGrams,
                    ),
                    mealTypes = mealTypes,
                    projections = context.projections,
                    targetBg = targetBg,
                    lowThreshold = lowThreshold,
                    isf = isf,
                    cr = if (cr == 0.0) DEFAULT_CR_GRAM_PER_UNIT else cr,
                    isMealReminderAllowed = isReminderAllowed,
                    isMealReminderEnabled = isReminderAllowed && it.isMealReminderEnabled
                )
            }
            if (hasCarbs) {
                checkMealTimeConflict(_uiState.value.input.mealTimestamp)
            }
            calculateBolus()
            startTicker()
            startCloseBannerTimer()
        }

        viewModelScope.launch {
            recommendationManager.recommendations.collect { _ ->
                val state = _uiState.value
                if (!state.isLoading) {
                    val context = calculateMealBolusContext(state.input.mealTimestamp)
                    _uiState.update { s ->
                        s.copy(
                            suggestedCarbsGrams = context.suggestedCarbsGrams,
                            suggestedImi = context.suggestedImi
                        )
                    }
                }
            }
        }
    }

    private fun findConflictingMeal(mealTimestamp: Timestamp): ConflictingMealInfo? {
        val fiveMinutesMs = 5 * 60 * 1000L
        val conflictingMeal = existingMeals
            .filter { abs(mealTimestamp.ms - it.timestamp.ms) < fiveMinutesMs }
            .minByOrNull { abs(mealTimestamp.ms - it.timestamp.ms) }

        return conflictingMeal?.let {
            ConflictingMealInfo(
                time = formatTime(it.timestamp, registry.appContext),
                carbGrams = it.carbGrams
            )
        }
    }

    private fun checkMealTimeConflict(mealTimestamp: Timestamp) {
        val conflictingMeal = findConflictingMeal(mealTimestamp)
        _uiState.update { it.copy(conflictingMeal = conflictingMeal) }
    }

    fun onCarbsChange(grams: Double) {
        val clampedGrams = max(0.0, grams)
        val now = Timestamp.now()

        _uiState.update { state ->
            val wasZero = state.input.carbsGrams == 0.0
            val isZero = clampedGrams == 0.0

            val newInput = if (isZero) {
                state.input.copy(
                    carbsGrams = 0.0,
                    mealTimestamp = now,
                    mealTimeFromNow = Minutes.ZERO
                )
            } else if (wasZero) {
                val suggestedMinutes = max(Minutes.ZERO, state.suggestedImi ?: Minutes.ZERO)
                state.input.copy(
                    carbsGrams = clampedGrams,
                    mealTimestamp = now + suggestedMinutes,
                    mealTimeFromNow = suggestedMinutes
                )
            } else {
                state.input.copy(carbsGrams = clampedGrams)
            }

            val isReminderAllowed = !isZero && newInput.mealTimestamp >= now + Minutes(MEAL_REMINDER_MIN_FUTURE_MINUTES.toShort())

            state.copy(
                input = newInput,
                conflictingMeal = if (isZero) null else state.conflictingMeal,
                isMealReminderAllowed = isReminderAllowed,
                isMealReminderEnabled = isReminderAllowed && state.isMealReminderEnabled
            )
        }
        if (clampedGrams > 0.0) {
            checkMealTimeConflict(_uiState.value.input.mealTimestamp)
        }
        calculateBolus()
    }

    fun onApplySuggestedCarbs() {
        val state = _uiState.value
        if (state.suggestedCarbsGrams > 0.0) {
            onCarbsChange(state.suggestedCarbsGrams)
        }
    }

    fun onMealTimeChange(timestamp: Timestamp) {
        if (_uiState.value.input.carbsGrams == 0.0) return

        val now = Timestamp.now()
        val rawOffset = Minutes.timeDifference(now, timestamp)
        val offsetMinutes = BolusCalculationMath.roundTo5Minutes(rawOffset).coerceIn(Minutes(-30), Minutes(60))
        val newMealTimestamp = now + offsetMinutes
        val isReminderAllowed = newMealTimestamp >= now + Minutes(MEAL_REMINDER_MIN_FUTURE_MINUTES.toShort())

        viewModelScope.launch {
            val context = calculateMealBolusContext(newMealTimestamp)

            _uiState.update { state ->
                state.copy(
                    input = state.input.copy(
                        mealTimestamp = newMealTimestamp,
                        mealTimeFromNow = offsetMinutes
                    ),
                    projections = context.projections,
                    suggestedCarbsGrams = context.suggestedCarbsGrams,
                    suggestedImi = context.suggestedImi,
                    isMealReminderAllowed = isReminderAllowed,
                    isMealReminderEnabled = isReminderAllowed && state.isMealReminderEnabled
                )
            }
            checkMealTimeConflict(newMealTimestamp)
            calculateBolus()
        }
    }

    fun onApplySuggestedImi() {
        val state = _uiState.value
        if (state.input.carbsGrams == 0.0) return

        val suggestedMinutes = max(0, (state.suggestedImi ?: return).value.toInt())
        if (suggestedMinutes > 0) {
            val now = Timestamp.now()
            val targetTimestamp = now + Minutes(suggestedMinutes.toShort())
            onMealTimeChange(targetTimestamp)
        }
    }

    fun onRefreshProjections() {
        viewModelScope.launch {
            val state = _uiState.value
            val context = calculateMealBolusContext(state.input.mealTimestamp)

            _uiState.update {
                it.copy(
                    projections = context.projections,
                    suggestedCarbsGrams = context.suggestedCarbsGrams,
                    suggestedImi = context.suggestedImi,
                )
            }
            calculateBolus()
        }
    }

    fun onMealTypeChange(mealType: MealType) {
        _uiState.update { it.copy(input = it.input.copy(selectedMealType = mealType)) }
        calculateBolus()
    }

    fun onFoodSelected(foodItem: FoodItem) {
        val matchedMealType = foodItem.mealTypeId?.let { id ->
            _uiState.value.mealTypes.find { it.id == id }
        }

        _uiState.update { state ->
            state.copy(
                input = state.input.copy(
                    carbsGrams = max(0.0, foodItem.carbsGrams),
                    selectedMealType = matchedMealType ?: state.input.selectedMealType
                )
            )
        }
        calculateBolus()
    }

    fun onManualBolusChange(amount: Double) {
        _uiState.update { it.copy(input = it.input.copy(manualBolus = InsulinAmount(amount).coerceAtLeast(InsulinAmount.ZERO))) }
        recalculateInsulinPlanTimes() // Re-calculate distribution if manual amount changes
    }

    fun onOpenBolusPlanDialog() {
        _uiState.update { it.copy(isBolusPlanDialogOpen = true) }
    }

    fun onCloseBolusPlanDialog() {
        _uiState.update { it.copy(isBolusPlanDialogOpen = false) }
    }

    fun onUpdateBolusTime(index: Int, newTimestamp: Timestamp) {
        val now = Timestamp.now()

        _uiState.update { s ->
            val newPlan = s.insulinPlan.toMutableList()
            if (index in newPlan.indices) {
                newPlan[index] = newPlan[index].updateAbsoluteTime(newTimestamp, s.input.mealTimestamp, now)
            }
            s.copy(insulinPlan = newPlan)
        }
    }

    fun onUpdateBolusAmount(index: Int, newAmount: InsulinAmount) {
        val coercedAmount = newAmount.coerceAtLeast(InsulinAmount.ZERO)
        _uiState.update { s ->
            val newPlan = s.insulinPlan.toMutableList()
            if (index in newPlan.indices) {
                newPlan[index] = newPlan[index].copy(amount = coercedAmount)
            }
            val totalInsulin = newPlan.fold(InsulinAmount.ZERO) { acc, next -> acc + next.amount }
            s.copy(
                insulinPlan = newPlan,
                input = s.input.copy(manualBolus = totalInsulin)
            )
        }
    }

    fun onAddDeferredBolus() {
        val now = Timestamp.now()
        _uiState.update { s ->
            val lastTimestamp = s.insulinPlan.lastOrNull()?.timestamp ?: s.input.mealTimestamp
            val newTimestamp = if (lastTimestamp < now) now + Minutes(30) else lastTimestamp + Minutes(30)
            val defaultAmount = InsulinAmount(1.0)
            val newModel = PlannedInsulinUiModel.create(
                amount = defaultAmount,
                timeFromMeal = Minutes.timeDifference(s.input.mealTimestamp, newTimestamp),
                mealTimestamp = s.input.mealTimestamp,
                now = now
            )
            val newPlan = s.insulinPlan + newModel
            val totalInsulin = newPlan.fold(InsulinAmount.ZERO) { acc, next -> acc + next.amount }
            s.copy(
                insulinPlan = newPlan,
                input = s.input.copy(manualBolus = totalInsulin)
            )
        }
    }

    fun onRemoveDeferredBolus(index: Int) {
        _uiState.update { s ->
            val newPlan = s.insulinPlan.toMutableList()
            if (index in newPlan.indices) {
                newPlan.removeAt(index)
            }
            val totalInsulin = newPlan.fold(InsulinAmount.ZERO) { acc, next -> acc + next.amount }
            s.copy(
                insulinPlan = newPlan,
                input = s.input.copy(manualBolus = totalInsulin)
            )
        }
    }

    fun onToggleMealReminder() {
        if (!_uiState.value.isMealReminderAllowed) return
        _uiState.update { it.copy(isMealReminderEnabled = !it.isMealReminderEnabled) }
    }

    private fun calculateBolus() {
        calculationJob?.cancel()
        calculationJob = viewModelScope.launch {
            val state = _uiState.value

            val context = calculateMealBolusContext(state.input.mealTimestamp)

            val result = bolusCorrectionCalculator.calculateBolusParts(
                carbsGrams = state.input.carbsGrams,
                context = context
            )

            _uiState.update {
                it.copy(
                    projections = context.projections,
                    suggestedCarbsGrams = context.suggestedCarbsGrams,
                    suggestedImi = context.suggestedImi,
                    calculation = BolusCalculationDetails(
                        mealPart = result.mealPart,
                        bgCorrectionPart = result.bgCorrectionPart,
                        iobPart = result.iobPart,
                        cobPart = result.cobPart,
                        futureCarbsPart = result.futureCarbsPart,
                        deferredBolusPart = result.deferredBolusPart,
                        proposedTotal = result.totalProposed,
                    ),
                    input = it.input.copy(
                        manualBolus = result.totalProposed
                    )
                )
            }
            recalculateInsulinPlanTimesS(context)
        }
    }

    private fun recalculateInsulinPlanTimes() {
        viewModelScope.launch {
            recalculateInsulinPlanTimesS()
        }
    }

    private suspend fun recalculateInsulinPlanTimesS(context: MealBolusContext? = null) {
        val state = _uiState.value
        val now = Timestamp.now()

        val hasCarbs = state.input.carbsGrams > 0.0
        val actualContext = context ?: calculateMealBolusContext(if (hasCarbs) state.input.mealTimestamp else now)
        val suggestedImi = if (hasCarbs) (actualContext.suggestedImi ?: Minutes.ZERO) else Minutes.ZERO
        val mealType = if (hasCarbs) state.input.selectedMealType else null
        val mealTimestamp = if (hasCarbs) state.input.mealTimestamp else now

        val pumpInsulinType = therapyManager.getPumpInsulinType()
        val newPlan = bolusCorrectionCalculator.distributeInsulinPlan(
            manualBolus = state.input.manualBolus,
            insulinType = pumpInsulinType,
            netCorrection = state.calculation.netCorrectionPart,
            mealType = mealType,
            imi = suggestedImi
        )

        val uiPlan = newPlan.map { core ->
            PlannedInsulinUiModel.create(
                amount = core.amount,
                timeFromMeal = core.timeFromMeal,
                mealTimestamp = mealTimestamp,
                now = now,
                partWeight = core.partWeight
            )
        }
        _uiState.update { it.copy(insulinPlan = uiPlan) }
    }

    fun submit(lock: TreatmentLock, onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.submissionStatus != SubmissionStatus.NotSubmitted) return

        viewModelScope.launch {
            _uiState.update { it.copy(submissionStatus = SubmissionStatus.Submitting) }
            try {
                // 1. Record Meal
                var mealEntry: MealEntry? = null
                if (state.input.carbsGrams > 0) {
                    var mealType = state.input.selectedMealType
                    if (mealType == null) {
                        mealType = treatmentRepository.getAllMealTypes().find { it.id == ID_MEAL_STANDARD }
                            ?: getDefaultStandardMealType(registry.appContext).also {
                                treatmentRepository.insertOrUpdateMealType(it)
                            }
                    }
                    mealEntry = MealEntry(
                        timestamp = state.input.mealTimestamp,
                        carbGrams = state.input.carbsGrams,
                        mealType = mealType
                    )
                    treatmentRepository.addMealEntry(mealEntry)

                    // Schedule reminder
                    if (state.isMealReminderEnabled) {
                        reminderManager.createMealReminder(
                            mealTimestamp = state.input.mealTimestamp,
                            mealId = mealEntry.id
                        )
                    }
                }

                // 2. Deliver Insulin Plan
                if (state.insulinPlan.isNotEmpty()) {
                    val now = Timestamp.now()
                    val immediateBolus = state.insulinPlan.filter { it.timestamp <= now + Minutes(1) }
                        .fold(InsulinAmount.ZERO) { acc, next -> acc + next.amount }

                    val deferredBoluses = state.insulinPlan.filter { it.timestamp > now + Minutes(1) }
                        .map { DeferredBolus(id = ID_UNDEFINED, amount = it.amount, timestamp = it.timestamp, mealId = mealEntry?.id) }

                    if (immediateBolus > InsulinAmount.ZERO) {
                        therapyManager.issueBolus(
                            treatmentLock = lock,
                            amount = immediateBolus,
                            meal = mealEntry,
                            correctionPart = state.calculation.netCorrectionPart
                        )
                    }

                    deferredBoluses.forEach {
                        therapyManager.addDeferredBolus(lock, it)
                    }
                }

                recommendationManager.clearRecommendations()

                _uiState.update { it.copy(submissionStatus = SubmissionStatus.Success) }
                onSuccess()
            } catch (_: Exception) {
                // TODO: Error handling
                _uiState.update { it.copy(submissionStatus = SubmissionStatus.NotSubmitted) }
            }
        }
    }

    private fun startTicker() {
        viewModelScope.launch {
            while (true) {
                delay(5.seconds)
                val now = Timestamp.now()
                _uiState.update { state ->
                    if (state.submissionStatus != SubmissionStatus.NotSubmitted) return@update state

                    val hasCarbs = state.input.carbsGrams > 0.0

                    if (!hasCarbs) {
                        val updatedPlan = state.insulinPlan.map { item ->
                            item.updateForMealTime(now, now)
                        }
                        return@update state.copy(
                            input = state.input.copy(mealTimestamp = now, mealTimeFromNow = Minutes.ZERO),
                            insulinPlan = updatedPlan,
                            isProjectionsStale = false,
                            conflictingMeal = null,
                            isMealReminderAllowed = false,
                            isMealReminderEnabled = false
                        )
                    }

                    // 1. Let meal time "slide" with now (keeping IMI constant)
                    val newMealTimestamp = now + state.input.mealTimeFromNow

                    // 2. Check for stale projections (> 4 mins old)
                    val isStale = (newMealTimestamp - state.projections.timestamp) >= registry.timeService.tickInterval.inMs()

                    // 3. Update absolute times in insulin plan (based on sliding meal time)
                    val updatedPlan = state.insulinPlan.map { item ->
                        item.updateForMealTime(newMealTimestamp, now)
                    }

                    // 4. Check for conflicting meal time
                    val conflictingMeal = findConflictingMeal(newMealTimestamp)

                    val isReminderAllowed = newMealTimestamp >= now + Minutes(MEAL_REMINDER_MIN_FUTURE_MINUTES.toShort())

                    state.copy(
                        input = state.input.copy(mealTimestamp = newMealTimestamp),
                        insulinPlan = updatedPlan,
                        isProjectionsStale = isStale,
                        conflictingMeal = conflictingMeal,
                        isMealReminderAllowed = isReminderAllowed,
                        isMealReminderEnabled = if (!isReminderAllowed) false else state.isMealReminderEnabled
                    )
                }
            }
        }
    }

    private fun startCloseBannerTimer() {
        viewModelScope.launch {
            delay(5.minutes)
            _uiState.update { it.copy(showCloseBanner = true) }
        }
    }

    companion object {
        class Factory(
            private val registry: SystemRegistry
        ) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return MealCorrectionBolusViewModel(registry) as T
            }
        }
    }
}