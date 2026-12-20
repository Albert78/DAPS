package de.dh.daps.ui.screens.historychart

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.domain.model.data.BgReading
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.repository.setHistoryShowBars
import de.dh.daps.common.repository.setHistoryShowBasalInsulin
import de.dh.daps.common.repository.setHistoryShowCoreInsights
import de.dh.daps.common.repository.setHistoryShowImpactCurves
import de.dh.daps.core.SystemRegistry
import de.dh.daps.core.aps.CoreInsight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.util.Calendar
import kotlin.time.Duration.Companion.milliseconds

private data class DisplaySettings(
    val showCoreInsights: Boolean = true,
    val showBars: Boolean = true,
    val showBasalInsulin: Boolean = true,
    val showImpactCurves: Boolean = true
)

data class HistoryUiState(
    val isLoading: Boolean,
    val isError: Boolean,
    val readings: List<BgReading> = listOf(),
    val insulinApplications: List<InsulinApplication> = listOf(),
    val meals: List<MealEntry> = listOf(),
    val coreInsights: List<CoreInsight> = listOf(),
    val showCoreInsights: Boolean = true,
    val showBars: Boolean = true,
    val showBasalInsulin: Boolean = true,
    val showImpactCurves: Boolean = true,
    val dayOffset: Int = 0,
    val startTimestampMs: Long = 0L,
    val endTimestampMs: Long = 0L,
    val canNavigatePrevious: Boolean = true,
    val canNavigateNext: Boolean = false,
    val isLatestDay: Boolean = true
) {
    val dataSignature: Any get() {
        val firstBg = readings.firstOrNull()?.timestamp?.ms ?: 0L
        val lastBg = readings.lastOrNull()?.timestamp?.ms ?: 0L
        val firstInsulin = insulinApplications.firstOrNull()?.timestamp?.ms ?: 0L
        val lastInsulin = insulinApplications.lastOrNull()?.timestamp?.ms ?: 0L
        val firstMeal = meals.firstOrNull()?.timestamp?.ms ?: 0L
        val lastMeal = meals.lastOrNull()?.timestamp?.ms ?: 0L
        val firstInsight = coreInsights.firstOrNull()?.timestamp?.ms ?: 0L
        val lastInsight = coreInsights.lastOrNull()?.timestamp?.ms ?: 0L
        return "${readings.size}_${firstBg}_${lastBg}_${insulinApplications.size}_${firstInsulin}_${lastInsulin}_${meals.size}_${firstMeal}_${lastMeal}_${coreInsights.size}_${firstInsight}_${lastInsight}_${dayOffset}_${isLatestDay}_${showCoreInsights}_${showBars}_${showBasalInsulin}_${showImpactCurves}"
    }
}

/**
 * ViewModel for blood glucose history.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    systemRegistry: SystemRegistry
) : ViewModel() {
    private val glucoseRepository = systemRegistry.glucoseRepository
    private val treatmentRepository = systemRegistry.treatmentRepository
    private val systemMetricsRepository = systemRegistry.systemMetricsRepository
    private val appPreferencesRepository = systemRegistry.appPreferencesRepository

    private val _dayOffset = MutableStateFlow(0)
    val dayOffset: StateFlow<Int> = _dayOffset.asStateFlow()

    val showCoreInsights: StateFlow<Boolean> = appPreferencesRepository.historyShowCoreInsights
    val showBars: StateFlow<Boolean> = appPreferencesRepository.historyShowBars
    val showBasalInsulin: StateFlow<Boolean> = appPreferencesRepository.historyShowBasalInsulin
    val showImpactCurves: StateFlow<Boolean> = appPreferencesRepository.historyShowImpactCurves

    fun setShowCoreInsights(show: Boolean) {
        viewModelScope.launch {
            appPreferencesRepository.setHistoryShowCoreInsights(show)
        }
    }

    fun setShowBars(show: Boolean) {
        viewModelScope.launch {
            appPreferencesRepository.setHistoryShowBars(show)
        }
    }

    fun setShowBasalInsulin(show: Boolean) {
        viewModelScope.launch {
            appPreferencesRepository.setHistoryShowBasalInsulin(show)
        }
    }

    fun setShowImpactCurves(show: Boolean) {
        viewModelScope.launch {
            appPreferencesRepository.setHistoryShowImpactCurves(show)
        }
    }

    fun navigatePreviousDay() {
        _dayOffset.update { offset -> offset + 1 }
    }

    fun navigateNextDay() {
        _dayOffset.update { offset -> (offset - 1).coerceAtLeast(0) }
    }

    val historyUiState: StateFlow<HistoryUiState> = _dayOffset
        .flatMapLatest { dayOffset ->
            val now = Timestamp.now()
            val (startTimestamp, endTimestamp) = if (dayOffset == 0) {
                val start = now.minusHours(26.0) // Now minus 2 hours yesterday
                val end = now
                Pair(start, end)
            } else {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = now.ms
                    add(Calendar.DAY_OF_YEAR, -dayOffset)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val start = Timestamp(cal.timeInMillis - 60 * 60 * 1000L) // 23:00 on the previous day
                val end = Timestamp(cal.timeInMillis + 25 * 60 * 60 * 1000L) // 01:00 on the next day
                Pair(start, end)
            }

            val bgFlow = glucoseRepository.observeBgReadingsRange(startTimestamp, endTimestamp).distinctUntilChanged()

            val insulinFlow = if (dayOffset == 0) {
                treatmentRepository.observeInsulinApplicationsSince(startTimestamp).distinctUntilChanged()
            } else {
                treatmentRepository.observeInsulinApplicationsRange(startTimestamp, endTimestamp).distinctUntilChanged()
            }

            val mealsFlow = if (dayOffset == 0) {
                treatmentRepository.observeMealsSince(startTimestamp).distinctUntilChanged()
            } else {
                treatmentRepository.observeMealsRange(startTimestamp, endTimestamp).distinctUntilChanged()
            }

            val insightsFlow = if (dayOffset == 0) {
                systemMetricsRepository.observeInsightsSince(startTimestamp).distinctUntilChanged()
            } else {
                systemMetricsRepository.observeInsightsRange(startTimestamp, endTimestamp).distinctUntilChanged()
            }

            val settingsFlow = combine(
                appPreferencesRepository.historyShowCoreInsights,
                appPreferencesRepository.historyShowBars,
                appPreferencesRepository.historyShowBasalInsulin,
                appPreferencesRepository.historyShowImpactCurves
            ) { showCoreInsights, showBars, showBasalInsulin, showImpactCurves ->
                DisplaySettings(showCoreInsights, showBars, showBasalInsulin, showImpactCurves)
            }

            combine(
                bgFlow,
                insulinFlow,
                mealsFlow,
                insightsFlow,
                settingsFlow
            ) { readings, insulin, meals, insights, settings ->
                val canNavigateNext = dayOffset > 0
                val isLatestDay = dayOffset == 0

                Log.d(TAG, "Updating history data for dayOffset=$dayOffset ($startTimestamp to $endTimestamp) with ${readings.size} readings, ${insulin.size} insulin apps, ${meals.size} meals, ${insights.size} insights")

                HistoryUiState(
                    isLoading = false,
                    isError = false,
                    readings = readings,
                    insulinApplications = insulin,
                    meals = meals,
                    coreInsights = insights,
                    showCoreInsights = settings.showCoreInsights,
                    showBars = settings.showBars,
                    showBasalInsulin = settings.showBasalInsulin,
                    showImpactCurves = settings.showImpactCurves,
                    dayOffset = dayOffset,
                    startTimestampMs = startTimestamp.ms,
                    endTimestampMs = endTimestamp.ms,
                    canNavigatePrevious = true,
                    canNavigateNext = canNavigateNext,
                    isLatestDay = isLatestDay
                )
            }.debounce(300.milliseconds)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HistoryUiState(isLoading = true, isError = false)
        )

    companion object {
        val TAG = HistoryViewModel::class.simpleName

        class Factory(
            private val registry: SystemRegistry,
        ) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return HistoryViewModel(registry) as T
            }
        }
    }
}