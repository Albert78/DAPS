package de.dh.daps.ui.controls.history

import android.content.res.Configuration
import android.graphics.DashPathEffect
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.withSave
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.Scroll
import com.patrykandpatrick.vico.compose.cartesian.VicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.VicoZoomState
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.BaseAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalBox
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Position
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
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
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.engine.Timeline
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.InsulinOrigin
import de.dh.daps.common.domain.model.therapy.InsulinProfile
import de.dh.daps.common.domain.model.therapy.InsulinStatus
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.BlueA200
import de.dh.daps.ui.common.composables.DeepOrangeA700
import de.dh.daps.ui.common.composables.RedA700
import de.dh.daps.ui.common.formatters.glucoseUnitLabel
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.theme.ColorCarbs
import de.dh.daps.ui.common.theme.ColorInsulin
import de.dh.daps.ui.common.theme.ExtendedTheme
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

data class HistoryDiagramData(
    val readings: List<BgReading>,
    val baseTimestamp: Long,
    val minX: Double,
    val maxX: Double,
    // Pre-calculated for performance
    val xValues: List<Double>,
    val yValues: List<Double>,
    val glucoseUnit: GlucoseUnit,
    val carbsUnit: CarbsUnit = CarbsUnit.GRAMS,
    val insulinXValues: List<Double> = emptyList(),
    val insulinYValues: List<Double> = emptyList(),
    val carbXValues: List<Double> = emptyList(),
    val carbYValues: List<Double> = emptyList(),
    val dataSignature: Any
) {
    companion object {
        const val INITIAL_SHOW_HOURS_PORTRAIT = 4.0
        const val INITIAL_SHOW_HOURS_LANDSCAPE = 26.0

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
            endTimestampMs: Long? = null
        ): HistoryDiagramData? {
            val validReadings = readings.filter { it.sampleKind == BgSampleKind.Value && it.value.isValid() }
            if (validReadings.isEmpty()) return null

            val firstTs = validReadings.first().timestamp.ms
            val baseTimestamp = firstTs

            val lastReadingTs = validReadings.last().timestamp.ms
            val minX = 0.0

            val now = System.currentTimeMillis()
            val endTs = if (isLatestDay) {
                val lastFutureEntryTs = (insulinApplications.map { it.timestamp.ms + 4 * MS_PER_HOUR } + meals.map { it.timestamp.ms + 4 * MS_PER_HOUR })
                    .filter { it > now }
                    .maxOrNull()
                val baseEndTs = (((lastReadingTs + MS_PER_HOUR / 2) / MS_PER_HOUR) + 1) * MS_PER_HOUR
                if (lastFutureEntryTs != null) {
                    maxOf(baseEndTs, minOf(now + 3 * MS_PER_HOUR, lastFutureEntryTs))
                } else {
                    baseEndTs
                }
            } else {
                endTimestampMs ?: lastReadingTs
            }
            val maxX = ((endTs - baseTimestamp).toDouble() / MS_PER_MINUTE)
                .coerceAtLeast(if (isLatestDay) INITIAL_SHOW_HOURS_PORTRAIT * 60.0 else 0.0)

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
                    CarbCurveComponent(
                        peakMinutes = comp.peakMinutes.value.toDouble(),
                        delayMinutes = comp.delayMinutes.value.toDouble(),
                        decayMinutes = comp.decayMinutes.value.toDouble()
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

            val bgXValues = validReadings.map { ((it.timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE * 10000).toLong() / 10000.0 }
            val bgYValues = validReadings.map {
                if (glucoseUnit == GlucoseUnit.MG_DL) it.value.mgdl
                else it.value.mmol
            }

            return HistoryDiagramData(
                readings = validReadings,
                baseTimestamp = baseTimestamp,
                minX = minX,
                maxX = maxX,
                xValues = bgXValues,
                yValues = bgYValues,
                glucoseUnit = glucoseUnit,
                carbsUnit = carbsUnit,
                insulinXValues = insulinX,
                insulinYValues = insulinY,
                carbXValues = carbX,
                carbYValues = carbY,
                dataSignature = "${validReadings.size}_${validReadings.first().timestamp.ms}_${validReadings.last().timestamp.ms}_${insulinApplications.size}_${meals.size}_${glucoseUnit}_$carbsUnit"
            )
        }

        fun empty(glucoseUnit: GlucoseUnit = GlucoseUnit.MG_DL, carbsUnit: CarbsUnit = CarbsUnit.GRAMS): HistoryDiagramData {
            val now = Timestamp.now().ms
            val baseTimestamp = (now / MS_PER_HOUR) * MS_PER_HOUR
            val maxX = INITIAL_SHOW_HOURS_PORTRAIT * 60.0
            return HistoryDiagramData(
                readings = emptyList(),
                baseTimestamp = baseTimestamp,
                minX = 0.0,
                maxX = maxX,
                xValues = listOf(0.0, maxX),
                yValues = listOf(0.0, 0.0),
                glucoseUnit = glucoseUnit,
                carbsUnit = carbsUnit,
                insulinXValues = emptyList(),
                insulinYValues = emptyList(),
                carbXValues = emptyList(),
                carbYValues = emptyList(),
                dataSignature = "empty_${baseTimestamp}_${glucoseUnit}_$carbsUnit"
            )
        }
    }
}

/**
 * State of the History-Chart to observe and control the visible range.
 */
@Stable
class BgHistoryChartState(
    val scrollState: VicoScrollState,
    val zoomState: VicoZoomState
) {
    internal var minX by mutableDoubleStateOf(0.0)
    internal var maxX by mutableDoubleStateOf(0.0)
    internal var layerWidth by mutableFloatStateOf(0f)

    /**
     * The currently visible X-range in the chart (minutes offset from baseTimestamp).
     * Uses derivedStateOf to avoid state-write loops and unnecessary recompositions.
     */
    val visibleRange by derivedStateOf {
        val totalXRange = maxX - minX
        if (layerWidth <= 0 || totalXRange <= 0.0 || scrollState.maxValue < 0f) {
            null
        } else {
            // totalWidthPx is the virtual width of the entire chart
            val totalWidthPx = scrollState.maxValue + layerWidth
            // scrollState.value is the current horizontal scroll offset
            val startX = minX + (scrollState.value / totalWidthPx) * totalXRange
            val endX = startX + (layerWidth / totalWidthPx) * totalXRange
            startX..endX
        }
    }

    /**
     * Programmatically sets the visible range of the chart.
     */
    suspend fun setVisibleRange(start: Double, end: Double) {
        val totalXRange = maxX - minX
        val desiredWidth = end - start
        if (desiredWidth <= 0 || layerWidth <= 0 || totalXRange <= 0.0) return

        zoomState.zoom(Zoom.x(desiredWidth))
        scrollState.scroll(Scroll.Absolute.x(x = start))
    }

    /**
     * Scrolls the chart to a specific time offset without changing the zoom level.
     */
    suspend fun scrollTo(start: Double) {
        scrollState.scroll(Scroll.Absolute.x(x = start))
    }

    /**
     * Scrolls the chart so that the given timestamp is centered in the visible range.
     */
    suspend fun scrollToCenter(timestamp: Timestamp, baseTimestamp: Long) {
        val selectedX = (timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE
        scrollToCenter(selectedX)
    }

    /**
     * Scrolls the chart so that the given X value (in minutes) is centered in the visible range.
     */
    suspend fun scrollToCenter(x: Double) {
        if (layerWidth <= 0f || scrollState.maxValue < 0f) {
            snapshotFlow { layerWidth > 0f && scrollState.maxValue >= 0f }.first { it }
        }
        val totalXRange = maxX - minX
        if (totalXRange <= 0.0) return
        val totalWidthPx = scrollState.maxValue + layerWidth
        if (totalWidthPx <= 0f) return
        val visibleSpan = (layerWidth / totalWidthPx) * totalXRange
        val targetStart = x - (visibleSpan / 2.0)
        scrollState.scroll(Scroll.Absolute.x(x = targetStart))
    }
}

@Composable
fun rememberBgHistoryChartState(
    initialShowHours: Double
): BgHistoryChartState {
    val scrollState = rememberVicoScrollState(initialScroll = Scroll.Absolute.End)

    val initialZoom = remember(initialShowHours) { Zoom.x(initialShowHours * 60.0) }
    val minZoom = remember { Zoom.x(HistoryDiagramData.MAX_SHOW_HOURS * 60.0) }
    val maxZoom = remember { Zoom.x(HistoryDiagramData.MIN_SHOW_HOURS * 60.0) }

    val zoomState = rememberVicoZoomState(
        initialZoom = initialZoom,
        minZoom = minZoom,
        maxZoom = maxZoom
    )
    return remember(scrollState, zoomState) {
        BgHistoryChartState(scrollState, zoomState)
    }
}

@Composable
fun BgHistoryChart(
    diagramData: HistoryDiagramData,
    controlledState: BgHistoryChartState,
    modifier: Modifier = Modifier,
    lowBgThreshold: Double = 70.0,
    highBgThreshold: Double = 170.0,
    lowBgColor: Color = RedA700.copy(alpha = 0.2f),
    highBgColor: Color = DeepOrangeA700.copy(alpha = 0.3f),
    showInsulin: Boolean = true,
    showCarbs: Boolean = true,
    selectedTimestamp: Timestamp? = null,
    onTimestampSelected: ((Timestamp) -> Unit)? = null,
    onChartClick: (() -> Unit)? = null,
) {
    val modelProducer = remember { CartesianChartModelProducer() }

    // Update state bounds immediately to avoid "one frame late" issues in derived states
    controlledState.minX = diagramData.minX
    controlledState.maxX = diagramData.maxX

    val layerBoundsRef = remember { object { var bounds: Rect = Rect.Zero } }
    var initialScrollToEndDone by remember { mutableStateOf(false) }

    LaunchedEffect(diagramData.dataSignature, showInsulin, showCarbs) {
        modelProducer.runTransaction {
            // Layer 0 Model: BG
            lineModel {
                series(x = diagramData.xValues, y = diagramData.yValues)
            }

            // Layer 1 Model: Impact (Insulin & Carbs)
            lineModel {
                // Series 0: Insulin
                val insX = diagramData.insulinXValues.ifEmpty { listOf(0.0) }
                series(
                    x = insX,
                    y = if (showInsulin && diagramData.insulinXValues.isNotEmpty()) {
                        diagramData.insulinYValues
                    } else {
                        insX.map { 0.0 }
                    }
                )

                // Series 1: Carbs
                val carbX = diagramData.carbXValues.ifEmpty { listOf(0.0) }
                series(
                    x = carbX,
                    y = if (showCarbs && diagramData.carbXValues.isNotEmpty()) {
                        diagramData.carbYValues
                    } else {
                        carbX.map { 0.0 }
                    }
                )
            }
        }

        if (!initialScrollToEndDone && diagramData.readings.isNotEmpty()) {
            controlledState.scrollState.scroll(Scroll.Absolute.End)
            initialScrollToEndDone = true
        }
    }

    val rangeProvider = remember(diagramData.minX, diagramData.maxX, diagramData.glucoseUnit) {
        object : CartesianLayerRangeProvider {
            override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                if (diagramData.glucoseUnit == GlucoseUnit.MG_DL) 40.0 else 2.2
            override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                if (diagramData.glucoseUnit == GlucoseUnit.MG_DL) {
                    (maxY.coerceAtLeast(200.0) + 10.0).coerceAtMost(410.0)
                } else {
                    (maxY.coerceAtLeast(11.1) + 0.5).coerceAtMost(22.7)
                }
            override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore) = diagramData.minX
            override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore) = diagramData.maxX
        }
    }

    val impactRangeProvider = remember(diagramData.minX, diagramData.maxX) {
        object : CartesianLayerRangeProvider {
            override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) = 0.0
            override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                maxY.coerceAtLeast(2.0) * 1.1
            override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore) = diagramData.minX
            override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore) = diagramData.maxX
        }
    }

    // Reuse a single Calendar instance for all formatter and placer calls
    val sharedCalendar = remember { Calendar.getInstance() }

    val xAxisValueFormatter = remember(diagramData.baseTimestamp) {
        CartesianValueFormatter { _, x, _ ->
            synchronized(sharedCalendar) {
                sharedCalendar.timeInMillis = diagramData.baseTimestamp + x.toLong() * MS_PER_MINUTE
                String.format(Locale.getDefault(), "%02d", sharedCalendar.get(Calendar.HOUR_OF_DAY))
            }
        }
    }

    val xItemPlacer = remember(diagramData.baseTimestamp) {
        object : HorizontalAxis.ItemPlacer {
            override fun getLabelValues(
                context: CartesianDrawingContext,
                visibleXRange: ClosedFloatingPointRange<Double>,
                fullXRange: ClosedFloatingPointRange<Double>,
                maxLabelWidth: Float
            ): List<Double> {
                val visibleSpan = visibleXRange.endInclusive - visibleXRange.start
                val visibleHours = if (visibleSpan > 0.0) visibleSpan / 60.0 else 26.0
                val spacing = when {
                    visibleHours <= 5.0 -> 60.0
                    visibleHours <= 10.0 -> 120.0
                    visibleHours <= 16.0 -> 180.0
                    visibleHours <= 22.0 -> 240.0
                    else -> 360.0
                }
                val startOffset = synchronized(sharedCalendar) {
                    sharedCalendar.timeInMillis = diagramData.baseTimestamp
                    val hour = sharedCalendar.get(Calendar.HOUR_OF_DAY)
                    val minute = sharedCalendar.get(Calendar.MINUTE)
                    val minuteOfDay = hour * 60 + minute
                    val spacingInt = spacing.toInt()
                    val rem = minuteOfDay % spacingInt
                    if (rem == 0) 0.0 else (spacingInt - rem).toDouble()
                }
                val values = mutableListOf<Double>()
                var curr = startOffset
                while (curr <= fullXRange.endInclusive) {
                    if (curr >= fullXRange.start) values.add(curr)
                    curr += spacing
                }
                return values
            }

            override fun getWidthMeasurementLabelValues(
                context: CartesianMeasuringContext,
                layerDimensions: CartesianLayerDimensions,
                fullXRange: ClosedFloatingPointRange<Double>
            ) = listOf(fullXRange.start, fullXRange.endInclusive)

            override fun getHeightMeasurementLabelValues(
                context: CartesianMeasuringContext,
                layerDimensions: CartesianLayerDimensions,
                fullXRange: ClosedFloatingPointRange<Double>,
                maxLabelWidth: Float
            ) = listOf(fullXRange.start, fullXRange.endInclusive)

            override fun getStartLayerMargin(
                context: CartesianMeasuringContext,
                layerDimensions: CartesianLayerDimensions,
                tickThickness: Float,
                maxLabelWidth: Float
            ) = 0f

            override fun getEndLayerMargin(
                context: CartesianMeasuringContext,
                layerDimensions: CartesianLayerDimensions,
                tickThickness: Float,
                maxLabelWidth: Float
            ) = 0f
        }
    }

    val yItemPlacer = remember(diagramData.glucoseUnit) {
        object : VerticalAxis.ItemPlacer {
            override fun getLabelValues(
                context: CartesianDrawingContext,
                axisHeight: Float,
                maxLabelHeight: Float,
                position: Axis.Position.Vertical
            ) = getValues(context.ranges.getYRange(position).maxY)

            override fun getWidthMeasurementLabelValues(
                context: CartesianMeasuringContext,
                axisHeight: Float,
                maxLabelHeight: Float,
                position: Axis.Position.Vertical
            ) = getValues(context.ranges.getYRange(position).maxY)

            override fun getHeightMeasurementLabelValues(
                context: CartesianMeasuringContext,
                position: Axis.Position.Vertical
            ) = getValues(context.ranges.getYRange(position).maxY)

            private fun getValues(maxY: Double): List<Double> {
                val v = mutableListOf<Double>()
                if (diagramData.glucoseUnit == GlucoseUnit.MG_DL) {
                    var c = 50.0
                    while (c <= maxY) { v.add(c); c += 50.0 }
                } else {
                    var c = 3.0
                    while (c <= maxY) { v.add(c); c += 3.0 }
                }
                return v
            }

            override fun getTopLayerMargin(
                context: CartesianMeasuringContext,
                verticalLabelPosition: Position.Vertical,
                maxLabelHeight: Float,
                maxLineThickness: Float
            ) = 0f

            override fun getBottomLayerMargin(
                context: CartesianMeasuringContext,
                verticalLabelPosition: Position.Vertical,
                maxLabelHeight: Float,
                maxLineThickness: Float
            ) = 0f
        }
    }

    val impactAxisItemPlacer = remember {
        object : VerticalAxis.ItemPlacer {
            override fun getLabelValues(
                context: CartesianDrawingContext,
                axisHeight: Float,
                maxLabelHeight: Float,
                position: Axis.Position.Vertical
            ) = getValues(context.ranges.getYRange(position).maxY)

            override fun getWidthMeasurementLabelValues(
                context: CartesianMeasuringContext,
                axisHeight: Float,
                maxLabelHeight: Float,
                position: Axis.Position.Vertical
            ) = getValues(context.ranges.getYRange(position).maxY)

            override fun getHeightMeasurementLabelValues(
                context: CartesianMeasuringContext,
                position: Axis.Position.Vertical
            ) = getValues(context.ranges.getYRange(position).maxY)

            private fun getValues(maxY: Double): List<Double> {
                val v = mutableListOf<Double>()
                val step = when {
                    maxY <= 1.0 -> 0.2
                    maxY <= 2.0 -> 0.5
                    maxY <= 5.0 -> 1.0
                    maxY <= 10.0 -> 2.0
                    else -> 5.0
                }
                var c = 0.0
                while (c <= maxY + 0.0001) {
                    v.add(c)
                    c += step
                }
                return v
            }

            override fun getTopLayerMargin(
                context: CartesianMeasuringContext,
                verticalLabelPosition: Position.Vertical,
                maxLabelHeight: Float,
                maxLineThickness: Float
            ) = 0f

            override fun getBottomLayerMargin(
                context: CartesianMeasuringContext,
                verticalLabelPosition: Position.Vertical,
                maxLabelHeight: Float,
                maxLineThickness: Float
            ) = 0f
        }
    }

    val impactAxisValueFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            String.format(Locale.getDefault(), "%.2f", value)
        }
    }

    val bgLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(Color.Transparent)),
        pointProvider = LineCartesianLayer.PointProvider.single(
            LineCartesianLayer.Point(
                rememberShapeComponent(shape = CircleShape, fill = Fill(BlueA200)),
                size = 6.dp
            )
        )
    )
    val insulinLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(if (showInsulin) ColorInsulin else Color.Transparent)),
        areaFill = LineCartesianLayer.AreaFill.single(Fill(if (showInsulin) ColorInsulin.copy(alpha = 0.2f) else Color.Transparent)),
        pointProvider = null
    )
    val carbLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(if (showCarbs) ColorCarbs else Color.Transparent)),
        areaFill = LineCartesianLayer.AreaFill.single(Fill(if (showCarbs) ColorCarbs.copy(alpha = 0.2f) else Color.Transparent)),
        pointProvider = null
    )

    val lowBgBox = rememberShapeComponent(fill = Fill(lowBgColor))
    val highBgBox = rememberShapeComponent(fill = Fill(highBgColor))

    val primaryColor = MaterialTheme.colorScheme.primary

    val selectionDecoration = remember(
        selectedTimestamp,
        diagramData.baseTimestamp,
        controlledState,
        primaryColor
    ) {
        val primaryArgb = primaryColor.toArgb()
        val linePaint = Paint().apply {
            color = primaryArgb
            strokeWidth = 3f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
            isAntiAlias = true
        }
        val trianglePaint = Paint().apply {
            color = primaryArgb
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val trianglePath = android.graphics.Path()

        object : Decoration {
            override fun drawOverLayers(context: CartesianDrawingContext) {
                if (selectedTimestamp == null) return
                val bounds = context.layerBounds
                val width = bounds.width
                if (width <= 0f) return

                val totalXRange = controlledState.maxX - controlledState.minX
                if (totalXRange <= 0.0) return

                val selectedX = (selectedTimestamp.ms - diagramData.baseTimestamp).toDouble() / MS_PER_MINUTE
                val scrollValue = controlledState.scrollState.value
                val totalWidthPx = controlledState.scrollState.maxValue + width
                if (totalWidthPx <= 0f) return

                val pixelX = bounds.left + ((selectedX - controlledState.minX) / totalXRange * totalWidthPx).toFloat() - scrollValue

                if (pixelX >= bounds.left && pixelX <= bounds.right) {
                    val nativeCanvas = context.canvas.nativeCanvas

                    context.canvas.withSave {
                        context.canvas.clipRect(bounds)

                        nativeCanvas.drawLine(pixelX, bounds.top, pixelX, bounds.bottom, linePaint)

                        val triangleHeight = 24f
                        val triangleHalfWidth = 14f
                        trianglePath.reset()
                        trianglePath.moveTo(pixelX - triangleHalfWidth, bounds.top)
                        trianglePath.lineTo(pixelX + triangleHalfWidth, bounds.top)
                        trianglePath.lineTo(pixelX, bounds.top + triangleHeight)
                        trianglePath.close()

                        nativeCanvas.drawPath(trianglePath, trianglePaint)
                    }
                }
            }
        }
    }

    val decorations = remember(lowBgThreshold, highBgThreshold, lowBgBox, highBgBox, controlledState, selectionDecoration) {
        listOf(
            // Low BG range
            HorizontalBox(y = { 0.0..lowBgThreshold }, box = lowBgBox),
            // High BG range
            HorizontalBox(y = { highBgThreshold..500.0 }, box = highBgBox)
        ).map { decoration ->
            object : Decoration {
                override fun drawUnderLayers(context: CartesianDrawingContext) {
                    // Side effect: Report drawing width to the state
                    if (controlledState.layerWidth != context.layerBounds.width) {
                        controlledState.layerWidth = context.layerBounds.width
                    }
                    layerBoundsRef.bounds = context.layerBounds

                    context.canvas.withSave {
                        context.canvas.clipRect(context.layerBounds)
                        decoration.drawUnderLayers(context)
                    }
                }

                override fun drawOverLayers(context: CartesianDrawingContext) {
                    context.canvas.withSave {
                        context.canvas.clipRect(context.layerBounds)
                        decoration.drawOverLayers(context)
                    }
                }
            }
        } + listOf(selectionDecoration)
    }

    val ieLabel = stringResource(R.string.history_impact_ie_label)
    val carbsImpactLabel = when (diagramData.carbsUnit) {
        CarbsUnit.GRAMS -> stringResource(R.string.history_impact_carbs_10_grams_per_h_label)
        CarbsUnit.KE -> stringResource(R.string.history_impact_carbs_ke_per_h_label)
    }
    val impactLabel = remember(showInsulin, showCarbs, ieLabel, carbsImpactLabel) {
        listOfNotNull(
            if (showInsulin) "$ieLabel/h" else null,
            if (showCarbs) carbsImpactLabel else null
        ).joinToString(" | ")
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = glucoseUnitLabel(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (showInsulin || showCarbs) {
                Text(
                    text = impactLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(bgLine),
                    rangeProvider = rangeProvider,
                    verticalAxisPosition = Axis.Position.Vertical.Start
                ),
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(insulinLine, carbLine),
                    rangeProvider = impactRangeProvider,
                    verticalAxisPosition = Axis.Position.Vertical.End
                ),
                startAxis = VerticalAxis.rememberStart(
                    itemPlacer = yItemPlacer,
                    label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                    size = BaseAxis.Size.Fixed(45.dp)
                ),
                endAxis = if (showInsulin || showCarbs) {
                    VerticalAxis.rememberEnd(
                        label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                        itemPlacer = impactAxisItemPlacer,
                        valueFormatter = impactAxisValueFormatter,
                        horizontalLabelPosition = VerticalAxis.HorizontalLabelPosition.Inside,
                        line = null,
                        guideline = null
                    )
                } else null,
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                    valueFormatter = xAxisValueFormatter,
                    itemPlacer = xItemPlacer
                ),
                decorations = decorations,
            ),
            modelProducer = modelProducer,
            scrollState = controlledState.scrollState,
            zoomState = controlledState.zoomState,
            modifier = Modifier
                .weight(1f)
                .pointerInput(controlledState, diagramData, onTimestampSelected, onChartClick) {
                    detectTapGestures { offset ->
                        val bounds = layerBoundsRef.bounds
                        if (onTimestampSelected != null && bounds.width > 0f) {
                            val tapX = offset.x
                            if (tapX >= bounds.left && tapX <= bounds.right) {
                                val relativeX = tapX - bounds.left
                                val totalWidthPx = controlledState.scrollState.maxValue + bounds.width
                                if (totalWidthPx > 0f) {
                                    val totalXRange = controlledState.maxX - controlledState.minX
                                    val tappedX = controlledState.minX + ((controlledState.scrollState.value + relativeX) / totalWidthPx) * totalXRange
                                    val tappedTimestampMs = (diagramData.baseTimestamp + tappedX * MS_PER_MINUTE).toLong()
                                    onTimestampSelected(Timestamp(tappedTimestampMs))
                                }
                            }
                        }
                        onChartClick?.invoke()
                    }
                },
        )
    }
}

@Composable
fun BgOverviewChart(
    diagramData: HistoryDiagramData,
    state: BgHistoryChartState,
    modifier: Modifier = Modifier,
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val scope = rememberCoroutineScope()
    var layerBounds by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(diagramData.dataSignature) {
        modelProducer.runTransaction {
            lineModel { series(x = diagramData.xValues, y = diagramData.yValues) }
        }
    }

    val decorations = remember {
        listOf(object : Decoration {
            override fun drawOverLayers(context: CartesianDrawingContext) {
                layerBounds = context.layerBounds
            }
        })
    }

    Box(modifier = modifier.height(100.dp).fillMaxWidth()) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(Fill(Color.Transparent)),
                            pointProvider = LineCartesianLayer.PointProvider.single(
                                LineCartesianLayer.Point(
                                    rememberShapeComponent(shape = CircleShape, fill = Fill(BlueA200.copy(alpha = 0.5f))),
                                    4.dp
                                )
                            )
                        )
                    ),
                    rangeProvider = remember(diagramData.minX, diagramData.maxX, diagramData.glucoseUnit) {
                        object : CartesianLayerRangeProvider {
                            override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                                if (diagramData.glucoseUnit == GlucoseUnit.MG_DL) 40.0 else 2.2
                            override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                                if (diagramData.glucoseUnit == GlucoseUnit.MG_DL) {
                                    (maxY.coerceAtLeast(200.0) + 10.0).coerceAtMost(410.0)
                                } else {
                                    (maxY.coerceAtLeast(11.1) + 0.5).coerceAtMost(22.7)
                                }
                            override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore) = diagramData.minX
                            override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore) = diagramData.maxX
                        }
                    }
                ),
                startAxis = VerticalAxis.rememberStart(
                    size = BaseAxis.Size.Fixed(45.dp),
                    label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                    itemPlacer = remember {
                    object : VerticalAxis.ItemPlacer {
                        override fun getLabelValues(
                            context: CartesianDrawingContext,
                            axisHeight: Float,
                            maxLabelHeight: Float,
                            position: Axis.Position.Vertical
                        ) = getValues(context.ranges.getYRange(position).maxY)

                        override fun getWidthMeasurementLabelValues(
                            context: CartesianMeasuringContext,
                            axisHeight: Float,
                            maxLabelHeight: Float,
                            position: Axis.Position.Vertical
                        ) = getValues(context.ranges.getYRange(position).maxY)

                        override fun getHeightMeasurementLabelValues(
                            context: CartesianMeasuringContext,
                            position: Axis.Position.Vertical
                        ) = getValues(context.ranges.getYRange(position).maxY)

                        private fun getValues(maxY: Double): List<Double> {
                            val v = mutableListOf<Double>()
                            var c = 150.0
                            while (c <= maxY) { v.add(c); c += 100.0 }
                            return v
                        }

                        override fun getTopLayerMargin(
                            context: CartesianMeasuringContext,
                            verticalLabelPosition: Position.Vertical,
                            maxLabelHeight: Float,
                            maxLineThickness: Float
                        ) = 0f

                        override fun getBottomLayerMargin(
                            context: CartesianMeasuringContext,
                            verticalLabelPosition: Position.Vertical,
                            maxLabelHeight: Float,
                            maxLineThickness: Float
                        ) = 0f
                    }
                }),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                    valueFormatter = { _, x, _ ->
                        val cal = Calendar.getInstance().apply { timeInMillis = diagramData.baseTimestamp + x.toLong() * MS_PER_MINUTE }
                        String.format(Locale.getDefault(), "%02d", cal.get(Calendar.HOUR_OF_DAY))
                    },
                    itemPlacer = remember(diagramData.baseTimestamp) {
                        object : HorizontalAxis.ItemPlacer {
                            override fun getLabelValues(
                                context: CartesianDrawingContext,
                                visibleXRange: ClosedFloatingPointRange<Double>,
                                fullXRange: ClosedFloatingPointRange<Double>,
                                maxLabelWidth: Float
                            ): List<Double> {
                                val spacing = 360.0
                                val cal = Calendar.getInstance().apply { timeInMillis = diagramData.baseTimestamp }
                                val offset = (spacing - ((cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) % spacing)) % spacing
                                val values = mutableListOf<Double>()
                                var curr = offset; while (curr <= fullXRange.endInclusive) { if (curr >= fullXRange.start) values.add(curr); curr += spacing }
                                return values
                            }

                            override fun getWidthMeasurementLabelValues(
                                context: CartesianMeasuringContext,
                                layerDimensions: CartesianLayerDimensions,
                                fullXRange: ClosedFloatingPointRange<Double>
                            ) = listOf(fullXRange.start, fullXRange.endInclusive)

                            override fun getHeightMeasurementLabelValues(
                                context: CartesianMeasuringContext,
                                layerDimensions: CartesianLayerDimensions,
                                fullXRange: ClosedFloatingPointRange<Double>,
                                maxLabelWidth: Float
                            ) = listOf(fullXRange.start, fullXRange.endInclusive)

                            override fun getStartLayerMargin(
                                context: CartesianMeasuringContext,
                                layerDimensions: CartesianLayerDimensions,
                                tickThickness: Float,
                                maxLabelWidth: Float
                            ) = 0f

                            override fun getEndLayerMargin(
                                context: CartesianMeasuringContext,
                                layerDimensions: CartesianLayerDimensions,
                                tickThickness: Float,
                                maxLabelWidth: Float
                            ) = 0f
                        }
                    }
                ),
                decorations = decorations
            ),
            modelProducer = modelProducer,
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            modifier = Modifier.fillMaxSize()
        )

        val visibleRange = state.visibleRange
        if (visibleRange != null && layerBounds.width > 0) {
            val totalRange = diagramData.maxX - diagramData.minX
            val leftFrac = ((visibleRange.start - diagramData.minX) / totalRange).coerceIn(0.0, 1.0)
            val rightFrac = ((visibleRange.endInclusive - diagramData.minX) / totalRange).coerceIn(0.0, 1.0)
            val overlayColor = ExtendedTheme.semanticColors.highContrast

            Canvas(
                modifier = Modifier.fillMaxSize().pointerInput(diagramData.dataSignature, totalRange) {
                    var dragStartRange: ClosedFloatingPointRange<Double>? = null
                    var accumulatedDelta = 0.0
                    detectDragGestures(
                        onDragStart = { dragStartRange = state.visibleRange; accumulatedDelta = 0.0 },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val startRange = dragStartRange ?: return@detectDragGestures
                            val currentLayerWidth = layerBounds.width
                            if (currentLayerWidth > 0) {
                                accumulatedDelta += (dragAmount.x / currentLayerWidth) * totalRange
                                scope.launch { state.scrollTo(startRange.start + accumulatedDelta) }
                            }
                        }
                    )
                }
            ) {
                translate(left = layerBounds.left, top = layerBounds.top) {
                    val left = leftFrac.toFloat() * layerBounds.width
                    val right = rightFrac.toFloat() * layerBounds.width
                    drawRect(overlayColor.copy(alpha = 0.3f), Offset(left, 0f), Size(right - left, layerBounds.height))
                    drawRect(overlayColor, Offset(left, 0f), Size(right - left, layerBounds.height), style = Stroke(width = 2.dp.toPx()))
                }
            }
        }
    }
}

fun createSampleDiagramData(size: Int, minsInterval: Short): HistoryDiagramData {
    val readings = createSampleReadings(size, minsInterval)
    val baseTs = readings.first().timestamp.ms

    val sampleMealType = MealType(
        id = "1",
        name = "Normal",
        components = listOf(CarbCurveComponentData(100, Minutes(90))),
        cat = Minutes(180)
    )

    val insulinApplications = listOf(
        InsulinApplication(0, Timestamp(baseTs + 30 * MS_PER_MINUTE), InsulinAmount(5.0), InsulinType(id = "1", name = "Rapid", activeSubstance = null, peak = Minutes(60.toShort()), dia = Minutes(300.toShort())), InsulinOrigin.Manual, meal = true),
        InsulinApplication(0, Timestamp(baseTs + 280 * MS_PER_MINUTE), InsulinAmount(8.0), InsulinType(id = "1", name = "Rapid", activeSubstance = null, peak = Minutes(60.toShort()), dia = Minutes(300.toShort())), InsulinOrigin.Manual, meal = true),
        InsulinApplication(0, Timestamp(baseTs + 450 * MS_PER_MINUTE), InsulinAmount(4.0), InsulinType(id = "1", name = "Rapid", activeSubstance = null, peak = Minutes(60.toShort()), dia = Minutes(300.toShort())), InsulinOrigin.Manual, meal = true)
    )

    val meals = listOf(
        MealEntry(0, Timestamp(baseTs + 20 * MS_PER_MINUTE), 50.0, sampleMealType),
        MealEntry(0, Timestamp(baseTs + 300 * MS_PER_MINUTE), 80.0, sampleMealType),
        MealEntry(0, Timestamp(baseTs + 460 * MS_PER_MINUTE), 40.0, sampleMealType)
    )

    return HistoryDiagramData.create(
        readings = readings,
        glucoseUnit = GlucoseUnit.MG_DL,
        insulinApplications = insulinApplications,
        meals = meals
    )!!
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HistoryChart5Preview() {
    val diagramData = remember { createSampleDiagramData(120, 5) }
    AppPreview {
        BgHistoryChart(
            diagramData = diagramData,
            controlledState = rememberBgHistoryChartState(initialShowHours = HistoryDiagramData.INITIAL_SHOW_HOURS_PORTRAIT),
            modifier = Modifier.height(300.dp))
    }
}

@Preview(showBackground = true)
@Composable
fun HistoryChart1Preview() {
    val diagramData = remember { createSampleDiagramData(600, 1) }
    AppPreview {
        BgHistoryChart(
            diagramData = diagramData,
            controlledState = rememberBgHistoryChartState(initialShowHours = HistoryDiagramData.INITIAL_SHOW_HOURS_PORTRAIT),
            modifier = Modifier.height(300.dp))
    }
}