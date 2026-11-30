package de.dh.daps.ui.controls.apscontrol

import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.engine.ApsMode
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.pump.BasalStatus

/**
 * UI state for the ApsControlCard.
 */
data class ApsControlUiState(
    val profileName: String = "",
    val adjustmentPercentage: Int = 0,
    val adjustmentHint: String? = null,
    val basalStatus: BasalStatus? = null,
    val currentBasal: InsulinAmount = InsulinAmount.ZERO,
    val target: BgValue = BgValue.INVALID,
    val lowThreshold: BgValue = BgValue.INVALID,
    val activeAlertProfileName: String = "-",
    val selectedMode: ApsMode = ApsMode.AutoCorrection,
    val availableModes: List<ApsMode> = ApsMode.entries,
    val isLoading: Boolean = false
) {
    val isSuspended: Boolean
        get() = selectedMode == ApsMode.Suspend || basalStatus?.isSuspended == true
}