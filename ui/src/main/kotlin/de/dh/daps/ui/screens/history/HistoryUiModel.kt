package de.dh.daps.ui.screens.history

import de.dh.daps.common.MEAL_EDIT_THRESHOLD_HOURS
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.DeferredBolus
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.InsulinStatus
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry

enum class HistoryFilterMode {
    ALL,
    INSULIN_ONLY,
    MEALS_ONLY
}

enum class InsulinCategoryFilter {
    BASAL,
    CORRECTION,
    MEAL,
    UNCATEGORIZED
}

val DEFAULT_INSULIN_CATEGORY_FILTERS = setOf(
    InsulinCategoryFilter.CORRECTION,
    InsulinCategoryFilter.MEAL,
    InsulinCategoryFilter.UNCATEGORIZED
)

sealed interface HistoryTimelineItem {
    val id: String
    val timestamp: Timestamp

    data class Insulin(
        val application: InsulinApplication
    ) : HistoryTimelineItem {
        override val id: String get() = "insulin_${application.id}"
        override val timestamp: Timestamp get() = application.timestamp
    }

    data class Deferred(
        val deferredBolus: DeferredBolus
    ) : HistoryTimelineItem {
        override val id: String get() = "deferred_${deferredBolus.id}"
        override val timestamp: Timestamp get() = deferredBolus.timestamp
    }

    data class Meal(
        val meal: MealEntry,
        val isEditable: Boolean
    ) : HistoryTimelineItem {
        override val id: String get() = "meal_${meal.id}"
        override val timestamp: Timestamp get() = meal.timestamp
    }
}

data class HistoryUiState(
    val timelineItems: List<HistoryTimelineItem> = emptyList(),
    val allTimelineItems: List<HistoryTimelineItem> = emptyList(),
    val filterMode: HistoryFilterMode = HistoryFilterMode.ALL,
    val selectedCategories: Set<InsulinCategoryFilter> = DEFAULT_INSULIN_CATEGORY_FILTERS,
    val selectedStatuses: Set<InsulinStatus> = emptySet(),
    val insulinTypes: List<InsulinType> = emptyList(),
    val defaultInsulinType: InsulinType? = null,
    val editThresholdHours: Int = MEAL_EDIT_THRESHOLD_HOURS
) {
    val isFilterActive: Boolean
        get() = filterMode != HistoryFilterMode.ALL ||
                (selectedCategories.size < InsulinCategoryFilter.entries.size) ||
                (selectedStatuses.isNotEmpty() && selectedStatuses.size < InsulinStatus.entries.size)
}