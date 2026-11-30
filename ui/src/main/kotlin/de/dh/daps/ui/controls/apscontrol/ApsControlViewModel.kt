package de.dh.daps.ui.controls.apscontrol

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.engine.ApsMode
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel for the [ApsControlCard] component on the dashboard.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ApsControlViewModel(
    systemRegistry: SystemRegistry
) : ViewModel() {
    private val therapyManager = systemRegistry.therapyManager
    private val systemOrchestrator = systemRegistry.systemOrchestrator

    private val basalStatusFlow = systemRegistry.pumpManager.activeInsulinPump.flatMapLatest { pump ->
        pump?.basalStatus ?: flowOf(null)
    }

    val uiState: StateFlow<ApsControlUiState> = combine(
        therapyManager.currentTherapySettingsFlow,
        basalStatusFlow,
        systemOrchestrator.apsMode,
        systemOrchestrator.availableApsModes,
        therapyManager.observeTherapySnapshot()
    ) { settings, basalStatus, mode, availableModes, snapshot ->
        val now = Timestamp.now()
        val effectiveSettings = snapshot.getSettingsAt(now)

        ApsControlUiState(
            profileName = settings.insulinProfile.name,
            adjustmentPercentage = settings.insulinAdjustmentPercentage,
            adjustmentHint = settings.adjustmentHint,
            basalStatus = basalStatus,
            currentBasal = effectiveSettings.basalRate,
            target = effectiveSettings.targetBg,
            lowThreshold = effectiveSettings.lowThreshold,
            activeAlertProfileName = settings.effectiveAlertProfile.name,
            selectedMode = mode,
            availableModes = availableModes,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ApsControlUiState(isLoading = true)
    )

    fun setApsMode(mode: ApsMode) {
        systemOrchestrator.setApsMode(mode)
    }

    companion object {
        class Factory(private val registry: SystemRegistry) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return ApsControlViewModel(registry) as T
            }
        }
    }
}