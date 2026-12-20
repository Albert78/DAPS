package de.dh.daps.ui.screens.therapy

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.alarm.AlertProfile
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.ScheduledTherapyAdjustment
import de.dh.daps.common.domain.model.therapy.TherapyAdjustment
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.theme.AppPreview
import java.text.SimpleDateFormat
import java.util.Locale
import de.dh.daps.common.R as CommonR

@Composable
fun TherapyAdjustmentScreen(
    viewModel: CurrentTherapyViewModel,
    onNavigateUp: () -> Unit,
    onNavigateToScheduledTherapyAdjustment: (() -> Unit)? = null
) {
    LaunchedEffect(Unit) {
        viewModel.initDraftAdjustment()
    }

    val uiState by viewModel.uiState.collectAsState()
    val activeTherapyStatus = uiState.activeTherapyStatus
    val draftAdjustment by viewModel.draftAdjustment.collectAsState()

    val currentDraft = draftAdjustment ?: activeTherapyStatus.adjustment
    val isDirty = viewModel.isDraftDirty()

    val formState = TherapyAdjustmentFormState(
        percentage = currentDraft.percentage,
        targetBgOverride = currentDraft.targetBgOverride,
        lowThresholdOverride = currentDraft.lowThresholdOverride,
        alertProfileOverrideId = currentDraft.alertProfileOverrideId,
        alertProfileOverrideName = currentDraft.alertProfileOverrideName,
        adjustmentHint = currentDraft.adjustmentHint
    )

    TherapyAdjustmentContent(
        formState = formState,
        adjustmentEndTime = currentDraft.adjustmentEndTime,
        hasActiveAdjustment = activeTherapyStatus.adjustment.isAdjustmentActive,
        scheduledAdjustment = uiState.scheduledTherapyAdjustment,
        onScheduledAdjustmentClick = onNavigateToScheduledTherapyAdjustment,
        baseTarget = activeTherapyStatus.baseTarget,
        baseLow = activeTherapyStatus.baseLow,
        isDirty = isDirty,
        onValuesChange = { p, t, l, a, h ->
            viewModel.setDraftValues(p, t, l, a, h)
        },
        onEndTimeChange = { endTime ->
            viewModel.setDraftEndTime(endTime)
        },
        availableAlarmProfiles = uiState.availableAlertProfiles,
        presets = uiState.therapyAdjustmentPresets,
        onPresetApplied = { preset ->
            viewModel.applyPreset(preset)
        },
        onApplyClicked = {
            viewModel.applyDraftAdjustment()
            onNavigateUp()
        },
        onDiscardClicked = {
            viewModel.resetDraft()
            onNavigateUp()
        },
        onDeleteClicked = {
            viewModel.cancelTherapyAdjustment()
            onNavigateUp()
        },
        onNavigateUp = onNavigateUp
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TherapyAdjustmentContent(
    formState: TherapyAdjustmentFormState,
    adjustmentEndTime: Timestamp?,
    hasActiveAdjustment: Boolean = false,
    scheduledAdjustment: ScheduledTherapyAdjustment? = null,
    onScheduledAdjustmentClick: (() -> Unit)? = null,
    baseTarget: BgValue,
    baseLow: BgValue,
    isDirty: Boolean,
    onValuesChange: (percentage: Int, targetBg: BgValue?, lowThreshold: BgValue?, alarmProfileId: Long?, adjustmentHint: String?) -> Unit,
    onEndTimeChange: (Timestamp?) -> Unit,
    onPresetApplied: (TherapyAdjustment) -> Unit,
    onApplyClicked: () -> Unit,
    onDiscardClicked: () -> Unit,
    onDeleteClicked: () -> Unit = {},
    onNavigateUp: () -> Unit,
    availableAlarmProfiles: List<AlertProfile> = emptyList(),
    presets: List<TherapyAdjustment> = emptyList()
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDurationDialog by remember { mutableStateOf(false) }

    val isAdjustmentActive = remember(formState) {
        formState.isAdjustmentActive
    }

    fun handleBack() {
        if (isDirty) {
            showDiscardDialog = true
        } else {
            onNavigateUp()
        }
    }

    BackHandler(onBack = ::handleBack)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumTopAppBar(
                title = screenTitle(stringResource(id = R.string.therapy_adjustment_title)),
                navigationIcon = {
                    IconButton(onClick = ::handleBack) {
                        Icon(
                            imageVector = if (isDirty) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isDirty) stringResource(id = R.string.therapy_adjustment_discard_dialog_title) else stringResource(id = CommonR.string.cd_navigate_up)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onDeleteClicked,
                        enabled = isAdjustmentActive
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(id = CommonR.string.cd_delete)
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            val focusManager = LocalFocusManager.current
            val scrollState = rememberScrollState()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .contentScrollIndicator(scrollState)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            focusManager.clearFocus()
                        }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (hasActiveAdjustment) {
                        val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                        val activeHintText = when {
                            isDirty && adjustmentEndTime != null -> stringResource(R.string.therapy_adjustment_active_until_edited_format, timeFormat.format(adjustmentEndTime.ms))
                            isDirty -> stringResource(R.string.therapy_adjustment_active_now_edited)
                            adjustmentEndTime != null -> stringResource(R.string.therapy_adjustment_active_until_format, timeFormat.format(adjustmentEndTime.ms))
                            else -> stringResource(R.string.therapy_adjustment_active_now)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = activeHintText,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (scheduledAdjustment != null) {
                        val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                        val startTimeStr = timeFormat.format(scheduledAdjustment.startTime.ms)
                        val endTimeStr = timeFormat.format(scheduledAdjustment.endTime.ms)

                        val detailsStr = when {
                            !scheduledAdjustment.adjustmentHint.isNullOrBlank() && scheduledAdjustment.percentage != 0 ->
                                "${scheduledAdjustment.adjustmentHint} (${if (scheduledAdjustment.percentage > 0) "+${scheduledAdjustment.percentage}%" else "${scheduledAdjustment.percentage}%"})"
                            !scheduledAdjustment.adjustmentHint.isNullOrBlank() ->
                                scheduledAdjustment.adjustmentHint
                            scheduledAdjustment.percentage != 0 ->
                                if (scheduledAdjustment.percentage > 0) "+${scheduledAdjustment.percentage}%" else "${scheduledAdjustment.percentage}%"
                            else -> null
                        }

                        val scheduledText = if (detailsStr != null) {
                            stringResource(R.string.therapy_adjustment_scheduled_banner_format, startTimeStr, endTimeStr, detailsStr)
                        } else {
                            stringResource(R.string.therapy_adjustment_scheduled_banner_simple_format, startTimeStr, endTimeStr)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (onScheduledAdjustmentClick != null) {
                                        Modifier.clickable { onScheduledAdjustmentClick() }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = scheduledText,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Reusable Inner Form Section
                    TherapyAdjustmentInnerForm(
                        formState = formState,
                        baseTarget = baseTarget,
                        baseLow = baseLow,
                        availableAlarmProfiles = availableAlarmProfiles,
                        onValuesChange = onValuesChange
                    )

                    if (presets.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        TherapyAdjustmentPresetsSection(
                            presets = presets,
                            onPresetApplied = onPresetApplied
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                HorizontalDivider()

                // Action Buttons for Current Therapy Settings
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            onEndTimeChange(null)
                            onApplyClicked()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.therapy_adjustment_unlimited),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { showDurationDialog = true }
                    ) {
                        Text(
                            text = stringResource(R.string.therapy_adjustment_duration),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        AppAlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            titleText = stringResource(R.string.therapy_adjustment_discard_dialog_title),
            confirmButtonText = stringResource(R.string.discard_confirm_button),
            onConfirm = {
                showDiscardDialog = false
                onDiscardClicked()
            },
            dismissButtonText = stringResource(R.string.discard_dismiss_button),
            content = {
                Text(text = stringResource(R.string.therapy_adjustment_discard_dialog_message))
            }
        )
    }

    if (showDurationDialog) {
        TherapyAdjustmentDurationDialog(
            initialEndTime = adjustmentEndTime,
            onEndTimeSelected = { newEndTime ->
                onEndTimeChange(newEndTime)
                showDurationDialog = false
                onApplyClicked()
            },
            onDismiss = { showDurationDialog = false }
        )
    }
}

@Preview(showBackground = true, name = "Light Mode", heightDp = 950)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Mode", heightDp = 950)
@Composable
private fun TherapyAdjustmentPreviewValues() {
    AppPreview {
        TherapyAdjustmentContent(
            formState = TherapyAdjustmentFormState(
                percentage = -10,
                targetBgOverride = BgValue.fromMgDl(120),
                lowThresholdOverride = BgValue.fromMgDl(80)
            ),
            adjustmentEndTime = Timestamp(System.currentTimeMillis() + 3600_000),
            hasActiveAdjustment = true,
            scheduledAdjustment = ScheduledTherapyAdjustment(
                startTime = Timestamp(System.currentTimeMillis() + 7200_000),
                endTime = Timestamp(System.currentTimeMillis() + 14400_000),
                percentage = -20,
                adjustmentHint = "Sport"
            ),
            baseTarget = BgValue.fromMgDl(100),
            baseLow = BgValue.fromMgDl(70),
            isDirty = false,
            onValuesChange = { _, _, _, _, _ -> },
            onEndTimeChange = {},
            onPresetApplied = {},
            onApplyClicked = {},
            onDiscardClicked = {},
            onNavigateUp = {},
            presets = listOf(
                TherapyAdjustment(name = "Fahrrad fahren", percentage = -30, targetBgMgDl = 150, lowThresholdMgDl = 100),
                TherapyAdjustment(name = "Stress", percentage = 20, targetBgMgDl = 115, lowThresholdMgDl = 75)
            )
        )
    }
}