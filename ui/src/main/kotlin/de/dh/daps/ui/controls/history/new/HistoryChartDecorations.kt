package de.dh.daps.ui.controls.history.new

import android.content.Context
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.withSave
import androidx.core.graphics.withSave
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import de.dh.daps.common.MS_PER_MINUTE
import de.dh.daps.ui.common.formatters.formatCarbsValue
import de.dh.daps.ui.common.formatters.formatInsulinUnitLabel
import java.util.Locale

internal class LayerBoundsRef {
    var bounds: Rect = Rect.Zero
}

/**
 * Custom Vico [Decoration] for drawing target range background bands,
 * threshold-colored points and lines, meal bars, insulin bars, and selection indicators.
 */
internal class HistoryChartDecoration(
    private val context: Context,
    private val data: HistoryChartData,
    private val controlledState: HistoryChartState,
    private val targetRangeConfig: TargetRangeConfig?,
    private val mealBarsConfig: MealBarsConfig?,
    private val insulinBarsConfig: InsulinBarsConfig?,
    private val selectionConfig: SelectionConfig?,
    private val layerBoundsRef: LayerBoundsRef
) : Decoration {

    private val linePaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = 3f
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    private val trianglePaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
    }

    private val trianglePath = Path()

    private val barPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
    }

    private val textPaint = Paint().apply {
        isAntiAlias = true
        textSize = 28f
        typeface = Typeface.DEFAULT_BOLD
    }

    private val bandPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
    }

    private val pointPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
    }

    override fun drawUnderLayers(context: CartesianDrawingContext) {
        val bounds = context.layerBounds
        layerBoundsRef.bounds = bounds

        if (controlledState.layerWidth != bounds.width) {
            controlledState.layerWidth = bounds.width
        }

        context.canvas.withSave {
            context.canvas.clipRect(bounds)

            // 1. Draw Target Range Background Bands if configured
            if (targetRangeConfig?.showBackgroundBands == true) {
                val yRange = context.ranges.getYRange(Axis.Position.Vertical.Start)
                val minY = yRange.minY
                val maxY = yRange.maxY

                if (maxY > minY) {
                    // Low BG Band (minY..lowThreshold)
                    val lowYPx = bounds.bottom - ((targetRangeConfig.lowThreshold - minY) / (maxY - minY) * bounds.height).toFloat()
                    bandPaint.color = targetRangeConfig.lowColor.copy(alpha = 0.12f).toArgb()
                    context.canvas.nativeCanvas.drawRect(
                        bounds.left,
                        lowYPx.coerceIn(bounds.top, bounds.bottom),
                        bounds.right,
                        bounds.bottom,
                        bandPaint
                    )

                    // High BG Band (highThreshold..maxY)
                    val highYPx = bounds.bottom - ((targetRangeConfig.highThreshold - minY) / (maxY - minY) * bounds.height).toFloat()
                    bandPaint.color = targetRangeConfig.highColor.copy(alpha = 0.12f).toArgb()
                    context.canvas.nativeCanvas.drawRect(
                        bounds.left,
                        bounds.top,
                        bounds.right,
                        highYPx.coerceIn(bounds.top, bounds.bottom),
                        bandPaint
                    )
                }
            }
        }
    }

    override fun drawOverLayers(context: CartesianDrawingContext) {
        val bounds = context.layerBounds
        val totalXRange = controlledState.maxX - controlledState.minX
        if (totalXRange <= 0.0 || bounds.width <= 0f) return

        val totalWidthPx = controlledState.scrollState.maxValue + bounds.width
        if (totalWidthPx <= 0f) return

        val scrollValue = controlledState.scrollState.value

        context.canvas.withSave {
            context.canvas.clipRect(bounds)
            val nativeCanvas = context.canvas.nativeCanvas

            // 2. Meal Bars with Vertical Labels
            val mealsToDraw = mealBarsConfig?.meals?.ifEmpty { null } ?: data.meals
            if (mealBarsConfig?.showMealBars == true && mealsToDraw.isNotEmpty()) {
                barPaint.color = mealBarsConfig.barColor.toArgb()
                textPaint.color = mealBarsConfig.barColor.toArgb()

                val barWidthPx = 10f
                val maxCarbs = 100.0

                for (meal in mealsToDraw) {
                    val x = (meal.timestamp.ms - data.baseTimestamp).toDouble() / MS_PER_MINUTE
                    val pixelX = bounds.left + ((x - controlledState.minX) / totalXRange * totalWidthPx).toFloat() - scrollValue

                    if (pixelX >= bounds.left - 20f && pixelX <= bounds.right + 20f) {
                        val barHeight = ((meal.carbGrams / maxCarbs).coerceIn(0.15, 0.55) * bounds.height).toFloat()
                        val topY = (bounds.bottom - barHeight).coerceAtLeast(bounds.top + 60f)

                        nativeCanvas.drawRect(pixelX - barWidthPx / 2f, topY, pixelX + barWidthPx / 2f, bounds.bottom, barPaint)

                        if (mealBarsConfig.showLabels) {
                            val label = formatCarbsValue(
                                valueInGrams = meal.carbGrams,
                                unit = data.carbsUnit,
                                context = this.context,
                                withUnit = true
                            )
                            val textY = topY - 10f
                            val textXOffset = pixelX + (textPaint.textSize / 3f)
                            nativeCanvas.withSave {
                                rotate(-90f, textXOffset, textY)
                                drawText(label, textXOffset, textY, textPaint)
                            }
                        }
                    }
                }
            }

            // 3. Insulin Application Bars with Vertical Labels
            val appsToDraw = insulinBarsConfig?.applications?.ifEmpty { null } ?: data.insulinApplications
            if (insulinBarsConfig?.showInsulinBars == true && appsToDraw.isNotEmpty()) {
                barPaint.color = insulinBarsConfig.barColor.toArgb()
                textPaint.color = insulinBarsConfig.barColor.toArgb()

                val maxIu = 20.0
                val barWidthPx = 10f

                for (app in appsToDraw) {
                    val x = (app.timestamp.ms - data.baseTimestamp).toDouble() / MS_PER_MINUTE
                    val pixelX = bounds.left + ((x - controlledState.minX) / totalXRange * totalWidthPx).toFloat() - scrollValue

                    if (pixelX >= bounds.left - 20f && pixelX <= bounds.right + 20f) {
                        val barHeight = ((app.amount.iu / maxIu).coerceIn(0.15, 0.55) * bounds.height).toFloat()
                        val topY = (bounds.bottom - barHeight).coerceAtLeast(bounds.top + 60f)

                        nativeCanvas.drawRect(pixelX - barWidthPx / 2f, topY, pixelX + barWidthPx / 2f, bounds.bottom, barPaint)

                        if (insulinBarsConfig.showLabels) {
                            val iu = app.amount.iu
                            val unitStr = formatInsulinUnitLabel(this.context)
                            val numStr = when {
                                iu % 1.0 == 0.0 -> String.format(Locale.getDefault(), "%.0f", iu)
                                (iu * 10.0) % 1.0 == 0.0 -> String.format(Locale.getDefault(), "%.1f", iu)
                                else -> String.format(Locale.getDefault(), "%.2f", iu)
                            }
                            val label = "$numStr $unitStr"
                            val textY = topY - 10f
                            val textXOffset = pixelX + (textPaint.textSize / 3f)
                            nativeCanvas.withSave {
                                rotate(-90f, textXOffset, textY)
                                drawText(label, textXOffset, textY, textPaint)
                            }
                        }
                    }
                }
            }

            // 4. Threshold Colored Points
            if (targetRangeConfig?.colorizePointsAndLines == true) {
                val yRange = context.ranges.getYRange(com.patrykandpatrick.vico.compose.cartesian.axis.Axis.Position.Vertical.Start)
                val minY = yRange.minY
                val maxY = yRange.maxY

                val pointRadius = 8f

                if (maxY > minY) {
                    for (chunk in data.bgChunks) {
                        for ((x, y) in chunk) {
                            val pixelX = bounds.left + ((x - controlledState.minX) / totalXRange * totalWidthPx).toFloat() - scrollValue
                            if (pixelX >= bounds.left && pixelX <= bounds.right) {
                                val pixelY = bounds.bottom - ((y - minY) / (maxY - minY) * bounds.height).toFloat()
                                val color = when {
                                    y < targetRangeConfig.lowThreshold -> targetRangeConfig.lowColor
                                    y > targetRangeConfig.highThreshold -> targetRangeConfig.highColor
                                    else -> targetRangeConfig.normalColor
                                }
                                pointPaint.color = color.toArgb()
                                nativeCanvas.drawCircle(pixelX, pixelY, pointRadius, pointPaint)
                            }
                        }
                    }
                }
            }

            // 5. Selection Line & Triangle Marker
            val selectedTimestamp = selectionConfig?.selectedTimestamp
            if (selectedTimestamp != null) {
                val selectedX = (selectedTimestamp.ms - data.baseTimestamp).toDouble() / MS_PER_MINUTE
                val pixelX = bounds.left + ((selectedX - controlledState.minX) / totalXRange * totalWidthPx).toFloat() - scrollValue

                if (pixelX >= bounds.left && pixelX <= bounds.right) {
                    val selColor = selectionConfig.lineColor.toArgb()
                    linePaint.color = selColor
                    trianglePaint.color = selColor

                    nativeCanvas.drawLine(pixelX, bounds.top, pixelX, bounds.bottom, linePaint)

                    if (selectionConfig.drawTriangleMarker) {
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
}