package de.dh.daps.ui.controls.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgReading
import de.dh.daps.common.domain.model.data.BgSampleKind
import de.dh.daps.common.domain.model.data.GlucoseUnit
import de.dh.daps.common.domain.model.data.Tick
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.TherapySnapshot
import de.dh.daps.common.domain.model.therapy.toActiveDoses
import de.dh.daps.common.infrastructure.TickHandler
import de.dh.daps.common.infrastructure.TickPriority
import de.dh.daps.common.repository.glucoseUnit
import de.dh.daps.core.SystemRegistry
import de.dh.daps.core.aps.CoreState
import de.dh.daps.core.orchestration.ApsIssue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for real-time system status including current glucose, IOB, COB and APS state.
 */
class CurrentStateViewModel(
    systemRegistry: SystemRegistry
) : ViewModel(), TickHandler {
    private val _glucoseUiState = MutableStateFlow(GlucoseUiState(
        isLoading = true
    ))
    val glucoseUiState = _glucoseUiState.asStateFlow()

    private val _apsStatusUiState = MutableStateFlow(ApsStatusUiState())
    val apsStatusUiState = _apsStatusUiState.asStateFlow()

    private val _therapySummaryUiState = MutableStateFlow(TherapySummaryUiState())
    val therapySummaryUiState = _therapySummaryUiState.asStateFlow()

    val currentStateUiState: StateFlow<CurrentStateUiState> = combine(
        _glucoseUiState,
        _apsStatusUiState,
        _therapySummaryUiState
    ) { glucose, apsStatus, therapySummary ->
        CurrentStateUiState(
            glucoseState = glucose,
            apsStatusState = apsStatus,
            therapySummaryState = therapySummary
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CurrentStateUiState()
    )

    private val timeService = systemRegistry.timeService
    private val glucoseSourceManager = systemRegistry.glucoseSourceManager
    private val glucoseRepository = systemRegistry.glucoseRepository
    private val treatmentRepository = systemRegistry.treatmentRepository
    private val therapyManager = systemRegistry.therapyManager
    private val systemOrchestrator = systemRegistry.systemOrchestrator
    private val appPreferencesRepository = systemRegistry.appPreferencesRepository

    val carbsInsulinCalculator = systemRegistry.carbsInsulinCalculator

    private val _tickCounter = MutableStateFlow(0)

    override suspend fun onTick(tick: Tick) {
        _tickCounter.value++
    }

    init {
        timeService.registerTickHandler(TickPriority.UI, this, "SystemUI")

        viewModelScope.launch {
            val bgHistoryStart = Timestamp.now().minusHours(3.0)
            val history10hStart = Timestamp.now().minusHours(10.0)
            combine(
                glucoseRepository.observeBgReadingsSince(bgHistoryStart),
                treatmentRepository.observeInsulinApplicationsSince(history10hStart),
                treatmentRepository.observeMealsSince(history10hStart),
                therapyManager.therapySnapshotNotNull,
                systemOrchestrator.coreState,
                systemOrchestrator.apsIssues,
                systemOrchestrator.isCalculating,
                _tickCounter
            ) { args ->
                val readings = args[0] as List<BgReading>
                val insulin = args[1] as List<InsulinApplication>
                val meals = args[2] as List<MealEntry>
                val snapshot = args[3] as TherapySnapshot
                val coreState = args[4] as CoreState
                val apsIssues = args[5] as Set<ApsIssue>
                val isCalculating = args[6] as Boolean

                val now = Timestamp.now()

                // Hard limit IOB/COB calculation input to max 10 hours
                val limit10hMs = now.minusHours(10.0).ms
                val filteredInsulin = insulin.filter { it.timestamp.ms >= limit10hMs }
                val filteredMeals = meals.filter { it.timestamp.ms >= limit10hMs }

                val calculatedIob = carbsInsulinCalculator.iob(insulinDoses = filteredInsulin.toActiveDoses(), timestamp = now, snapshot = snapshot)
                val calculatedCob = carbsInsulinCalculator.cob(meals = filteredMeals, timestamp = now, includeFutureMeals = false)

                _therapySummaryUiState.value = TherapySummaryUiState(
                    isLoading = false,
                    iob = calculatedIob,
                    cob = calculatedCob
                )

                _apsStatusUiState.value = ApsStatusUiState(
                    isLoading = false,
                    coreState = coreState,
                    apsIssues = apsIssues,
                    isCalculating = isCalculating
                )

                updateGlucoseUiModel(readings)
            }.collect { }
        }
    }

    private fun updateGlucoseUiModel(readings: List<BgReading>) {
        val glucoseUnit = appPreferencesRepository.cachedPreferences.value?.glucoseUnit ?: GlucoseUnit.MG_DL

        val now = Timestamp.now()
        val timestampNowMs = now.ms
        val limitMs = timestampNowMs - 20 * 60 * 1000L

        val recentReadings = readings.filter {
            it.sampleKind == BgSampleKind.Value && it.timestamp.ms >= limitMs
        }

        val latest = recentReadings.lastOrNull()

        val nextExpectedTimestamp = glucoseSourceManager.predictNextValueTimestamp()
        val readingsTimeDelay = glucoseSourceManager.readingsTimeDelay

        _glucoseUiState.update {
            if (latest == null) {
                val limit2HoursMs = timestampNowMs - OLD_READINGS_THRESHOLD
                val olderReading = readings
                    .lastOrNull { it.sampleKind == BgSampleKind.Value && it.timestamp.ms > limit2HoursMs }

                if (olderReading == null) {
                    GlucoseUiState(
                        isLoading = false,
                        currentBgValue = CurrentBgData.invalid(),
                        nextExpectedTimestamp = nextExpectedTimestamp,
                        readingsTimeDelay = readingsTimeDelay
                    )
                } else {
                    GlucoseUiState(
                        isLoading = false,
                        currentBgValue = CurrentBgData.oldValue(
                            bgValue = olderReading.value,
                            timestamp = olderReading.timestamp
                        ),
                        nextExpectedTimestamp = nextExpectedTimestamp,
                        readingsTimeDelay = readingsTimeDelay
                    )
                }
            } else {
                val bgValue = latest.value

                val n = recentReadings.size
                val regressionDelta5m: Double? = if (n >= 2) {
                    val firstTs = recentReadings.first().timestamp.ms
                    var sumX = 0.0
                    var sumY = 0.0
                    var sumXY = 0.0
                    var sumXX = 0.0
                    recentReadings.forEach { reading ->
                        val x = (reading.timestamp.ms - firstTs) / 60000.0
                        val y = reading.value.mgdl
                        sumX += x
                        sumY += y
                        sumXY += x * y
                        sumXX += x * x
                    }
                    val denominator = n * sumXX - sumX * sumX
                    if (denominator != 0.0) {
                        val slopePerMin = (n * sumXY - sumX * sumY) / denominator
                        slopePerMin * 5.0
                    } else 0.0
                } else {
                    null
                }

                val trend: BgTrend? = if (regressionDelta5m == null) null else when {
                    regressionDelta5m >= 14.0 -> BgTrend.DoubleUp
                    regressionDelta5m >= 10.0 -> BgTrend.SingleUp
                    regressionDelta5m >= 6.0 -> BgTrend.FortyFiveUp
                    regressionDelta5m <= -14.0 -> BgTrend.DoubleDown
                    regressionDelta5m <= -10.0 -> BgTrend.SingleDown
                    regressionDelta5m <= -6.0 -> BgTrend.FortyFiveDown
                    else -> BgTrend.Flat
                }

                GlucoseUiState(
                    isLoading = false,
                    currentBgValue = CurrentBgData.valid(
                        bgValue = bgValue,
                        delta = regressionDelta5m?.let { BgDelta.fromMgDl(it.toInt()) },
                        trend = trend,
                        timestamp = latest.timestamp,
                        glucoseUnit = glucoseUnit
                    ),
                    nextExpectedTimestamp = nextExpectedTimestamp,
                    readingsTimeDelay = readingsTimeDelay
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timeService.unregisterTickHandler(this)
    }

    companion object {
        val TAG = CurrentStateViewModel::class.simpleName

        const val OLD_READINGS_THRESHOLD = 2 * 60 * 60 * 1000L

        class Factory(
            private val registry: SystemRegistry,
        ) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return CurrentStateViewModel(registry) as T
            }
        }
    }
}