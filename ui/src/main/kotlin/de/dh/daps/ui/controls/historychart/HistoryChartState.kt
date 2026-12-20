package de.dh.daps.ui.controls.historychart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import com.patrykandpatrick.vico.compose.cartesian.Scroll
import com.patrykandpatrick.vico.compose.cartesian.VicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.VicoZoomState
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import de.dh.daps.common.MS_PER_MINUTE
import de.dh.daps.common.domain.model.data.Timestamp

/**
 * State object to observe and control scrolling and zooming in [HistoryChart].
 * Public interface does NOT expose internal Vico types.
 */
@Stable
class HistoryChartState internal constructor(
    internal val scrollState: VicoScrollState,
    internal val zoomState: VicoZoomState,
    initialShowHours: Double = HistoryChartData.INITIAL_SHOW_HOURS
) {
    internal var minX by mutableDoubleStateOf(0.0)
    internal var maxX by mutableDoubleStateOf(0.0)
    internal var layerWidth by mutableFloatStateOf(0f)
    internal var currentVisibleSpanHours by mutableDoubleStateOf(initialShowHours)

    /**
     * Currently visible X-range in minutes offset relative to [HistoryChartData.baseTimestamp].
     */
    val visibleRange: ClosedFloatingPointRange<Double>? by derivedStateOf {
        val totalXRange = maxX - minX
        if (layerWidth <= 0f || totalXRange <= 0.0) {
            null
        } else {
            val totalWidthPx = scrollState.maxValue + layerWidth
            if (totalWidthPx <= 0f) {
                null
            } else {
                val startFraction = (scrollState.value / totalWidthPx).toDouble().coerceIn(0.0, 1.0)
                val endFraction = ((scrollState.value + layerWidth) / totalWidthPx).toDouble().coerceIn(0.0, 1.0)
                val startX = (minX + startFraction * totalXRange).coerceIn(minX, maxX)
                val endX = (minX + endFraction * totalXRange).coerceIn(startX, maxX)
                startX..endX
            }
        }
    }

    /**
     * Currently visible time window converted directly into [Timestamp] range using [baseTimestamp].
     */
    fun visibleTimestampRange(baseTimestamp: Long): ClosedRange<Timestamp>? {
        val range = visibleRange ?: return null
        val startMs = (baseTimestamp + range.start * MS_PER_MINUTE).toLong()
        val endMs = (baseTimestamp + range.endInclusive * MS_PER_MINUTE).toLong()
        return Timestamp(startMs)..Timestamp(endMs)
    }

    /**
     * Checks whether [x] (in minutes relative to [HistoryChartData.baseTimestamp]) is within the currently visible range.
     */
    fun isXVisible(x: Double): Boolean {
        val range = visibleRange ?: return false
        return x in range
    }

    /**
     * Checks whether [timestamp] is within the currently visible time window of the chart relative to [baseTimestamp].
     */
    fun isTimestampVisible(timestamp: Timestamp, baseTimestamp: Long): Boolean {
        val xMinutes = (timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE
        return isXVisible(xMinutes)
    }

    suspend fun scrollTo(x: Double) {
        scrollToPosition(x, positionRatio = 0.0)
    }

    /**
     * Scrolls the chart such that [x] is positioned at [positionRatio] of the visible horizontal window.
     * For example, [positionRatio] = 0.75 places [x] at 3/4 of the visible width.
     */
    suspend fun scrollToPosition(x: Double, positionRatio: Double = 0.75) {
        val totalXRange = maxX - minX
        if (totalXRange <= 0.0 || layerWidth <= 0f) return

        val totalWidthPx = scrollState.maxValue + layerWidth
        if (totalWidthPx <= 0f) return

        val contentPx = ((x - minX) / totalXRange * totalWidthPx).toFloat()
        val targetPx = (contentPx - positionRatio.toFloat() * layerWidth).coerceIn(0f, scrollState.maxValue)
        scrollState.scroll(Scroll.Absolute.pixels(targetPx))
    }

    suspend fun scrollToCenter(x: Double) {
        scrollToPosition(x, positionRatio = 0.5)
    }

    /**
     * Scrolls the chart such that [timestamp] is positioned at [positionRatio] of the visible horizontal window relative to [baseTimestamp].
     * For example, [positionRatio] = 0.75 places [timestamp] at 3/4 of the visible width.
     */
    suspend fun scrollToTimestamp(
        timestamp: Timestamp,
        baseTimestamp: Long,
        positionRatio: Double = 0.0
    ) {
        val xMinutes = (timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE
        scrollToPosition(xMinutes, positionRatio)
    }

    suspend fun scrollToCenter(timestamp: Timestamp, baseTimestamp: Long) {
        scrollToTimestamp(timestamp, baseTimestamp, positionRatio = 0.5)
    }

    /**
     * Scrolls the chart such that current time is positioned at [positionRatio] of the visible horizontal window relative to [baseTimestamp].
     */
    suspend fun scrollToNow(baseTimestamp: Long, positionRatio: Double = 0.75) {
        scrollToTimestamp(Timestamp.now(), baseTimestamp, positionRatio)
    }

    suspend fun setVisibleRange(start: Double, end: Double) {
        val requestedSpan = end - start
        if (requestedSpan <= 0.0) return

        currentVisibleSpanHours = requestedSpan / 60.0
        zoomState.zoom(Zoom.x(requestedSpan))
        scrollTo(start)
    }

    /**
     * Returns the [Timestamp] at the center of the currently visible chart area.
     */
    fun getCenterTimestamp(baseTimestamp: Long): Timestamp? {
        val range = visibleRange ?: return null
        val centerMinutes = (range.start + range.endInclusive) / 2.0
        val centerMs = (baseTimestamp + centerMinutes * MS_PER_MINUTE).toLong()
        return Timestamp(centerMs)
    }

    /**
     * Returns the visible span of the chart in hours.
     */
    fun getVisibleSpanHours(): Double {
        val range = visibleRange
        return if (range != null) {
            (range.endInclusive - range.start) / 60.0
        } else {
            currentVisibleSpanHours
        }
    }
}

/**
 * Consolidated UI view state representing the user's viewport selection, focus, and zoom level
 * for a specific day on the history screen.
 */
data class HistoryViewportState(
    val selectedTimestamp: Timestamp? = null,
    val centerTimestamp: Timestamp? = null,
    val visibleSpanHours: Double? = null
) {
    /**
     * Priority timestamp to focus on: explicit selection takes precedence over generic scroll center.
     */
    val targetCenter: Timestamp? get() = selectedTimestamp ?: centerTimestamp

    companion object {
        val Saver = Saver<HistoryViewportState, Map<String, Any?>>(
            save = { state ->
                mapOf(
                    "selectedMs" to state.selectedTimestamp?.ms,
                    "centerMs" to state.centerTimestamp?.ms,
                    "spanHours" to state.visibleSpanHours
                )
            },
            restore = { map ->
                HistoryViewportState(
                    selectedTimestamp = (map["selectedMs"] as? Long)?.let { Timestamp(it) },
                    centerTimestamp = (map["centerMs"] as? Long)?.let { Timestamp(it) },
                    visibleSpanHours = map["spanHours"] as? Double
                )
            }
        )
    }
}

@Composable
fun rememberHistoryChartState(
    initialShowHours: Double = HistoryChartData.INITIAL_SHOW_HOURS,
    initialScroll: Scroll.Absolute = Scroll.Absolute.End
): HistoryChartState {
    val scrollState = rememberVicoScrollState(scrollEnabled = true, initialScroll = initialScroll)
    val zoomState = rememberVicoZoomState(
        zoomEnabled = true,
        initialZoom = remember(initialShowHours) {
            Zoom.x(initialShowHours * 60.0)
        },
        minZoom = remember { Zoom.x(HistoryChartData.MAX_SHOW_HOURS * 60.0) },
        maxZoom = remember { Zoom.x(HistoryChartData.MIN_SHOW_HOURS * 60.0) }
    )
    return remember(scrollState, zoomState, initialShowHours) {
        HistoryChartState(scrollState, zoomState, initialShowHours)
    }
}