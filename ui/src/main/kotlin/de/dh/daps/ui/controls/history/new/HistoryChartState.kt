package de.dh.daps.ui.controls.history.new

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
    internal val zoomState: VicoZoomState
) {
    internal var minX by mutableDoubleStateOf(0.0)
    internal var maxX by mutableDoubleStateOf(0.0)
    internal var layerWidth by mutableFloatStateOf(0f)

    /**
     * Currently visible X-range in minutes offset relative to [HistoryChartData.baseTimestamp].
     */
    val visibleRange: ClosedFloatingPointRange<Double>? by derivedStateOf {
        val totalXRange = maxX - minX
        if (layerWidth <= 0 || totalXRange <= 0.0 || scrollState.maxValue < 0f) {
            null
        } else {
            val totalWidthPx = scrollState.maxValue + layerWidth
            val visibleWidthPx = layerWidth.toDouble()
            val scrollPx = scrollState.value.toDouble()

            val startFrac = (scrollPx / totalWidthPx).coerceIn(0.0, 1.0)
            val endFrac = ((scrollPx + visibleWidthPx) / totalWidthPx).coerceIn(0.0, 1.0)

            val startX = minX + startFrac * totalXRange
            val endX = minX + endFrac * totalXRange
            startX..endX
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

    suspend fun scrollTo(x: Double) {
        val totalXRange = maxX - minX
        if (totalXRange <= 0.0) return
        val totalWidthPx = scrollState.maxValue + layerWidth
        if (totalWidthPx <= 0f) return

        val targetFrac = ((x - minX) / totalXRange).coerceIn(0.0, 1.0)
        val targetPx = (targetFrac * totalWidthPx).toFloat()
        scrollState.scroll(Scroll.Absolute.pixels(targetPx))
    }

    suspend fun scrollToCenter(x: Double) {
        val range = visibleRange
        if (range != null) {
            val visibleSpan = range.endInclusive - range.start
            scrollTo(x - visibleSpan / 2.0)
        } else {
            scrollTo(x)
        }
    }

    suspend fun scrollToTimestamp(timestamp: Timestamp, baseTimestamp: Long) {
        val xMinutes = (timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE
        scrollTo(xMinutes)
    }

    suspend fun scrollToCenter(timestamp: Timestamp, baseTimestamp: Long) {
        val xMinutes = (timestamp.ms - baseTimestamp).toDouble() / MS_PER_MINUTE
        scrollToCenter(xMinutes)
    }

    suspend fun setVisibleRange(start: Double, end: Double) {
        val requestedSpan = end - start
        if (requestedSpan <= 0.0) return

        zoomState.zoom(Zoom.x(requestedSpan))
        scrollTo(start)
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
    return remember(scrollState, zoomState) {
        HistoryChartState(scrollState, zoomState)
    }
}