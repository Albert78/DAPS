package de.dh.daps.core.aps

import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.data.min
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.common.domain.model.therapy.PlannedInsulin
import de.dh.daps.common.domain.model.therapy.convertToCarbsFromBgDelta
import de.dh.daps.common.domain.model.therapy.convertToInsulinAmountFromBgDelta
import de.dh.daps.common.domain.model.therapy.convertToInsulinAmountFromCarbs
import de.dh.daps.core.repository.GlucoseRepository
import de.dh.daps.core.therapy.TherapyManager
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.round

data class BolusParts(
    val mealPart: InsulinAmount,
    val bgCorrectionPart: InsulinAmount,
    val iobPart: InsulinAmount,
    val cobPart: InsulinAmount,
    val futureCarbsPart: InsulinAmount,
    val deferredBolusPart: InsulinAmount,
    val totalProposed: InsulinAmount
) {
    /**
     * Net non-meal insulin adjustment (BG correction - IOB + COB + future carbs - deferred boluses).
     */
    val netCorrectionPart: InsulinAmount
        get() = bgCorrectionPart - iobPart + cobPart + futureCarbsPart - deferredBolusPart

    companion object {
        fun empty(): BolusParts = BolusParts(
            mealPart = InsulinAmount.ZERO,
            bgCorrectionPart = InsulinAmount.ZERO,
            iobPart = InsulinAmount.ZERO,
            cobPart = InsulinAmount.ZERO,
            futureCarbsPart = InsulinAmount.ZERO,
            deferredBolusPart = InsulinAmount.ZERO,
            totalProposed = InsulinAmount.ZERO
        )
    }
}

data class ProjectedBg(
    val bg: BgValue,
    val timestamp: Timestamp
)

/**
 * System projections for a reference timestamp.
 */
data class BolusProjections(
    val timestamp: Timestamp = Timestamp.now(),
    val bg: BgValue = BgValue.INVALID,
    val isProjected: Boolean = false,
    val impendingLow: ProjectedBg? = null,
    val netIob: InsulinAmount = InsulinAmount.ZERO,
    val cob: Double = 0.0,
    val futureCarbs: Double = 0.0,
    val deferredBolusAmount: InsulinAmount = InsulinAmount.ZERO
)

/**
 * Consolidated domain context containing projections, active recommendations, and calculated suggestions
 * for a meal bolus calculation.
 */
data class MealBolusContext(
    val timestamp: Timestamp = Timestamp.now(),
    val projections: BolusProjections = BolusProjections(),
    val suggestedCarbsGrams: Double = 0.0,
    val suggestedImi: Minutes? = null,
    val rescueCarbsGrams: Double = 0.0,
    val isImiSuppressedByLow: Boolean = false,
    val recommendedBolusAmount: InsulinAmount? = null
)

/**
 * Bolus calculator to support the user with carbs, IMI and bolus suggestions.
 */
interface BolusCorrectionCalculator {
    /**
     * Calculates the base data for the meal bolus screen.
     */
    suspend fun calculateBolusProjections(mealTimestamp: Timestamp = Timestamp.now()): BolusProjections

    /**
     * Calculates the consolidated meal bolus context (projections + suggestions + recommendations).
     */
    suspend fun calculateMealBolusContext(
        mealTimestamp: Timestamp = Timestamp.now(),
        rescueCarbsGrams: Double = 0.0,
        recommendedBolusAmount: InsulinAmount? = null
    ): MealBolusContext = MealBolusContext(
        timestamp = mealTimestamp,
        projections = calculateBolusProjections(mealTimestamp),
        rescueCarbsGrams = rescueCarbsGrams,
        recommendedBolusAmount = recommendedBolusAmount
    )

    /**
     * Calculates the bolus parts for a given carb intake at a specific time.
     * All projected values (BG, IOB, COB, Future Carbs, Deferred Bolus) must be valid/calculated
     * for the given meal time.
     */
    suspend fun calculateBolusParts(
        carbsGrams: Double,
        mealTimestamp: Timestamp,
        projectedBg: BgValue,
        impendingLow: ProjectedBg?,
        projectedNetIob: InsulinAmount,
        projectedCob: Double,
        futureCarbs: Double,
        deferredBolusAmount: InsulinAmount,
        rescueCarbsAmount: Double = 0.0
    ): BolusParts

    suspend fun calculateBolusParts(
        carbsGrams: Double,
        context: MealBolusContext
    ): BolusParts = calculateBolusParts(
        carbsGrams = carbsGrams,
        mealTimestamp = context.timestamp,
        projectedBg = context.projections.bg,
        impendingLow = context.projections.impendingLow,
        projectedNetIob = context.projections.netIob,
        projectedCob = context.projections.cob,
        futureCarbs = context.projections.futureCarbs,
        deferredBolusAmount = context.projections.deferredBolusAmount,
        rescueCarbsAmount = context.rescueCarbsGrams
    )

    /**
     * Distributes the insulin plan based on the manual bolus amount and other parameters.
     * The resulting [PlannedInsulin] objects have offsets relative to the meal time.
     */
    suspend fun distributeInsulinPlan(
        manualBolus: InsulinAmount,
        insulinType: InsulinType,
        netCorrection: InsulinAmount,
        mealType: MealType?,
        imi: Minutes
    ): List<PlannedInsulin>
}

/**
 * Shared calculation logic for bolus correction.
 */
object BolusCalculationMath {
    const val MIN_PLANNED_BOLUS_AMOUNT = 0.05

    fun calculateSuggestedCarbsGrams(bg: BgValue, targetBg: BgValue, isf: BgDelta, cr: Double, futureCarbs: Double): Double {
        var suggestedCarbsGrams = 0.0
        if (bg.isValid() && bg < targetBg) {
            val bgDiff = targetBg - bg
            val carbsGrams = convertToCarbsFromBgDelta(bgDiff, isf, cr)
            val remainingCarbsGrams = (carbsGrams - futureCarbs).coerceAtLeast(0.0)
            // Round up to whole 5g
            suggestedCarbsGrams = ceil(remainingCarbsGrams / 5.0) * 5.0
        }
        return suggestedCarbsGrams
    }

    fun roundTo5Minutes(minutes: Minutes): Minutes {
        val rounded = (round(minutes.value / 5.0) * 5).toInt()
        return Minutes(rounded.toShort())
    }

    fun calculateSuggestedImi(
        currentBg: BgValue,
        targetBg: BgValue,
        lowThreshold: BgValue,
        impendingLow: ProjectedBg? = null,
        rescueCarbsGrams: Double = 0.0,
        allowPast: Boolean = false
    ): Minutes? {
        if (currentBg.isInvalid() || targetBg.isInvalid() || lowThreshold.isInvalid()) return null

        if (rescueCarbsGrams > 0.0 || impendingLow != null || currentBg.mgdl <= lowThreshold.mgdl) {
            return if (allowPast) Minutes(-15) else Minutes(0)
        }

        if (currentBg.mgdl <= targetBg.mgdl + 15 && currentBg.mgdl >= targetBg.mgdl - 15) return null

        val diff = currentBg.mgdl - targetBg.mgdl
        if (diff <= 0.0) return Minutes(5) // An IMI > 0 will lead to a deferred bolus -> algorithm will postpone it, if necessary

        // Simple rule: 5 minutes per 20 mg/dL above target, max 45 min
        val rawMinutes = Minutes(((diff / 20.0) * 5.0).toInt().toShort())
        val minMinutes = if (allowPast) -15 else 0
        return roundTo5Minutes(rawMinutes).coerceIn(Minutes(minMinutes.toShort()), Minutes(45))
    }

    /**
     * Calculates the individual insulin components for a bolus proposal.
     *
     * IMPORTANT: This calculation is anchored at the time of the meal. All time-dependent therapy factors
     * (CR, ISF) and all projected values (BG, IOB, COB, Future Carbs, Deferred Bolus) must be
     * valid/calculated for this specific point in time.
     *
     * This method breaks down the total required insulin into its contributing parts:
     * - Meal: Based on current carb intake (grams).
     * - Correction: To reach the BG target from the current projected BG.
     * - IOB: Active insulin that is subtracted.
     * - COB: Remaining active carbohydrates that require insulin.
     * - Future Carbs: Pre-announced carbohydrates.
     * - Deferred Bolus: Already planned insulin amounts that should not be double-dosed.
     *
     * @param carbsGrams The amount of carbohydrates in grams.
     * @param mealTimestamp The planned time of the meal.
     * @param bg The projected blood glucose value.
     * @param cr The Carb Ratio (CR) factor.
     * @param isf The Insulin Sensitivity Factor (ISF).
     * @param targetBg The target blood glucose value.
     * @param impendingLow If available, the next projected low value.
     * @param netIob The projected active insulin on board, exclusive basal.
     * @param cob The projected active carbohydrates on board (in grams).
     * @param futureCarbs Carbohydrates pre-announced for the future.
     * @param deferredBolusAmount Insulin amount already planned for administration.
     * @return A [BolusParts] object containing all calculated components.
     */
    @Suppress("UNUSED_PARAMETER")
    fun calculateBolusParts(
        carbsGrams: Double,
        mealTimestamp: Timestamp,
        bg: BgValue,
        cr: Double,
        isf: BgDelta,
        targetBg: BgValue,
        impendingLow: ProjectedBg?,
        netIob: InsulinAmount,
        cob: Double,
        futureCarbs: Double,
        deferredBolusAmount: InsulinAmount,
        rescueCarbsAmount: Double = 0.0
    ): BolusParts {
        // Meal part for ALL entered carbs (full transparency for the user)
        val mealPart = convertToInsulinAmountFromCarbs(carbsGrams, cr)

        // Determine BG deviation from target at the time of the meal.
        // Use impending low BG if available, otherwise projected BG. Fallback to target if no valid BG is available.
        val bgMgdl = when {
            impendingLow != null && impendingLow.bg.isValid() -> impendingLow.bg.mgdl
            bg.isValid() -> bg.mgdl
            else -> targetBg.mgdl
        }
        val bgDiff = bgMgdl - targetBg.mgdl

        // Pure, unadulterated BG correction part (positive or negative)
        val bgCorrectionPart = convertToInsulinAmountFromBgDelta(BgDelta.fromMgDl(bgDiff), isf)

        val cobPart = convertToInsulinAmountFromCarbs(cob, cr)
        val futureCarbsPart = convertToInsulinAmountFromCarbs(futureCarbs, cr)

        // Special rule for rescue carbs:
        // If rescue carbs are recommended (rescueCarbsAmount > 0) AND the entered carbs are <= rescueCarbsAmount,
        // no insulin is given (totalProposed = 0.0).
        val isRescueCarbsCoveredOnly = rescueCarbsAmount > 0.0 && carbsGrams <= rescueCarbsAmount

        val total = if (isRescueCarbsCoveredOnly) {
            InsulinAmount.ZERO
        } else {
            (mealPart + bgCorrectionPart - netIob + cobPart + futureCarbsPart - deferredBolusAmount).coerceAtLeast(InsulinAmount.ZERO)
        }

        // Round to 2 decimal places for insulin pump precision
        val roundedTotal = round(total.iu * 100.0) / 100.0
        val bolusAmount = InsulinAmount(roundedTotal)

        return BolusParts(
            mealPart = mealPart,
            bgCorrectionPart = bgCorrectionPart,
            iobPart = netIob,
            cobPart = cobPart,
            futureCarbsPart = futureCarbsPart,
            deferredBolusPart = deferredBolusAmount,
            totalProposed = bolusAmount
        )
    }

    fun distributeInsulinPlan(
        manualBolus: InsulinAmount,
        insulinType: InsulinType,
        netCorrection: InsulinAmount,
        mealType: MealType?,
        imi: Minutes
    ): List<PlannedInsulin> {
        if (manualBolus <= InsulinAmount.ZERO) return emptyList()

        // IMI (Injection-Meal Interval) > 0 means wait time between bolus and meal -> Bolus before meal.
        // IMI < 0 means a negative wait time (delay) -> Bolus after meal.
        val defaultTimeFromMeal = if (imi.value >= 0) Minutes((-imi.value).toShort()) else Minutes(abs(imi.value.toInt()).toShort())

        if (mealType == null || mealType.components.isEmpty()) {
            return listOf(
                PlannedInsulin(amount = manualBolus, timeFromMeal = defaultTimeFromMeal)
            )
        }

        val firstPeakDelivery = mealType.components.first().peakMinutes - insulinType.peak

        // If there is a positive BG correction AND the primary component is delayed (peakDelivery >= 0),
        // we separate the correction into an immediate/pre-meal bolus at defaultTimeFromMeal.
        // This ensures high BG is corrected immediately, while slow meal components (e.g. nuts) remain delayed.
        val (correctionPart, mealBolusToDistribute, effectiveNetCorrection) = if (netCorrection > InsulinAmount.ZERO && firstPeakDelivery >= Minutes.ZERO) {
            val corrAmount = kotlin.math.min(netCorrection.iu, manualBolus.iu)
            val corr = InsulinAmount(round(corrAmount * 100.0) / 100.0)
            val remainingMeal = manualBolus - corr
            Triple(corr, remainingMeal, InsulinAmount.ZERO)
        } else {
            Triple(InsulinAmount.ZERO, manualBolus, netCorrection)
        }

        val resultPlan = mutableListOf<PlannedInsulin>()

        if (correctionPart > InsulinAmount.ZERO) {
            resultPlan.add(
                PlannedInsulin(
                    amount = correctionPart,
                    timeFromMeal = defaultTimeFromMeal
                )
            )
        }

        if (mealBolusToDistribute > InsulinAmount.ZERO) {
            val roundedAmounts = calculateComponentAmounts(mealBolusToDistribute.iu, effectiveNetCorrection.iu, mealType)

            val mealComponentsPlan = mealType.components.mapIndexed { index, component ->
                val amount = InsulinAmount(roundedAmounts[index])
                val peakDelivery = component.peakMinutes - insulinType.peak

                val finalDefaultTime = if (index == 0 && peakDelivery < Minutes.ZERO) {
                    if (defaultTimeFromMeal > Minutes.ZERO) {
                        defaultTimeFromMeal
                    } else {
                        min(defaultTimeFromMeal, peakDelivery)
                    }
                } else {
                    defaultTimeFromMeal + peakDelivery
                }

                PlannedInsulin(
                    amount = amount,
                    timeFromMeal = finalDefaultTime,
                    partWeight = if (mealType.components.size > 1) component.weight else null
                )
            }.filter { it.amount > InsulinAmount.ZERO }

            resultPlan.addAll(mealComponentsPlan)
        }

        return resultPlan
    }

    private fun calculateComponentAmounts(totalAmount: Double, correction: Double, mealType: MealType): DoubleArray {
        val restToDistribute = totalAmount - correction
        val rawAmounts = DoubleArray(mealType.components.size) { i ->
            val weight = mealType.components[i].weight / 100.0
            val part = restToDistribute * weight
            if (i == 0) part + correction else part
        }

        // Balance negative amounts across components (e.g. if a negative correction
        // outweighs a meal part). Shifting the "debt" ensures the total sum is preserved.
        for (i in 0 until rawAmounts.size - 1) {
            if (rawAmounts[i] < 0) {
                rawAmounts[i + 1] += rawAmounts[i] // Carry the negative amount to the next part
                rawAmounts[i] = 0.0
            }
        }

        // Secondary pass from back to front to clean up any remaining negative values.
        // This should never if meal types are configured correctly.
        for (i in rawAmounts.size - 1 downTo 1) {
            if (rawAmounts[i] < 0) {
                rawAmounts[i - 1] += rawAmounts[i] // Carry the negative amount to the previous part
                rawAmounts[i] = 0.0
            }
        }
        val roundedAmounts = rawAmounts.map { round(max(0.0, it) * 100.0) / 100.0 }.toDoubleArray()

        // Consolidate deferred components that are smaller than MIN_PLANNED_BOLUS_AMOUNT
        // into the primary (immediate) component (index 0) so no tiny or 0-amount deferred boli are created.
        for (i in 1 until roundedAmounts.size) {
            if (roundedAmounts[i] > 0.0 && roundedAmounts[i] < MIN_PLANNED_BOLUS_AMOUNT) {
                roundedAmounts[0] += roundedAmounts[i]
                roundedAmounts[i] = 0.0
            }
        }
        roundedAmounts[0] = round(roundedAmounts[0] * 100.0) / 100.0

        // Adjust sum to match totalAmount due to rounding
        val targetSum = round(totalAmount * 100.0) / 100.0
        val diff = round((targetSum - roundedAmounts.sum()) * 100.0) / 100.0
        if (abs(diff) >= 0.01) {
            val idx = roundedAmounts.indices.maxByOrNull { roundedAmounts[it] } ?: 0
            roundedAmounts[idx] = round((roundedAmounts[idx] + diff) * 100.0) / 100.0
        }
        return roundedAmounts
    }
}

/**
 * A simple bolus correction calculator that does not rely on APS predictions.
 */
class SimpleBolusCorrectionCalculator(
    private val therapyManager: TherapyManager,
    private val glucoseRepository: GlucoseRepository
) : BolusCorrectionCalculator {

    private fun getCurrentBg() = glucoseRepository.currentBg.value?.value ?: BgValue.INVALID

    override suspend fun calculateBolusProjections(mealTimestamp: Timestamp) = BolusProjections(
        timestamp = Timestamp.now(),
        bg = getCurrentBg()
    )

    override suspend fun calculateMealBolusContext(
        mealTimestamp: Timestamp,
        rescueCarbsGrams: Double,
        recommendedBolusAmount: InsulinAmount?
    ): MealBolusContext {
        val projections = calculateBolusProjections(mealTimestamp)
        val (targetBg, lowThreshold) = therapyManager.getBgSettings(mealTimestamp)
        val isf = therapyManager.getIsfFactor(mealTimestamp)
        val cr = therapyManager.getCrFactor(mealTimestamp)

        val isRescueCarbs = rescueCarbsGrams > 0.0
        val suggestedCarbsGrams = if (isRescueCarbs) rescueCarbsGrams else {
            BolusCalculationMath.calculateSuggestedCarbsGrams(projections.bg, targetBg, isf, cr, projections.futureCarbs)
        }

        val suggestedImi = BolusCalculationMath.calculateSuggestedImi(
            currentBg = projections.bg,
            targetBg = targetBg,
            lowThreshold = lowThreshold,
            impendingLow = projections.impendingLow,
            rescueCarbsGrams = rescueCarbsGrams
        )

        val isImiSuppressedByLow = isRescueCarbs || projections.impendingLow != null || (projections.bg.isValid() && projections.bg.mgdl <= lowThreshold.mgdl)

        return MealBolusContext(
            timestamp = mealTimestamp,
            projections = projections,
            suggestedCarbsGrams = suggestedCarbsGrams,
            suggestedImi = suggestedImi,
            rescueCarbsGrams = rescueCarbsGrams,
            isImiSuppressedByLow = isImiSuppressedByLow,
            recommendedBolusAmount = recommendedBolusAmount
        )
    }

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
    ) = BolusCalculationMath.calculateBolusParts(
        carbsGrams = carbsGrams,
        mealTimestamp = mealTimestamp,
        bg = projectedBg,
        cr = therapyManager.getCrFactor(mealTimestamp),
        isf = therapyManager.getIsfFactor(mealTimestamp),
        targetBg = therapyManager.getBgSettings(mealTimestamp).first,
        impendingLow = impendingLow,
        netIob = projectedNetIob,
        cob = projectedCob,
        futureCarbs = futureCarbs,
        deferredBolusAmount = deferredBolusAmount,
        rescueCarbsAmount = rescueCarbsAmount
    )

    override suspend fun calculateBolusParts(
        carbsGrams: Double,
        context: MealBolusContext
    ): BolusParts = calculateBolusParts(
        carbsGrams = carbsGrams,
        mealTimestamp = context.timestamp,
        projectedBg = context.projections.bg,
        impendingLow = context.projections.impendingLow,
        projectedNetIob = context.projections.netIob,
        projectedCob = context.projections.cob,
        futureCarbs = context.projections.futureCarbs,
        deferredBolusAmount = context.projections.deferredBolusAmount,
        rescueCarbsAmount = context.rescueCarbsGrams
    )

    override suspend fun distributeInsulinPlan(
        manualBolus: InsulinAmount,
        insulinType: InsulinType,
        netCorrection: InsulinAmount,
        mealType: MealType?,
        imi: Minutes
    ) = BolusCalculationMath.distributeInsulinPlan(
        manualBolus = manualBolus,
        insulinType = insulinType,
        netCorrection = netCorrection,
        mealType = mealType,
        imi = imi
    )
}