package de.dh.daps.ui.controls.state

import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.GlucoseUnit
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.core.aps.CoreState
import de.dh.daps.core.orchestration.ApsIssue

import de.dh.daps.common.domain.model.therapy.InsulinAmount

enum class BgTrend {
    DoubleUp,
    SingleUp,
    FortyFiveUp,
    Flat,
    FortyFiveDown,
    SingleDown,
    DoubleDown,
    NotComputable
}

data class CurrentBgData (
    val isValueOld: Boolean = false,
    val bgValue: BgValue = BgValue.INVALID,
    val delta: BgDelta? = null,
    val trend: BgTrend? = BgTrend.Flat,
    val timestamp: Timestamp = Timestamp(0),
    val glucoseUnit: GlucoseUnit = GlucoseUnit.MG_DL
) {
    companion object {
        fun valid(
            bgValue: BgValue,
            delta: BgDelta? = null,
            trend: BgTrend? = BgTrend.Flat,
            timestamp: Timestamp = Timestamp(0),
            glucoseUnit: GlucoseUnit = GlucoseUnit.MG_DL
        ) = CurrentBgData(
            isValueOld = false,
            bgValue = bgValue,
            delta = delta,
            trend = trend,
            timestamp = timestamp,
            glucoseUnit = glucoseUnit
        )

        fun oldValue(
            bgValue: BgValue,
            timestamp: Timestamp = Timestamp(0),
            glucoseUnit: GlucoseUnit = GlucoseUnit.MG_DL
        ) = CurrentBgData(
            isValueOld = true,
            bgValue = bgValue,
            delta = null,
            trend = null,
            timestamp = timestamp,
            glucoseUnit = glucoseUnit
        )

        fun invalid(): CurrentBgData? = null
    }
}

/**
 * UI state for glucose readings and timing information.
 */
data class GlucoseUiState(
    val isLoading: Boolean = true,
    val currentBgValue: CurrentBgData? = null,
    val nextExpectedTimestamp: Timestamp = Timestamp.INVALID,
    val readingsTimeDelay: Minutes = Minutes(5)
)

/**
 * UI state for the APS algorithm and loop calculation status.
 */
data class ApsStatusUiState(
    val isLoading: Boolean = true,
    val coreState: CoreState = CoreState.Uninitialized,
    val apsIssues: Set<ApsIssue> = emptySet(),
    val isCalculating: Boolean = false
)

/**
 * UI state for the current therapy summary (IOB/COB).
 */
data class TherapySummaryUiState(
    val isLoading: Boolean = true,
    val iob: InsulinAmount = InsulinAmount.ZERO,
    val cob: Double = 0.0
)

/**
 * Composite UI state for the overall current status section.
 */
data class CurrentStateUiState(
    val glucoseState: GlucoseUiState = GlucoseUiState(),
    val apsStatusState: ApsStatusUiState = ApsStatusUiState(),
    val therapySummaryState: TherapySummaryUiState = TherapySummaryUiState()
)