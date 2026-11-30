package de.dh.daps.ui.screens.therapy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.domain.model.alarm.AlertProfile
import de.dh.daps.common.domain.model.data.BgBlock
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.GlucoseUnit
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.data.getBgForMinute
import de.dh.daps.common.domain.model.therapy.CurrentTherapySettings
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinProfile
import de.dh.daps.common.domain.model.therapy.ScheduledTherapyAdjustment
import de.dh.daps.common.domain.model.therapy.TherapyAdjustment
import de.dh.daps.common.domain.pump.BasalStatus
import de.dh.daps.common.repository.glucoseUnit
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class InsulinProfileUiState(
    val name: String = "",
    val activeProfileId: Long? = null,
    val isfRange: String = "",
    val crRange: String = "",
    val basalRange: String = "",
    val profile: InsulinProfile? = null
)

data class TherapyAdjustmentUiState(
    val percentage: Int = 0,
    val targetBgOverride: BgValue? = null,
    val lowThresholdOverride: BgValue? = null,
    val alertProfileOverrideId: Long? = null,
    val alertProfileOverrideName: String? = null,
    val adjustmentHint: String? = null,
    val adjustmentEndTime: Timestamp? = null
) {
    val isAdjustmentActive: Boolean
        get() = percentage != 0 ||
                targetBgOverride != null ||
                lowThresholdOverride != null ||
                alertProfileOverrideId != null
}

data class ActiveTherapyStatusUiState(
    val profile: InsulinProfileUiState = InsulinProfileUiState(),
    val adjustment: TherapyAdjustmentUiState = TherapyAdjustmentUiState(),
    val currentIsf: BgDelta = BgDelta.ZERO,
    val currentCr: Double = 0.0,
    val currentBasal: InsulinAmount = InsulinAmount.ZERO,
    val basalStatus: BasalStatus? = null,
    val activeAlertProfileName: String = "-",
    val target: BgValue = BgValue.INVALID,
    val lowThreshold: BgValue = BgValue.INVALID,
    val baseTarget: BgValue = BgValue.INVALID,
    val baseLow: BgValue = BgValue.INVALID
)

data class CurrentTherapyUiState(
    val isLoading: Boolean = true,
    val activeTherapyStatus: ActiveTherapyStatusUiState = ActiveTherapyStatusUiState(),
    val scheduledTherapyAdjustment: ScheduledTherapyAdjustment? = null,
    val glucoseUnit: GlucoseUnit = GlucoseUnit.MG_DL,
    val availableInsulinProfiles: List<InsulinProfile> = emptyList(),
    val availableAlertProfiles: List<AlertProfile> = emptyList(),
    val defaultBgBlocks: List<BgBlock> = emptyList(),
    val therapyAdjustmentPresets: List<TherapyAdjustment> = emptyList()
)

/**
 * ViewModel for viewing and selecting the current therapy settings.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CurrentTherapyViewModel(
    systemRegistry: SystemRegistry
) : ViewModel() {
    private val _uiState = MutableStateFlow(CurrentTherapyUiState())
    val uiState: StateFlow<CurrentTherapyUiState> = _uiState

    private val therapyManager = systemRegistry.therapyManager
    private val appPreferencesRepository = systemRegistry.appPreferencesRepository

    init {
        val glucoseUnitFlow = appPreferencesRepository.cachedPreferences.map { it.glucoseUnit }
        val basalStatusFlow = systemRegistry.pumpManager.activeInsulinPump.flatMapLatest { pump ->
            pump?.basalStatus ?: flowOf(null)
        }
        combine(
            therapyManager.currentTherapySettingsFlow,
            therapyManager.observeAllInsulinProfiles(),
            systemRegistry.alertProfileRepository.observeAllAlertProfiles(),
            glucoseUnitFlow,
            therapyManager.observeScheduledTherapyAdjustment(),
            therapyManager.observeAllTherapyAdjustments(),
            basalStatusFlow,
            therapyManager.observeTherapySnapshot()
        ) { flows ->
            @Suppress("UNCHECKED_CAST")
            updateState(
                currentSettings = flows[0] as CurrentTherapySettings,
                profiles = flows[1] as List<InsulinProfile>,
                alertProfiles = flows[2] as List<AlertProfile>,
                unit = flows[3] as GlucoseUnit,
                scheduledAdjustment = flows[4] as ScheduledTherapyAdjustment?,
                presets = flows[5] as List<TherapyAdjustment>,
                basalStatus = flows[6] as BasalStatus?
            )
        }.launchIn(viewModelScope)
    }

    private suspend fun updateState(
        currentSettings: CurrentTherapySettings,
        profiles: List<InsulinProfile>,
        alertProfiles: List<AlertProfile>,
        unit: GlucoseUnit,
        scheduledAdjustment: ScheduledTherapyAdjustment?,
        presets: List<TherapyAdjustment>,
        basalStatus: BasalStatus?
    ) {
        val now = Timestamp.now()
        val isf = therapyManager.getIsfFactor(now)
        val cr = therapyManager.getCrFactor(now)
        val basal = therapyManager.getBasalPerHour(now)
        val bgSettings = therapyManager.getBgSettings(now)

        val crValues = currentSettings.insulinProfile.crBlocks.map { it.amount }
        val isfValues = currentSettings.insulinProfile.isfBlocks.map { it.amount }
        val basalValues = currentSettings.insulinProfile.basalBlocks.map { it.amount }

        val minuteSinceMidnight = now.minutesSinceMidnight()
        val baseBg = currentSettings.defaultBgBlocks.getBgForMinute(minuteSinceMidnight)

        val profileUiState = InsulinProfileUiState(
            name = currentSettings.insulinProfile.name,
            activeProfileId = currentSettings.insulinProfile.id,
            isfRange = formatIsfRange(isfValues, unit),
            crRange = formatRange(crValues, "%.1f"),
            basalRange = formatRange(basalValues, "%.2f"),
            profile = currentSettings.insulinProfile
        )

        val adjustmentUiState = TherapyAdjustmentUiState(
            percentage = currentSettings.insulinAdjustmentPercentage,
            targetBgOverride = currentSettings.targetBgOverride,
            lowThresholdOverride = currentSettings.lowThresholdOverride,
            alertProfileOverrideId = currentSettings.alertProfileOverrideId,
            alertProfileOverrideName = currentSettings.alertProfileOverride?.name,
            adjustmentHint = currentSettings.adjustmentHint,
            adjustmentEndTime = currentSettings.adjustmentEndTime
        )

        val activeTherapyStatus = ActiveTherapyStatusUiState(
            profile = profileUiState,
            adjustment = adjustmentUiState,
            currentIsf = isf,
            currentCr = cr,
            currentBasal = basal,
            basalStatus = basalStatus,
            activeAlertProfileName = currentSettings.effectiveAlertProfile.name,
            target = bgSettings.first,
            lowThreshold = bgSettings.second,
            baseTarget = baseBg.first,
            baseLow = baseBg.second
        )

        val isInitialLoad = _uiState.value.isLoading

        _uiState.update {
            it.copy(
                isLoading = false,
                activeTherapyStatus = activeTherapyStatus,
                scheduledTherapyAdjustment = scheduledAdjustment,
                glucoseUnit = unit,
                availableInsulinProfiles = profiles,
                availableAlertProfiles = alertProfiles,
                defaultBgBlocks = currentSettings.defaultBgBlocks,
                therapyAdjustmentPresets = presets
            )
        }
        if (isInitialLoad) {
            initDraftAdjustment()
        }
    }

    private fun formatRange(values: List<Double>, format: String): String {
        if (values.isEmpty()) return "-"
        val min = values.minOrNull() ?: 0.0
        val max = values.maxOrNull() ?: 0.0
        return if (min == max) {
            String.format(Locale.getDefault(), format, min)
        } else {
            val fMin = String.format(Locale.getDefault(), format, min)
            val fMax = String.format(Locale.getDefault(), format, max)
            "$fMin – $fMax"
        }
    }

    private fun formatIsfRange(values: List<Double>, unit: GlucoseUnit): String {
        if (values.isEmpty()) return "-"
        val min = values.minOrNull() ?: 0.0
        val max = values.maxOrNull() ?: 0.0

        fun formatVal(v: Double): String {
            return BgDelta.fromMgDl(v).toString(unit)
        }

        return if (min == max) {
            formatVal(min)
        } else {
            "${formatVal(min)} – ${formatVal(max)}"
        }
    }

    fun selectInsulinProfile(profile: InsulinProfile) {
        viewModelScope.launch {
            therapyManager.selectInsulinProfile(profile)
        }
    }

    val formStateHolder = TherapyAdjustmentFormStateHolder()

    private val _draftEndTime = MutableStateFlow<Timestamp?>(null)

    val draftAdjustment: StateFlow<TherapyAdjustmentUiState?> = combine(
        formStateHolder.formState,
        _draftEndTime
    ) { form, endTime ->
        TherapyAdjustmentUiState(
            percentage = form.percentage,
            targetBgOverride = form.targetBgOverride,
            lowThresholdOverride = form.lowThresholdOverride,
            alertProfileOverrideId = form.alertProfileOverrideId,
            alertProfileOverrideName = form.alertProfileOverrideName,
            adjustmentHint = form.adjustmentHint,
            adjustmentEndTime = endTime
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun initDraftAdjustment() {
        val active = _uiState.value.activeTherapyStatus.adjustment
        _draftEndTime.value = active.adjustmentEndTime
        formStateHolder.initFormState(
            TherapyAdjustmentFormState(
                percentage = active.percentage,
                targetBgOverride = active.targetBgOverride,
                lowThresholdOverride = active.lowThresholdOverride,
                alertProfileOverrideId = active.alertProfileOverrideId,
                alertProfileOverrideName = active.alertProfileOverrideName,
                adjustmentHint = active.adjustmentHint
            )
        )
    }

    fun setDraftValues(
        percentage: Int,
        targetBg: BgValue?,
        lowThreshold: BgValue?,
        alertProfileOverrideId: Long?,
        adjustmentHint: String? = null,
        adjustmentEndTime: Timestamp? = null
    ) {
        val alertProfiles = _uiState.value.availableAlertProfiles
        val alertProfileName = alertProfiles.find { it.id == alertProfileOverrideId }?.name
        formStateHolder.updateValues(
            percentage = percentage,
            targetBg = targetBg,
            lowThreshold = lowThreshold,
            alertProfileOverrideId = alertProfileOverrideId,
            alertProfileName = alertProfileName,
            hint = adjustmentHint
        )
        if (adjustmentEndTime != null) {
            _draftEndTime.value = adjustmentEndTime
        }
    }

    fun applyPreset(preset: TherapyAdjustment) {
        formStateHolder.applyPreset(preset)
    }

    fun setDraftEndTime(endTime: Timestamp?) {
        _draftEndTime.value = endTime
    }

    fun applyDraftAdjustment() {
        val form = formStateHolder.formState.value
        val endTime = _draftEndTime.value
        viewModelScope.launch {
            therapyManager.setTherapyAdjustment(
                percentage = form.percentage,
                targetBg = form.targetBgOverride,
                lowThreshold = form.lowThresholdOverride,
                alertProfileOverrideId = form.alertProfileOverrideId,
                adjustmentHint = form.adjustmentHint,
                adjustmentEndTime = endTime
            )
        }
    }

    fun resetDraft() {
        formStateHolder.reset()
        _draftEndTime.value = _uiState.value.activeTherapyStatus.adjustment.adjustmentEndTime
    }

    fun isDraftDirty(): Boolean {
        val active = _uiState.value.activeTherapyStatus.adjustment
        return formStateHolder.isDirty() || _draftEndTime.value != active.adjustmentEndTime
    }

    fun cancelTherapyAdjustment() {
        viewModelScope.launch {
            therapyManager.setTherapyAdjustment(
                percentage = 0,
                targetBg = null,
                lowThreshold = null,
                alertProfileOverrideId = null,
                adjustmentHint = null,
                adjustmentEndTime = null
            )
        }
    }

    fun setTherapyAdjustment(
        percentage: Int,
        targetBg: BgValue?,
        lowThreshold: BgValue?,
        alertProfileOverrideId: Long? = null,
        adjustmentHint: String? = null,
        adjustmentEndTime: Timestamp? = null
    ) {
        viewModelScope.launch {
            therapyManager.setTherapyAdjustment(
                percentage = percentage,
                targetBg = targetBg,
                lowThreshold = lowThreshold,
                alertProfileOverrideId = alertProfileOverrideId,
                adjustmentHint = adjustmentHint,
                adjustmentEndTime = adjustmentEndTime
            )
        }
    }

    companion object {
        class Factory(private val registry: SystemRegistry) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return CurrentTherapyViewModel(registry) as T
            }
        }
    }
}