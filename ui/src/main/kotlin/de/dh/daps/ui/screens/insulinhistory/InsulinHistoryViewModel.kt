package de.dh.daps.ui.screens.insulinhistory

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
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class InsulinCategoryFilter {
    BASAL, CORRECTION, MEAL, UNCATEGORIZED
}

val DEFAULT_INSULIN_CATEGORY_FILTERS = setOf(InsulinCategoryFilter.CORRECTION, InsulinCategoryFilter.MEAL, InsulinCategoryFilter.UNCATEGORIZED)

sealed interface InsulinHistoryUiItem {
    val id: Long
    val timestamp: Timestamp
    val amount: InsulinAmount

    data class DeliveredApplication(
        val application: InsulinApplication
    ) : InsulinHistoryUiItem {
        override val id: Long get() = application.id
        override val timestamp: Timestamp get() = application.timestamp
        override val amount: InsulinAmount get() = application.amount
    }

    data class ScheduledDeferredBolus(
        val deferredBolus: DeferredBolus
    ) : InsulinHistoryUiItem {
        override val id: Long get() = deferredBolus.id
        override val timestamp: Timestamp get() = deferredBolus.timestamp
        override val amount: InsulinAmount get() = deferredBolus.amount
    }
}

data class InsulinHistoryUiState(
    val insulinEntries: List<InsulinHistoryUiItem> = emptyList(),
    val allInsulinEntries: List<InsulinHistoryUiItem> = emptyList(),
    val insulinTypes: List<InsulinType> = emptyList(),
    val defaultInsulinType: InsulinType? = null,
    val editThresholdHours: Int = MEAL_EDIT_THRESHOLD_HOURS,
    val selectedCategories: Set<InsulinCategoryFilter> = DEFAULT_INSULIN_CATEGORY_FILTERS,
    val selectedStatuses: Set<InsulinStatus> = emptySet()
) {
    val isFilterActive: Boolean
        get() = (selectedCategories.size < InsulinCategoryFilter.entries.size) ||
                (selectedStatuses.isNotEmpty() && selectedStatuses.size < InsulinStatus.entries.size)
}

class InsulinHistoryViewModel(
    private val registry: SystemRegistry
) : ViewModel() {

    private val treatmentRepository = registry.treatmentRepository
    private val therapyManager = registry.therapyManager

    private val _insulinTypes = MutableStateFlow<List<InsulinType>>(emptyList())
    private val _defaultInsulinType = MutableStateFlow<InsulinType?>(null)
    private val _selectedCategories = MutableStateFlow<Set<InsulinCategoryFilter>>(DEFAULT_INSULIN_CATEGORY_FILTERS)
    private val _selectedStatuses = MutableStateFlow<Set<InsulinStatus>>(emptySet())

    init {
        viewModelScope.launch {
            _insulinTypes.value = treatmentRepository.getAllInsulinTypes()
            _defaultInsulinType.value = therapyManager.getPumpInsulinType()
        }
    }

    val uiState: StateFlow<InsulinHistoryUiState> = combine(
        treatmentRepository.observeFullInsulinApplications(includeCancelled = true),
        treatmentRepository.deferredBolusesState,
        _insulinTypes,
        _defaultInsulinType,
        combine(_selectedCategories, _selectedStatuses) { c, s -> c to s }
    ) { entries, deferredBoluses, types, defaultType, (categories, statuses) ->
        val applicationItems = entries.map { InsulinHistoryUiItem.DeliveredApplication(it) }
        val deferredItems = deferredBoluses.map { InsulinHistoryUiItem.ScheduledDeferredBolus(it) }

        val allSorted = (applicationItems + deferredItems).sortedByDescending { it.timestamp }
        val filteredEntries = allSorted.filter { item ->
            when (item) {
                is InsulinHistoryUiItem.DeliveredApplication -> {
                    val application = item.application
                    val isUncategorized = !application.basal && !application.correction && !application.meal
                    val matchesCategory = if (categories.isEmpty()) {
                        false
                    } else {
                        (categories.contains(InsulinCategoryFilter.BASAL) && application.basal) ||
                        (categories.contains(InsulinCategoryFilter.CORRECTION) && application.correction) ||
                        (categories.contains(InsulinCategoryFilter.MEAL) && application.meal) ||
                        (categories.contains(InsulinCategoryFilter.UNCATEGORIZED) && isUncategorized)
                    }
                    val matchesStatus = if (statuses.isEmpty() || statuses.size == InsulinStatus.entries.size) {
                        true
                    } else {
                        application.status in statuses
                    }
                    matchesCategory && matchesStatus
                }
                is InsulinHistoryUiItem.ScheduledDeferredBolus -> {
                    val matchesCategory = categories.contains(InsulinCategoryFilter.MEAL)
                    val matchesStatus = if (statuses.isEmpty() || statuses.size == InsulinStatus.entries.size) {
                        true
                    } else {
                        InsulinStatus.Scheduled in statuses
                    }
                    matchesCategory && matchesStatus
                }
            }
        }

        InsulinHistoryUiState(
            insulinEntries = filteredEntries,
            allInsulinEntries = allSorted,
            insulinTypes = types,
            defaultInsulinType = defaultType,
            editThresholdHours = MEAL_EDIT_THRESHOLD_HOURS,
            selectedCategories = categories,
            selectedStatuses = statuses
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = InsulinHistoryUiState()
        )

    fun setFilters(categories: Set<InsulinCategoryFilter>, statuses: Set<InsulinStatus>) {
        _selectedCategories.value = categories
        _selectedStatuses.value = statuses
    }

    fun clearFilters() {
        _selectedCategories.value = DEFAULT_INSULIN_CATEGORY_FILTERS
        _selectedStatuses.value = emptySet()
    }

    companion object {
        class Factory(private val registry: SystemRegistry) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return InsulinHistoryViewModel(registry) as T
            }
        }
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
}