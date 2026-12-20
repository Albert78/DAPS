package de.dh.daps.ui.controls.historychart

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.GlucoseUnit
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.ui.common.composables.DeepOrangeA700
import de.dh.daps.ui.common.composables.RedA700
import de.dh.daps.ui.common.theme.ColorBg
import de.dh.daps.ui.common.theme.ColorCarbs
import de.dh.daps.ui.common.theme.ColorInsulin

/**
 * Target range configuration for blood glucose highlighting.
 */
data class TargetRangeConfig(
    val lowThreshold: Double = 70.0,
    val highThreshold: Double = 180.0,
    val lowColor: Color = RedA700,
    val highColor: Color = DeepOrangeA700,
    val normalColor: Color = ColorBg,
    val showBackgroundBands: Boolean = true,
    val colorizePointsAndLines: Boolean = true
) {
    companion object {
        fun defaultFor(unit: GlucoseUnit): TargetRangeConfig {
            return if (unit == GlucoseUnit.MG_DL) {
                TargetRangeConfig(lowThreshold = 70.0, highThreshold = 180.0)
            } else {
                TargetRangeConfig(lowThreshold = 3.9, highThreshold = 10.0)
            }
        }
    }
}

/**
 * Configuration for the main blood glucose graph line and points.
 */
data class GlucoseLineConfig(
    val lineColor: Color = ColorBg,
    val pointSize: Dp = 4.dp,
    val breakLineGapMinutes: Double = 10.0,
    val targetRangeConfig: TargetRangeConfig? = null
)

/**
 * Configuration for impact curves (Insulin Activity & Carb Absorption).
 */
data class ImpactCurvesConfig(
    val showInsulin: Boolean = true,
    val showCarbs: Boolean = true,
    val insulinColor: Color = ColorInsulin,
    val carbColor: Color = ColorCarbs
)

/**
 * Configuration for vertical meal bars with rotated labels.
 */
data class MealBarsConfig(
    val showMealBars: Boolean = true,
    val showLabels: Boolean = true,
    val barColor: Color = ColorCarbs,
    val barWidth: Dp = 4.dp,
    val meals: List<MealEntry> = emptyList()
)

/**
 * Configuration for vertical insulin application bars.
 */
data class InsulinBarsConfig(
    val showInsulinBars: Boolean = true,
    val showLabels: Boolean = true,
    val barColor: Color = ColorInsulin,
    val barWidth: Dp = 4.dp,
    val applications: List<InsulinApplication> = emptyList()
)

/**
 * Configuration for interactive timestamp selection line and marker.
 */
data class SelectionConfig(
    val selectedTimestamp: Timestamp? = null,
    val onTimestampSelected: ((Timestamp) -> Unit)? = null,
    val lineColor: Color = ColorBg,
    val drawTriangleMarker: Boolean = true
)

/**
 * Position of the vertical Y-axis for custom series.
 */
enum class CustomAxisPosition {
    Start,
    End
}

/**
 * Extension model for extra custom graphs with configurable color and style.
 */
data class CustomSeries(
    val id: String,
    val name: String,
    val xValues: List<Double>,
    val yValues: List<Double>,
    val color: Color,
    val lineWidth: Dp = 2.dp,
    val axisPosition: CustomAxisPosition = CustomAxisPosition.End
)

/**
 * Helper extension to convert [ImpactCurvesConfig] into a list of [CustomSeries].
 */
fun HistoryChartData.createImpactSeries(
    config: ImpactCurvesConfig = ImpactCurvesConfig()
): List<CustomSeries> {
    val result = mutableListOf<CustomSeries>()
    if (config.showInsulin && insulinXValues.isNotEmpty() && insulinYValues.any { it > 0 }) {
        result.add(
            CustomSeries(
                id = "insulin_activity",
                name = "Insulin",
                xValues = insulinXValues,
                yValues = insulinYValues,
                color = config.insulinColor,
                axisPosition = CustomAxisPosition.End
            )
        )
    }
    if (config.showCarbs && carbXValues.isNotEmpty() && carbYValues.any { it > 0 }) {
        result.add(
            CustomSeries(
                id = "carb_absorption",
                name = "Carbs",
                xValues = carbXValues,
                yValues = carbYValues,
                color = config.carbColor,
                axisPosition = CustomAxisPosition.End
            )
        )
    }
    return result
}