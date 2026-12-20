package de.dh.daps.ui.controls.historychart

import de.dh.daps.common.DEFAULT_DIA_MINUTES
import de.dh.daps.common.DEFAULT_PEAK_MINUTES
import de.dh.daps.common.MS_PER_HOUR
import de.dh.daps.common.MS_PER_MINUTE
import de.dh.daps.common.domain.calculation.CarbCurveComponent
import de.dh.daps.common.domain.calculation.InsulinCurve
import de.dh.daps.common.domain.model.data.BgReading
import de.dh.daps.common.domain.model.data.BgSampleKind
import de.dh.daps.common.domain.model.data.CarbsUnit
import de.dh.daps.common.domain.model.data.GlucoseUnit
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.engine.Timeline
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.InsulinProfile
import de.dh.daps.common.domain.model.therapy.InsulinStatus
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry
import kotlin.math.round

/**
 * Encapsulates pre-calculated diagram data for [HistoryChart].
 */
data class HistoryChartData(
    val readings: List<BgReading>,
    val insulinApplications: List<InsulinApplication> = emptyList(),
    val meals: List<MealEntry> = emptyList(),
    val baseTimestamp: Long,
    val minX: Double,
    val maxX: Double,
    val bgChunks: List<List<Pair<Double, Double>>>,
    val glucoseUnit: GlucoseUnit,
    val carbsUnit: CarbsUnit = CarbsUnit.GRAMS,
    val insulinXValues: List<Double> = emptyList(),
    val insulinYValues: List<Double> = emptyList(),
    val carbXValues: List<Double> = emptyList(),
    val carbYValues: List<Double> = emptyList(),
    val dataSignature: Any
) {
    companion object {
        const val INITIAL_SHOW_HOURS = 4.0
        const val MIN_SHOW_HOURS = 1.0
        const val MAX_SHOW_HOURS = 26.0

        fun create(
            readings: List<BgReading>,
            glucoseUnit: GlucoseUnit,
            carbsUnit: CarbsUnit = CarbsUnit.GRAMS,
            insulinApplications: List<InsulinApplication> = emptyList(),
            meals: List<MealEntry> = emptyList(),
            profile: InsulinProfile? = null,
            dia: Minutes = Minutes(DEFAULT_DIA_MINUTES.toShort()),
            peak: Minutes = Minutes(DEFAULT_PEAK_MINUTES.toShort()),
            isLatestDay: Boolean = true,
            endTimestampMs: Long? = null,
            breakLineGapMinutes: Double = 10.0
        ): HistoryChartData? {
            val validReadings = readings
                .filter { it.sampleKind == BgSampleKind.Value && it.value.isValid() }
                .sortedBy { it.timestamp.ms }

            if (validReadings.isEmpty()) return null

            val firstTs = validReadings.first().timestamp.ms
            val baseTimestamp = firstTs
            val lastReadingTs = validReadings.last().timestamp.ms
            val minX = 0.0

            val now = System.currentTimeMillis()
            val lastFutureEntryTs = (insulinApplications.map { it.timestamp.ms + 4 * MS_PER_HOUR } +
                    meals.map { it.timestamp.ms + 4 * MS_PER_HOUR })
                .filter { it > now }
                .maxOrNull()

            val baseEndTs = (((lastReadingTs + MS_PER_HOUR / 2) / MS_PER_HOUR) + 1) * MS_PER_HOUR
            val rawEndTs = if (isLatestDay) {
                if (lastFutureEntryTs != null) {
                    maxOf(baseEndTs, minOf(now + 3 * MS_PER_HOUR, lastFutureEntryTs))
                } else {
                    baseEndTs
                }
            } else {
                endTimestampMs ?: lastReadingTs
            }
            val endTs = ((rawEndTs + MS_PER_HOUR - 1) / MS_PER_HOUR) * MS_PER_HOUR
            val rawMaxX = ((endTs - baseTimestamp).toDouble() / MS_PER_MINUTE)
                .coerceAtLeast(INITIAL_SHOW_HOURS * 60.0)
            val maxX = (round(rawMaxX * 1000.0)) / 1000.0

            val defaultInsulinCurve = InsulinCurve(dia.value.toDouble(), peak.value.toDouble())
            val insulinCurves = mutableMapOf<String, InsulinCurve>()
            fun getInsulinCurve(type: InsulinType): InsulinCurve {
                return insulinCurves.getOrPut(type.id) {
                    if (profile != null) {
                        val setting = profile.getSettingFor(type)
                        InsulinCurve(setting.dia.value.toDouble(), setting.peak.value.toDouble())
                    } else {
                        defaultInsulinCurve
                    }
                }
            }

            val mealCurves = meals.map { it.mealType }.distinct().associateWith { mealType ->
                mealType.components.map { comp ->
                    CarbCurveComponent.create(
                        peakMinutes = comp.peakMinutes.value.toDouble(),
                        riseTau = comp.riseTau.value.toDouble(),
                        decayTau = comp.decayTau.value.toDouble()
                    ) to comp.weight.toDouble() / 100.0
                }
            }

            val insulinX = mutableListOf<Double>()
            val insulinY = mutableListOf<Double>()
            val carbX = mutableListOf<Double>()
            val carbY = mutableListOf<Double>()

            for (i in 0..maxX.toInt() step Timeline.DEFAULT_TICK_INTERVAL.value.toInt()) {
                val x = i.toDouble()
                insulinX.add(x)
                carbX.add(x)

                var totalInsulinActivity = 0.0
                for (app in insulinApplications) {
                    if (app.status == InsulinStatus.Cancelled || app.status == InsulinStatus.Invalidated) continue
                    val xStart = (app.timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE
                    val timeSinceApp = x - xStart
                    val insulinCurve = getInsulinCurve(app.insulinType)
                    totalInsulinActivity += app.amount.iu * insulinCurve.normalizedActivity(timeSinceApp) * 60.0
                }
                insulinY.add(totalInsulinActivity)

                var totalCarbAbsorption = 0.0
                for (meal in meals) {
                    val xStart = (meal.timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE
                    val timeSinceMeal = x - xStart
                    if (timeSinceMeal >= 0) {
                        val components = mealCurves[meal.mealType] ?: emptyList()
                        var mealAbsorptionRate = 0.0
                        for ((curve, weight) in components) {
                            mealAbsorptionRate += curve.normalizedActivity(timeSinceMeal) * weight
                        }
                        totalCarbAbsorption += (meal.carbGrams * mealAbsorptionRate * 60.0) / 10.0
                    }
                }
                carbY.add(totalCarbAbsorption)
            }

            // Split BG readings into continuous chunks (gap breaking when gap > breakLineGapMinutes)
            val bgChunks = mutableListOf<MutableList<Pair<Double, Double>>>()
            var currentChunk = mutableListOf<Pair<Double, Double>>()

            for (r in validReadings) {
                val rawX = (r.timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE
                val x = (round(rawX * 1000.0)) / 1000.0
                val y = if (glucoseUnit == GlucoseUnit.MG_DL) r.value.mgdl else r.value.mmol
                if (currentChunk.isNotEmpty()) {
                    val prevX = currentChunk.last().first
                    if (breakLineGapMinutes > 0 && (x - prevX) > breakLineGapMinutes) {
                        bgChunks.add(currentChunk)
                        currentChunk = mutableListOf()
                    }
                }
                currentChunk.add(x to y)
            }
            if (currentChunk.isNotEmpty()) {
                bgChunks.add(currentChunk)
            }

            return HistoryChartData(
                readings = validReadings,
                insulinApplications = insulinApplications,
                meals = meals,
                baseTimestamp = baseTimestamp,
                minX = minX,
                maxX = maxX,
                bgChunks = bgChunks,
                glucoseUnit = glucoseUnit,
                carbsUnit = carbsUnit,
                insulinXValues = insulinX,
                insulinYValues = insulinY,
                carbXValues = carbX,
                carbYValues = carbY,
                dataSignature = "${validReadings.size}_${validReadings.first().timestamp.ms}_${validReadings.last().timestamp.ms}_${insulinApplications.size}_${meals.size}_${glucoseUnit}_$carbsUnit"
            )
        }

        fun empty(
            glucoseUnit: GlucoseUnit = GlucoseUnit.MG_DL,
            carbsUnit: CarbsUnit = CarbsUnit.GRAMS
        ): HistoryChartData {
            val now = System.currentTimeMillis()
            val baseTimestamp = (now / MS_PER_HOUR) * MS_PER_HOUR
            val maxX = INITIAL_SHOW_HOURS * 60.0
            return HistoryChartData(
                readings = emptyList(),
                baseTimestamp = baseTimestamp,
                minX = 0.0,
                maxX = maxX,
                bgChunks = emptyList(),
                glucoseUnit = glucoseUnit,
                carbsUnit = carbsUnit,
                dataSignature = "empty_${baseTimestamp}_${glucoseUnit}_$carbsUnit"
            )
        }
    }
}