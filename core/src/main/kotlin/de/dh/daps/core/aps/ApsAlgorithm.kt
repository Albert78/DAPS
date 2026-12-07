package de.dh.daps.core.aps

import de.dh.daps.common.MINUTES_PER_HOUR
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgReading
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.DeferredBolus
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.common.domain.model.therapy.PlannedInsulin

sealed class CoreIssue {
    data class NoRecentValues(val minutes: Int) : CoreIssue()
    data object NoisyValues : CoreIssue()
    data class InternalError(val message: String?) : CoreIssue()
    data class TherapyLockBusy(val since: Timestamp = Timestamp.now()) : CoreIssue()
    data class NoPumpConnection(val since: Timestamp): CoreIssue()
    data class AlgorithmInactive(val minutes: Int) : CoreIssue()
}

enum class CoreReasoning {
    INVALID_VALUES,
    SAFETY_BASAL_FALLBACK,
    LOW_PREDICTED_CARBS_SUGGESTION,
    LOW_PREDICTED_ZERO_TEMP,
    LOW_PREDICTED_ZERO_TEMP_LOW_BG,
    LOW_PREDICTED_ZERO_TEMP_TOO_MUCH_INSULIN,
    LOW_PREDICTED_LOW_BASAL,
    MEAL_BOLUS,
    MEAL_OR_CORRECTION_BOLUS,
    NORMAL_CONDITION_SAFETY_BASAL,
    LOW_RECOVERY_STABLE,
    PENDING_PUMP_JOBS,
    THERAPY_LOCK_HELD,
    INTERNAL_ERROR
}

val CORE_REASONING_DISPLAY_NAMES: Map<CoreReasoning, String> = CoreReasoning.entries.associateWith {
    it.name.replace("_", "_\u200B")
}

val CoreReasoning.displayName: String
    get() = CORE_REASONING_DISPLAY_NAMES[this] ?: name.replace("_", "_\u200B")

data class CoreInsight(
    val timestamp: Timestamp,
    val bgOriginal: BgValue,
    val bgFiltered: BgValue,
    val deviationPerTick: BgDelta,
    val futureActiveInsulin: InsulinAmount,
    val futureActiveCarbs: Double,
    val predictedBgAtCorrection: BgValue,
    val targetBg: BgValue,
    val isf: BgDelta,
    val cr: Double,
    val actionBolus: InsulinAmount? = null,
    val actionTempBasalPercent: Int? = null,
    val actionTempBasalDuration: Minutes? = null,
    val reasoning: CoreReasoning
)

data class DeferredBolusUpdate(
    val id: Long,
    val newAmount: InsulinAmount
)

data class TempBasalResult(
    val percent: Int,
    val duration: Minutes
) {
    val durationInHours: Int
        get() = if (duration == Minutes.ZERO) 0 else ((duration.value.toInt() - 1) / MINUTES_PER_HOUR + 1)
}

fun formatErrorMessage(message: String, e: Exception): String =
    message + ": " + (e.message ?: e.javaClass.simpleName)

data class CalculationResult(
    val carbsInGHint: Int?,
    val tempBasal: TempBasalResult?,
    val clearTempBasal: Boolean,
    val bolus: InsulinAmount?,
    val handledDeferredBoluses: List<DeferredBolus>?,
    val correctionPart: InsulinAmount = InsulinAmount.ZERO,
    val deferredBolusUpdates: List<DeferredBolusUpdate>? = null,
    val basalPart: InsulinAmount = InsulinAmount.ZERO,
    val coreIssues: Set<CoreIssue>?,
    val reasoning: CoreReasoning,
    val metrics: CoreInsight? = null
) {
    fun withMetrics(insight: CoreInsight): CalculationResult {
        return this.copy(
            metrics = insight.copy(
                reasoning = this.reasoning,
                actionBolus = this.bolus,
                actionTempBasalPercent = this.tempBasal?.percent,
                actionTempBasalDuration = this.tempBasal?.duration
            )
        )
    }

    companion object {
        fun safetyBasal(reasoning: CoreReasoning = CoreReasoning.SAFETY_BASAL_FALLBACK): CalculationResult = CalculationResult(
            carbsInGHint = null,
            tempBasal = null,
            clearTempBasal = true,
            bolus = null,
            handledDeferredBoluses = null,
            coreIssues = null,
            reasoning = reasoning
        )

        fun normalSafetyBasal(reasoning: CoreReasoning = CoreReasoning.NORMAL_CONDITION_SAFETY_BASAL): CalculationResult = CalculationResult(
            carbsInGHint = null,
            tempBasal = null,
            clearTempBasal = true,
            bolus = null,
            handledDeferredBoluses = null,
            coreIssues = null,
            reasoning = reasoning
        )

        fun tempBasal(percent: Int, duration: Minutes) = CalculationResult(
            carbsInGHint = null,
            tempBasal = TempBasalResult(
                percent = percent,
                duration = duration
            ),
            clearTempBasal = false,
            bolus = null,
            handledDeferredBoluses = null,
            coreIssues = null,
            reasoning = CoreReasoning.LOW_PREDICTED_LOW_BASAL
        )

        fun zeroTemp(
            duration: Minutes = Minutes.ONE_HOUR,
            reasoning: CoreReasoning = CoreReasoning.LOW_PREDICTED_ZERO_TEMP_LOW_BG
        ): CalculationResult = CalculationResult(
            carbsInGHint = null,
            tempBasal = TempBasalResult(
                percent = 0,
                duration = duration
            ),
            clearTempBasal = false,
            bolus = null,
            handledDeferredBoluses = null,
            coreIssues = null,
            reasoning = reasoning
        )

        fun zeroTempLowBg(duration: Minutes = Minutes.ONE_HOUR): CalculationResult = zeroTemp(
            duration = duration,
            reasoning = CoreReasoning.LOW_PREDICTED_ZERO_TEMP_LOW_BG
        )

        fun zeroTempTooMuchInsulin(duration: Minutes = Minutes.ONE_HOUR): CalculationResult = zeroTemp(
            duration = duration,
            reasoning = CoreReasoning.LOW_PREDICTED_ZERO_TEMP_TOO_MUCH_INSULIN
        )

        fun carbsSuggestion(carbsInGHint: Int?) = CalculationResult(
            carbsInGHint = carbsInGHint,
            tempBasal = TempBasalResult(percent = 0, duration = Minutes.ONE_HOUR),
            clearTempBasal = false,
            bolus = null,
            handledDeferredBoluses = null,
            coreIssues = null,
            reasoning = CoreReasoning.LOW_PREDICTED_CARBS_SUGGESTION
        )

        fun mealBolus(
            bolusAmount: InsulinAmount,
            handledDeferredBoluses: MutableList<DeferredBolus>,
            deferredBolusUpdates: List<DeferredBolusUpdate>? = null
        ) = CalculationResult(
            carbsInGHint = null,
            tempBasal = null,
            clearTempBasal = true,
            bolus = bolusAmount,
            handledDeferredBoluses = handledDeferredBoluses,
            correctionPart = InsulinAmount.ZERO,
            deferredBolusUpdates = deferredBolusUpdates,
            basalPart = InsulinAmount.ZERO,
            coreIssues = null,
            reasoning = CoreReasoning.MEAL_BOLUS
        )

        fun mealOrCorrectionBolus(
            bolusAmount: InsulinAmount,
            handledDeferredBoluses: MutableList<DeferredBolus>,
            correctionPart: InsulinAmount,
            deferredBolusUpdates: List<DeferredBolusUpdate>? = null
        ) = CalculationResult(
            carbsInGHint = null,
            tempBasal = null,
            clearTempBasal = true,
            bolus = bolusAmount,
            handledDeferredBoluses = handledDeferredBoluses,
            correctionPart = correctionPart,
            deferredBolusUpdates = deferredBolusUpdates,
            basalPart = InsulinAmount.ZERO,
            coreIssues = null,
            reasoning = CoreReasoning.MEAL_OR_CORRECTION_BOLUS
        )

        fun coreIssue(issue: CoreIssue, reasoning: CoreReasoning) = CalculationResult(
            carbsInGHint = null,
            tempBasal = null,
            clearTempBasal = true,
            bolus = null,
            handledDeferredBoluses = null,
            coreIssues = setOf(issue),
            reasoning = reasoning
        )

        fun internalError(message: String, e: Exception) = CalculationResult(
            carbsInGHint = null,
            tempBasal = null,
            clearTempBasal = true,
            bolus = null,
            handledDeferredBoluses = null,
            coreIssues = setOf(CoreIssue.InternalError(
                formatErrorMessage(message, e)
            )),
            reasoning = CoreReasoning.INTERNAL_ERROR
        )
    }
}

interface ApsAlgorithm {
    suspend fun onNewBgReading(reading: BgReading)
    suspend fun updateTherapySettings()
    suspend fun updateMeals()
    suspend fun updateInsulin()
    suspend fun recalculate(): CalculationResult
    suspend fun getAssumedBg(timestamp: Timestamp): BgValue
    fun getBolusCorrectionCalculator(): BolusCorrectionCalculator
}

class NoopAlgorithm: ApsAlgorithm {
    override suspend fun onNewBgReading(reading: BgReading) {
        // Do nothing
    }

    override suspend fun updateTherapySettings() {
        // Do nothing
    }

    override suspend fun updateMeals() {
        // Do nothing
    }

    override suspend fun updateInsulin() {
        // Do nothing
    }

    override suspend fun recalculate(): CalculationResult {
        return CalculationResult.normalSafetyBasal()
    }

    override suspend fun getAssumedBg(timestamp: Timestamp): BgValue {
        return BgValue.INVALID
    }

    override fun getBolusCorrectionCalculator(): BolusCorrectionCalculator {
        return object : BolusCorrectionCalculator {
            override suspend fun calculateBolusProjections(mealTimestamp: Timestamp) = BolusProjections()

            override suspend fun calculateBolusParts(
                carbsGrams: Double,
                mealTimestamp: Timestamp,
                projectedBg: BgValue,
                impendingLow: ProjectedBg?,
                projectedNetIob: InsulinAmount,
                projectedCob: Double,
                futureCarbs: Double,
                deferredBolusAmount: InsulinAmount,
                rescueCarbsAmount: Double
            ): BolusParts = BolusParts.empty()

            override suspend fun distributeInsulinPlan(
                manualBolus: InsulinAmount,
                insulinType: InsulinType,
                netCorrection: InsulinAmount,
                mealType: MealType?,
                imi: Minutes
            ): List<PlannedInsulin> = emptyList()
        }
    }
}