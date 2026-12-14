package de.dh.daps.ui.screens.mealtypes

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import de.dh.daps.common.domain.calculation.CarbCurveComponent
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.FramedCard
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.theme.ColorCarbs
import de.dh.daps.ui.common.theme.ExtendedTheme

@Composable
fun MealTypeCarbAbsorptionChart(
    cat: Int,
    components: List<CarbCurveComponentData>,
    modifier: Modifier = Modifier
) {
    val modelProducer = remember { CartesianChartModelProducer() }

    val catMinutes = remember(cat) {
        cat.coerceAtLeast(1)
    }

    val validComponents = remember(components) {
        components.filter { it.weight > 0 && it.peakMinutes.value > 0 }
    }

    val maxX = remember(catMinutes) {
        catMinutes.toDouble()
    }

    val (xValues, yValues, maxY) = remember(validComponents, maxX) {
        val xList = mutableListOf<Double>()
        val yList = mutableListOf<Double>()
        val step = 2.0

        if (validComponents.isEmpty()) {
            xList.add(0.0)
            xList.add(maxX)
            yList.add(0.0)
            yList.add(0.0)
            Triple(xList, yList, 10.0)
        } else {
            val totalWeight = validComponents.sumOf { it.weight }.toDouble()
            val weightScale = if (totalWeight > 0) 1.0 / 100.0 else 0.0
            val curvesWithWeight = validComponents.map { comp ->
                CarbCurveComponent(
                    peakMinutes = comp.peakMinutes.value.toDouble(),
                    delayMinutes = comp.delayMinutes.value.toDouble(),
                    decayMinutes = comp.decayMinutes.value.toDouble()
                ) to (comp.weight.toDouble() * weightScale)
            }

            var currentMaxY = 0.0
            var t = 0.0
            while (t <= maxX) {
                xList.add(t)
                var totalActivity = 0.0
                for ((curve, weightFraction) in curvesWithWeight) {
                    totalActivity += curve.normalizedActivity(t) * weightFraction
                }
                val ratePercentPerHour = totalActivity * 6000.0
                yList.add(ratePercentPerHour)
                if (ratePercentPerHour > currentMaxY) {
                    currentMaxY = ratePercentPerHour
                }
                t += step
            }
            if (xList.lastOrNull() != maxX) {
                xList.add(maxX)
                var totalActivity = 0.0
                for ((curve, weightFraction) in curvesWithWeight) {
                    totalActivity += curve.normalizedActivity(maxX) * weightFraction
                }
                val ratePercentPerHour = totalActivity * 6000.0
                yList.add(ratePercentPerHour)
            }
            Triple(xList, yList, currentMaxY.coerceAtLeast(10.0))
        }
    }

    LaunchedEffect(xValues, yValues) {
        modelProducer.runTransaction {
            lineModel {
                series(x = xValues, y = yValues)
            }
        }
    }

    val rangeProvider = remember(maxX, maxY) {
        object : CartesianLayerRangeProvider {
            override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) = 0.0
            override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) = maxY * 1.15
            override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore) = 0.0
            override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore) = maxX
        }
    }

    val initialZoom = remember(maxX) { Zoom.x(maxX) }
    val zoomState = rememberVicoZoomState(
        zoomEnabled = true,
        initialZoom = initialZoom,
        minZoom = Zoom.Content
    )

    val xAxisValueFormatter = remember {
        CartesianValueFormatter { _, x, _ ->
            "${x.toInt()}m"
        }
    }

    val xAxisItemPlacer = remember(maxX) {
        object : HorizontalAxis.ItemPlacer {
            override fun getLabelValues(
                context: CartesianDrawingContext,
                visibleXRange: ClosedFloatingPointRange<Double>,
                fullXRange: ClosedFloatingPointRange<Double>,
                maxLabelWidth: Float
            ): List<Double> {
                val visibleSpan = (visibleXRange.endInclusive - visibleXRange.start).coerceAtLeast(1.0)
                val step = when {
                    visibleSpan <= 45.0 -> 10.0
                    visibleSpan <= 90.0 -> 15.0
                    visibleSpan <= 180.0 -> 30.0
                    visibleSpan <= 360.0 -> 60.0
                    else -> 120.0
                }
                val values = mutableListOf<Double>()
                val startTick = (kotlin.math.floor(visibleXRange.start / step) * step).coerceAtLeast(0.0)
                var curr = startTick
                val endX = fullXRange.endInclusive

                while (curr <= visibleXRange.endInclusive && curr <= endX) {
                    values.add(curr)
                    curr += step
                }
                if (visibleXRange.start <= 0.0 && (values.isEmpty() || values.first() > 0.0)) {
                    values.add(0, 0.0)
                }
                if (visibleXRange.endInclusive >= endX - (step * 0.4) && values.lastOrNull() != endX) {
                    if (values.isNotEmpty() && endX - values.last() < step * 0.5) {
                        values[values.lastIndex] = endX
                    } else {
                        values.add(endX)
                    }
                }
                return values.distinct()
            }

            override fun getWidthMeasurementLabelValues(
                context: CartesianMeasuringContext,
                layerDimensions: CartesianLayerDimensions,
                fullXRange: ClosedFloatingPointRange<Double>
            ) = listOf(0.0, maxX)

            override fun getHeightMeasurementLabelValues(
                context: CartesianMeasuringContext,
                layerDimensions: CartesianLayerDimensions,
                fullXRange: ClosedFloatingPointRange<Double>,
                maxLabelWidth: Float
            ) = listOf(0.0, maxX)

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

    val yAxisValueFormatter = remember {
        CartesianValueFormatter { _, y, _ ->
            "${y.toInt()}%"
        }
    }

    val carbLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(ColorCarbs)),
        areaFill = LineCartesianLayer.AreaFill.single(Fill(ColorCarbs.copy(alpha = 0.2f))),
        pointProvider = null
    )

    FramedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.meal_type_chart_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.meal_type_chart_y_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            CartesianChartHost(
                chart = rememberCartesianChart(
                    rememberLineCartesianLayer(
                        lineProvider = LineCartesianLayer.LineProvider.series(carbLine),
                        rangeProvider = rangeProvider,
                        verticalAxisPosition = Axis.Position.Vertical.End
                    ),
                    endAxis = VerticalAxis.rememberEnd(
                        label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                        valueFormatter = yAxisValueFormatter,
                        horizontalLabelPosition = VerticalAxis.HorizontalLabelPosition.Inside,
                        line = null
                    ),
                    bottomAxis = HorizontalAxis.rememberBottom(
                        label = rememberAxisLabelComponent(style = TextStyle(color = ExtendedTheme.semanticColors.highContrast)),
                        valueFormatter = xAxisValueFormatter,
                        itemPlacer = xAxisItemPlacer
                    )
                ),
                modelProducer = modelProducer,
                zoomState = zoomState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            )
        }
    }
}

@Preview(showBackground = true, name = "Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Mode")
@Composable
fun MealTypeCarbAbsorptionChartPreview() {
    AppPreview {
        MealTypeCarbAbsorptionChart(
            cat = 180,
            components = listOf(
                CarbCurveComponentData(60, Minutes(30)),
                CarbCurveComponentData(40, Minutes(90))
            ),
            modifier = Modifier.padding(16.dp)
        )
    }
}