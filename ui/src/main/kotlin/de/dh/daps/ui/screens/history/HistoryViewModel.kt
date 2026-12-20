package de.dh.daps.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.dh.daps.common.MEAL_EDIT_THRESHOLD_HOURS
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.DeferredBolus
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.InsulinOrigin
import de.dh.daps.common.domain.model.therapy.InsulinStatus
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private data class TreatmentData(
    val applications: List<InsulinApplication>,
    val deferredBoluses: List<DeferredBolus>,
    val meals: List<MealEntry>
)

private data class FilterState(
    val types: List<InsulinType>,
    val defaultType: InsulinType?,
    val filterMode: HistoryFilterMode,
    val categories: Set<InsulinCategoryFilter>,
    val statuses: Set<InsulinStatus>
)

class HistoryViewModel(
    registry: SystemRegistry
) : ViewModel() {

    private val treatmentRepository = registry.treatmentRepository
    private val therapyManager = registry.therapyManager

    private val _insulinTypes = MutableStateFlow<List<InsulinType>>(emptyList())
    private val _defaultInsulinType = MutableStateFlow<InsulinType?>(null)
    private val _filterMode = MutableStateFlow(HistoryFilterMode.ALL)
    private val _selectedCategories = MutableStateFlow<Set<InsulinCategoryFilter>>(DEFAULT_INSULIN_CATEGORY_FILTERS)
    private val _selectedStatuses = MutableStateFlow<Set<InsulinStatus>>(emptySet())

    init {
        viewModelScope.launch {
            _insulinTypes.value = treatmentRepository.getAllInsulinTypes()
            _defaultInsulinType.value = therapyManager.getPumpInsulinType()
        }
    }

    private val treatmentDataFlow = combine(
        treatmentRepository.observeFullInsulinApplications(includeCancelled = true),
        treatmentRepository.deferredBolusesState,
        treatmentRepository.observeFullMeals()
    ) { applications, deferredBoluses, meals ->
        TreatmentData(applications, deferredBoluses, meals)
    }

    private val filterStateFlow = combine(
        _insulinTypes,
        _defaultInsulinType,
        _filterMode,
        _selectedCategories,
        _selectedStatuses
    ) { types, defaultType, mode, categories, statuses ->
        FilterState(types, defaultType, mode, categories, statuses)
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        treatmentDataFlow,
        filterStateFlow
    ) { data, filter ->
        val now = Timestamp.now()
        val thresholdCutoff = now.minusHours(MEAL_EDIT_THRESHOLD_HOURS)

        val insulinItems = data.applications.map { HistoryTimelineItem.Insulin(it) }
        val deferredItems = data.deferredBoluses.map { HistoryTimelineItem.Deferred(it) }
        val mealItems = data.meals.map { meal ->
            HistoryTimelineItem.Meal(
                meal = meal,
                isEditable = meal.timestamp >= thresholdCutoff
            )
        }

        val allItems = (insulinItems + deferredItems + mealItems).sortedByDescending { it.timestamp }

        val filteredItems = allItems.filter { item ->
            when (item) {
                is HistoryTimelineItem.Insulin -> {
                    if (filter.filterMode == HistoryFilterMode.MEALS_ONLY) {
                        false
                    } else {
                        val application = item.application
                        val isUncategorized = !application.basal && !application.correction && !application.meal
                        val matchesCategory = if (filter.categories.isEmpty()) {
                            false
                        } else {
                            (filter.categories.contains(InsulinCategoryFilter.BASAL) && application.basal) ||
                            (filter.categories.contains(InsulinCategoryFilter.CORRECTION) && application.correction) ||
                            (filter.categories.contains(InsulinCategoryFilter.MEAL) && application.meal) ||
                            (filter.categories.contains(InsulinCategoryFilter.UNCATEGORIZED) && isUncategorized)
                        }
                        val matchesStatus = if (filter.statuses.isEmpty() || filter.statuses.size == InsulinStatus.entries.size) {
                            true
                        } else {
                            application.status in filter.statuses
                        }
                        matchesCategory && matchesStatus
                    }
                }
                is HistoryTimelineItem.Deferred -> {
                    if (filter.filterMode == HistoryFilterMode.MEALS_ONLY) {
                        false
                    } else {
                        val matchesCategory = filter.categories.contains(InsulinCategoryFilter.MEAL)
                        val matchesStatus = if (filter.statuses.isEmpty() || filter.statuses.size == InsulinStatus.entries.size) {
                            true
                        } else {
                            InsulinStatus.Scheduled in filter.statuses
                        }
                        matchesCategory && matchesStatus
                    }
                }
                is HistoryTimelineItem.Meal -> {
                    filter.filterMode == HistoryFilterMode.ALL || filter.filterMode == HistoryFilterMode.MEALS_ONLY
                }
            }
        }

        HistoryUiState(
            timelineItems = filteredItems,
            allTimelineItems = allItems,
            filterMode = filter.filterMode,
            selectedCategories = filter.categories,
            selectedStatuses = filter.statuses,
            insulinTypes = filter.types,
            defaultInsulinType = filter.defaultType,
            editThresholdHours = MEAL_EDIT_THRESHOLD_HOURS
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HistoryUiState()
        )

    fun setFilterMode(mode: HistoryFilterMode) {
        _filterMode.value = mode
    }

    fun setInsulinFilters(categories: Set<InsulinCategoryFilter>, statuses: Set<InsulinStatus>) {
        _selectedCategories.value = categories
        _selectedStatuses.value = statuses
    }

    fun clearFilters() {
        _filterMode.value = HistoryFilterMode.ALL
        _selectedCategories.value = DEFAULT_INSULIN_CATEGORY_FILTERS
        _selectedStatuses.value = emptySet()
    }

    fun addManualInsulin(
        amount: InsulinAmount,
        insulinType: InsulinType,
        timestamp: Timestamp,
        basal: Boolean,
        correction: Boolean,
        meal: Boolean
    ) {
        viewModelScope.launch {
            val application = InsulinApplication(
                timestamp = timestamp,
                amount = amount,
                insulinType = insulinType,
                origin = InsulinOrigin.Manual,
                basal = basal,
                correction = correction,
                meal = meal
            )
            treatmentRepository.addInsulinApplication(application)
        }
    }

    fun updateManualInsulin(
        application: InsulinApplication,
        newAmount: InsulinAmount,
        newType: InsulinType,
        timestamp: Timestamp,
        basal: Boolean,
        correction: Boolean,
        meal: Boolean
    ) {
        viewModelScope.launch {
            val updated = application.copy(
                dose = application.dose.copy(timestamp = timestamp, amount = newAmount, insulinType = newType),
                basal = basal,
                correction = correction,
                meal = meal
            )
            treatmentRepository.updateInsulinApplication(updated)
        }
    }

    fun deleteInsulin(application: InsulinApplication) {
        viewModelScope.launch {
            treatmentRepository.removeInsulinApplication(application)
        }
    }

    fun toggleInvalidated(application: InsulinApplication) {
        viewModelScope.launch {
            val newStatus = if (application.status == InsulinStatus.Invalidated) {
                InsulinStatus.Confirmed
            } else {
                InsulinStatus.Invalidated
            }
            treatmentRepository.setInsulinApplicationStatus(application.id, newStatus)
        }
    }

    fun deleteDeferredBolus(deferredBolus: DeferredBolus) {
        viewModelScope.launch {
            treatmentRepository.removeDeferredBolus(deferredBolus)
        }
    }

    fun updateDeferredBolus(
        deferredBolus: DeferredBolus,
        newAmount: InsulinAmount,
        newTimestamp: Timestamp
    ) {
        viewModelScope.launch {
            val updated = deferredBolus.copy(
                amount = newAmount,
                timestamp = newTimestamp
            )
            treatmentRepository.updateDeferredBolus(updated)
        }
    }

    fun deleteMeal(meal: MealEntry) {
        viewModelScope.launch {
            treatmentRepository.removeMealEntry(meal)
        }
    }

    companion object {
        class Factory(private val registry: SystemRegistry) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HistoryViewModel(registry) as T
            }
        }
    }
}