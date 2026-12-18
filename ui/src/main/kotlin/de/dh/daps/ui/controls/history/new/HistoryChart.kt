package de.dh.daps.ui.controls.history.new

import android.content.res.Configuration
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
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
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import de.dh.daps.common.MS_PER_MINUTE
import de.dh.daps.common.domain.model.data.CarbsUnit
import de.dh.daps.common.domain.model.data.GlucoseUnit
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.BlueA200
import de.dh.daps.ui.common.formatters.glucoseUnitLabel
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.theme.ExtendedTheme
import de.dh.daps.ui.controls.history.createSampleReadings
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@Composable
fun HistoryChart(
    data: HistoryChartData,
    modifier: Modifier = Modifier,
    state: HistoryChartState = rememberHistoryChartState(),
    glucoseLineConfig: GlucoseLineConfig = GlucoseLineConfig(),
    impactCurvesConfig: ImpactCurvesConfig = ImpactCurvesConfig(),
    targetRangeConfig: TargetRangeConfig? = null,
    mealBarsConfig: MealBarsConfig? = null,
    insulinBarsConfig: InsulinBarsConfig? = null,
    selectionConfig: SelectionConfig? = null,
    customSeries: List<CustomSeries> = emptyList(),
    onChartClick: (() -> Unit)? = null
) {
    val modelProducer = remember { CartesianChartModelProducer() }

    SideEffect {
        state.minX = data.minX
        state.maxX = data.maxX
    }

    val showInsulin = impactCurvesConfig.showInsulin
    val showCarbs = impactCurvesConfig.showCarbs

    LaunchedEffect(data.dataSignature, showInsulin, showCarbs, customSeries) {
        modelProducer.runTransaction {
            lineModel {
                // Layer 0: BG chunks (line gap breaking)
                if (data.bgChunks.isEmpty()) {
                    series(x = listOf(0.0, data.maxX), y = listOf(0.0, 0.0))
                } else {
                    for (chunk in data.bgChunks) {
                        series(x = chunk.map { it.first }, y = chunk.map { it.second })
                    }
                }
            }
            lineModel {
                // Layer 1: Impact curves & custom series
                if (showInsulin && data.insulinXValues.isNotEmpty()) {
                    series(x = data.insulinXValues, y = data.insulinYValues)
                } else if (showCarbs && data.carbXValues.isNotEmpty()) {
                    series(x = listOf(0.0, data.maxX), y = listOf(0.0, 0.0))
                }

                if (showCarbs && data.carbXValues.isNotEmpty()) {
                    series(x = data.carbXValues, y = data.carbYValues)
                } else if (showInsulin && data.insulinXValues.isNotEmpty()) {
                    series(x = listOf(0.0, data.maxX), y = listOf(0.0, 0.0))
                }

                for (series in customSeries) {
                    series(x = series.xValues, y = series.yValues)
                }
            }
        }
    }

    val rangeProvider = remember(data.minX, data.maxX, data.glucoseUnit) {
        object : CartesianLayerRangeProvider {
            override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                if (data.glucoseUnit == GlucoseUnit.MG_DL) 40.0 else 2.2

            override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                if (data.glucoseUnit == GlucoseUnit.MG_DL) {
                    (maxY.coerceAtLeast(200.0) + 10.0).coerceAtMost(410.0)
                } else {
                    (maxY.coerceAtLeast(11.1) + 0.5).coerceAtMost(22.7)
                }

            override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore) = data.minX
            override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore) = data.maxX
        }
    }

    val impactRangeProvider = remember(data.minX, data.maxX) {
        object : CartesianLayerRangeProvider {
            override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) = 0.0
            override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) = maxY.coerceAtLeast(1.0)
            override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore) = data.minX
            override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore) = data.maxX
        }
    }

    val bgLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(glucoseLineConfig.lineColor)),
        pointProvider = LineCartesianLayer.PointProvider.single(
            LineCartesianLayer.Point(
                rememberShapeComponent(shape = CircleShape, fill = Fill(glucoseLineConfig.lineColor)),
                glucoseLineConfig.pointSize
            )
        )
    )

    val insulinLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(impactCurvesConfig.insulinColor))
    )

    val carbLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(impactCurvesConfig.carbColor))
    )

    val xAxisValueFormatter = remember(data.baseTimestamp) {
        CartesianValueFormatter { _, x, _ ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = data.baseTimestamp + x.toLong() * MS_PER_MINUTE
            }
            String.format(Locale.getDefault(), "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        }
    }

    val xItemPlacer = remember(data.baseTimestamp) {
        object : HorizontalAxis.ItemPlacer {
            override fun getLabelValues(
                context: CartesianDrawingContext,
                visibleXRange: ClosedFloatingPointRange<Double>,
                fullXRange: ClosedFloatingPointRange<Double>,
                maxLabelWidth: Float
            ): List<Double> {
                val span = visibleXRange.endInclusive - visibleXRange.start
                val spacing = when {
                    span <= 120.0 -> 30.0
                    span <= 360.0 -> 60.0
                    span <= 720.0 -> 120.0
                    else -> 240.0
                }
                val cal = Calendar.getInstance().apply { timeInMillis = data.baseTimestamp }
                val minuteOfHour = cal.get(Calendar.MINUTE)
                val offset = (spacing - (minuteOfHour % spacing)) % spacing
                val values = mutableListOf<Double>()
                var curr = offset
                while (curr <= fullXRange.endInclusive) {
                    if (curr >= fullXRange.start) {
                        values.add(curr)
                    }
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

    val layerBoundsRef = remember { LayerBoundsRef() }

    val decoration = remember(data, state, targetRangeConfig, glucoseLineConfig, mealBarsConfig, insulinBarsConfig, selectionConfig) {
        HistoryChartDecoration(
            data = data,
            controlledState = state,
            targetRangeConfig = targetRangeConfig,
            mealBarsConfig = mealBarsConfig,
            insulinBarsConfig = insulinBarsConfig,
            selectionConfig = selectionConfig,
            layerBoundsRef = layerBoundsRef
        )
    }

    val ieLabel = stringResource(R.string.history_impact_ie_label)
    val carbsImpactLabel = when (data.carbsUnit) {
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
                    label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                    size = BaseAxis.Size.Fixed(45.dp)
                ),
                endAxis = if (showInsulin || showCarbs) {
                    VerticalAxis.rememberEnd(
                        label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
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
                decorations = listOf(decoration)
            ),
            modelProducer = modelProducer,
            scrollState = state.scrollState,
            zoomState = state.zoomState,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onChartClick != null && selectionConfig?.onTimestampSelected == null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onChartClick
                        )
                    } else Modifier
                )
                .pointerInput(state, data, selectionConfig, onChartClick) {
                    detectTapGestures { offset ->
                        val bounds = layerBoundsRef.bounds
                        val onSelected = selectionConfig?.onTimestampSelected
                        if (onSelected != null && bounds.width > 0f) {
                            val tapX = offset.x
                            if (tapX >= bounds.left && tapX <= bounds.right) {
                                val relativeX = tapX - bounds.left
                                val totalWidthPx = state.scrollState.maxValue + bounds.width
                                if (totalWidthPx > 0f) {
                                    val totalXRange = state.maxX - state.minX
                                    val tappedX = state.minX + ((state.scrollState.value + relativeX) / totalWidthPx) * totalXRange
                                    val tappedTimestampMs = (data.baseTimestamp + tappedX * MS_PER_MINUTE).toLong()
                                    onSelected(Timestamp(tappedTimestampMs))
                                }
                            }
                        }
                        onChartClick?.invoke()
                    }
                }
        )
    }
}

/**
 * Convenience wrapper for [HistoryChart] that handles null data gracefully.
 */
@Composable
fun HistoryChartOrDefault(
    data: HistoryChartData?,
    modifier: Modifier = Modifier,
    state: HistoryChartState = rememberHistoryChartState(),
    glucoseLineConfig: GlucoseLineConfig = GlucoseLineConfig(),
    impactCurvesConfig: ImpactCurvesConfig = ImpactCurvesConfig(),
    targetRangeConfig: TargetRangeConfig? = null,
    mealBarsConfig: MealBarsConfig? = null,
    insulinBarsConfig: InsulinBarsConfig? = null,
    selectionConfig: SelectionConfig? = null,
    customSeries: List<CustomSeries> = emptyList(),
    onChartClick: (() -> Unit)? = null
) {
    HistoryChart(
        data = data ?: remember { HistoryChartData.empty() },
        modifier = modifier,
        state = state,
        glucoseLineConfig = glucoseLineConfig,
        impactCurvesConfig = impactCurvesConfig,
        targetRangeConfig = targetRangeConfig,
        mealBarsConfig = mealBarsConfig,
        insulinBarsConfig = insulinBarsConfig,
        selectionConfig = selectionConfig,
        customSeries = customSeries,
        onChartClick = onChartClick
    )
}

/**
 * Mini overview chart for daytime range navigation.
 */
@Composable
fun HistoryOverviewChart(
    data: HistoryChartData,
    state: HistoryChartState,
    modifier: Modifier = Modifier
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val scope = rememberCoroutineScope()
    var layerBounds by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(data.dataSignature) {
        modelProducer.runTransaction {
            lineModel {
                if (data.bgChunks.isEmpty()) {
                    series(x = listOf(0.0, data.maxX), y = listOf(0.0, 0.0))
                } else {
                    for (chunk in data.bgChunks) {
                        series(x = chunk.map { it.first }, y = chunk.map { it.second })
                    }
                }
            }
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
                    rangeProvider = remember(data.minX, data.maxX, data.glucoseUnit) {
                        object : CartesianLayerRangeProvider {
                            override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                                if (data.glucoseUnit == GlucoseUnit.MG_DL) 40.0 else 2.2
                            override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) =
                                if (data.glucoseUnit == GlucoseUnit.MG_DL) {
                                    (maxY.coerceAtLeast(200.0) + 10.0).coerceAtMost(410.0)
                                } else {
                                    (maxY.coerceAtLeast(11.1) + 0.5).coerceAtMost(22.7)
                                }
                            override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore) = data.minX
                            override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore) = data.maxX
                        }
                    }
                ),
                startAxis = VerticalAxis.rememberStart(
                    size = BaseAxis.Size.Fixed(45.dp),
                    label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast))
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                    valueFormatter = { _, x, _ ->
                        val cal = Calendar.getInstance().apply { timeInMillis = data.baseTimestamp + x.toLong() * MS_PER_MINUTE }
                        String.format(Locale.getDefault(), "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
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
            val totalRange = data.maxX - data.minX
            val leftFrac = ((visibleRange.start - data.minX) / totalRange).coerceIn(0.0, 1.0)
            val rightFrac = ((visibleRange.endInclusive - data.minX) / totalRange).coerceIn(0.0, 1.0)
            val overlayColor = ExtendedTheme.semanticColors.highContrast

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(data.dataSignature, totalRange) {
                        var dragStartRange: ClosedFloatingPointRange<Double>? = null
                        var accumulatedDelta = 0.0
                        detectDragGestures(
                            onDragStart = {
                                dragStartRange = state.visibleRange
                                accumulatedDelta = 0.0
                            },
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

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HistoryChartPreview() {
    val readings = remember { createSampleReadings(120, 5) }
    val data = remember {
        HistoryChartData.create(
            readings = readings,
            glucoseUnit = GlucoseUnit.MG_DL
        )
    }
    AppPreview {
        if (data != null) {
            HistoryChart(
                data = data,
                modifier = Modifier.height(300.dp),
                targetRangeConfig = TargetRangeConfig(lowThreshold = 70.0, highThreshold = 180.0),
                mealBarsConfig = MealBarsConfig(showMealBars = true),
                insulinBarsConfig = InsulinBarsConfig(showInsulinBars = true)
            )
        }
    }
}