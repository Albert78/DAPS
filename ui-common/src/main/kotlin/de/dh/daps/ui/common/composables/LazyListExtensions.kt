package de.dh.daps.ui.common.composables

import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.abs

/**
 * Animates scrolling to the [index]. If the distance from current position is larger than
 * [threshold], it first instantly jumps to an intermediate position near the target before
 * animating the remaining distance.
 */
suspend fun LazyListState.animateScrollToItemFast(
    index: Int,
    scrollOffset: Int = 0,
    threshold: Int = 10,
) {
    val validIndex = index.coerceAtLeast(0)
    val currentIndex = firstVisibleItemIndex
    val distance = validIndex - currentIndex
    if (abs(distance) > threshold) {
        val intermediateIndex = if (distance > 0) {
            (validIndex - threshold).coerceAtLeast(currentIndex)
        } else {
            (validIndex + threshold).coerceAtMost(currentIndex)
        }
        val validIntermediate = intermediateIndex.coerceAtLeast(0)
        scrollToItem(validIntermediate, scrollOffset)
    }
    animateScrollToItem(validIndex, scrollOffset)
}