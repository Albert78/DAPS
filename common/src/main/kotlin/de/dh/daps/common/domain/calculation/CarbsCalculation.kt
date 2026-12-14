package de.dh.daps.common.domain.calculation

import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.MealType
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.exp

/**
 * One gamma-shaped meal absorption component.
 *
 * Mathematical form:
 *
 * g(t) = t^alpha / (Gamma(alpha + 1) * beta^(alpha + 1)) * exp(-t / beta)
 *
 * where:
 *
 * - alpha controls the shape of the curve
 *   - larger alpha => later, wider, more symmetric peak
 *   - smaller alpha => earlier, sharper rise
 *
 * - beta is the time scale parameter in minutes
 *   - larger beta => slower and wider absorption
 *   - smaller beta => faster absorption
 *
 * Peak time is:
 *
 * peak = alpha * beta
 *
 * This implementation intentionally fixes alpha = 2.0 because it gives
 * physiologically plausible meal curves, keeps the API simple, and allows
 * a closed-form CDF for efficient COB calculation.
 *
 * Therefore:
 *
 * beta = peakMinutes / alpha
 */
data class CarbCurveComponent(
    val peakMinutes: Double,
    val delayMinutes: Double = 0.0,
    val decayMinutes: Double = 0.0
) {
    init {
        require(peakMinutes > 0.0) { "peakMinutes must be > 0" }
        require(delayMinutes >= 0.0) { "delayMinutes must be >= 0" }
        require(decayMinutes >= 0.0) { "decayMinutes must be >= 0" }
    }

    private val p = peakMinutes
    private val betaRise = p / 2.0
    private val betaDecay = if (decayMinutes > 0.0) decayMinutes / 2.0 else betaRise

    private val eMinus2 = exp(-2.0)
    private val areaRise = (p * p * p) * (0.25 - 1.25 * eMinus2)
    private val areaDecay = (p * p) * eMinus2 * betaDecay
    private val areaTotal = areaRise + areaDecay

    /**
     * Normalized absorption activity at [timeSinceMealMinutes].
     * Unit: 1 / minute
     * Integral over [0, inf] = 1
     */
    fun normalizedActivity(timeSinceMealMinutes: Double): Double {
        val t = timeSinceMealMinutes - delayMinutes
        if (t <= 0.0) return 0.0

        val unnormalized = if (t <= p) {
            t * t * exp(-t / betaRise)
        } else {
            (p * p) * eMinus2 * exp(-(t - p) / betaDecay)
        }

        return unnormalized / areaTotal
    }

    /**
     * Cumulative absorbed fraction in [0,1].
     * Closed form CDF (Cumulative Distribution Function).
     */
    fun absorbedFraction(timeSinceMealMinutes: Double): Double {
        val t = timeSinceMealMinutes - delayMinutes
        if (t <= 0.0) return 0.0

        val unnormalizedCdf = if (t <= p) {
            val term = t * t + 2.0 * betaRise * t + 2.0 * betaRise * betaRise
            2.0 * betaRise * betaRise * betaRise - betaRise * exp(-t / betaRise) * term
        } else {
            areaRise + (p * p) * eMinus2 * betaDecay * (1.0 - exp(-(t - p) / betaDecay))
        }

        return (unnormalizedCdf / areaTotal).coerceIn(0.0, 1.0)
    }
}

/**
 * Samples the carbs absorbed fraction functions for all discrete time intervals
 * in the carbs absorption time for different meal types and caches the calculation vectors to avoid repeating the
 * expensive calculations.
 */
class SampledCarbsCalculationCache(
    val sampleIntervalSize: Minutes
) {
    /**
     * Cached sampled cumulative absorbed fraction values at each interval start, per meal type.
     * The length of the arrays are different and depend on the declared carbs absorption time
     * for each meal type.
     */
    val absorbedFractionSamples: MutableMap<MealType, DoubleArray> = ConcurrentHashMap()

    /**
     * Samples the absorbed fraction of carbs for the given meal type to an array of activity values per interval.
     */
    private fun sampleCarbsAbsorbedFraction(mealType: MealType): DoubleArray {
        val numSamples = mealType.cat.value / sampleIntervalSize.value
        return DoubleArray(numSamples) { index ->
            val intervalStartTime = index * sampleIntervalSize.value
            var result = 0.0
            for (cccd in mealType.components) {
                val ccc = CarbCurveComponent(
                    peakMinutes = cccd.peakMinutes.value.toDouble(),
                    delayMinutes = cccd.delayMinutes.value.toDouble(),
                    decayMinutes = cccd.decayMinutes.value.toDouble()
                )
                result += ccc.absorbedFraction(intervalStartTime.toDouble()) * (cccd.weight / 100.0)
            }
            result
        }
    }

    private fun getOrCreateSampledCarbsAbsorbedFraction(mealType: MealType): DoubleArray {
        return absorbedFractionSamples.computeIfAbsent(
            mealType,
            { mealType -> sampleCarbsAbsorbedFraction(mealType) }
        )
    }

    /**
     * Clears all cached samples.
     */
    fun clearCache() {
        absorbedFractionSamples.clear()
    }

    /**
     * Removes the cached data for the given meal type.
     */
    fun dropMealType(mealType: MealType) {
        absorbedFractionSamples.remove(mealType)
    }

    /**
     * Pre-calculates and caches the absorbed fraction samples for a meal type.
     * @param forceRefresh If true, existing cached values will be removed and recalculated.
     */
    fun calculateForMealType(mealType: MealType, forceRefresh: Boolean = false) {
        if (forceRefresh) {
            dropMealType(mealType)
        }
        getOrCreateSampledCarbsAbsorbedFraction(mealType)
    }

    /**
     * Pre-calculates and caches the absorbed fraction samples for the given meal types.
     * @param forceRefresh If true, existing cached values will be removed and recalculated.
     */
    fun calculateForMealTypes(mealTypes: Set<MealType>, forceRefresh: Boolean = false) {
        for (mealType in mealTypes) {
            calculateForMealType(mealType, forceRefresh)
        }
    }

    /**
     * Current carb absorption rate for the given meal.
     * @return Carbs absorption in grams / interval for given meal.
     */
    fun carbAbsorption(
        carbGrams: Double,
        mealType: MealType,
        intervalsSinceMeal: Int
    ): Double {
        if (intervalsSinceMeal < 0) return 0.0

        val samples = getOrCreateSampledCarbsAbsorbedFraction(mealType)
        if (intervalsSinceMeal >= samples.size - 1) return 0.0
        val absorbedFractionAtIntervalStart = samples[intervalsSinceMeal]
        val absorbedFractionAtIntervalEnd = samples[intervalsSinceMeal + 1]
        return carbGrams * (absorbedFractionAtIntervalEnd - absorbedFractionAtIntervalStart)
    }

    /**
     * Currently remaining carbs on board for the given meal.
     * @return COB in grams.
     */
    fun remainingCarbs(
        carbGrams: Double,
        mealType: MealType,
        intervalsSinceMeal: Int
    ): Double {
        if (intervalsSinceMeal < 0) return 0.0

        val samples = getOrCreateSampledCarbsAbsorbedFraction(mealType)
        if (intervalsSinceMeal >= samples.size) return 0.0
        val absorbedFractionAtIntervalStart = samples[intervalsSinceMeal]
        return carbGrams * (1.0 - absorbedFractionAtIntervalStart)
    }
}