package de.dh.daps.ui.screens.systemcontrol

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.cgm.GlucoseSourceStatus
import de.dh.daps.common.domain.model.data.BgReading
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.engine.ApsMode
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinConcentration
import de.dh.daps.common.domain.pump.ExpirationDate
import de.dh.daps.common.domain.pump.PumpReplaceableComponent
import de.dh.daps.common.ui.UiText
import de.dh.daps.core.aps.CoreIssue
import de.dh.daps.core.glucosesource.GlucoseSourceIssue
import de.dh.daps.core.orchestration.ApsIssue
import de.dh.daps.core.pump.PumpIssue
import de.dh.daps.ui.R
import de.dh.daps.ui.common.formatters.LocalGlucoseUnit
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.FramedCard
import de.dh.daps.ui.common.formatters.glucoseUnitLabel
import de.dh.daps.ui.common.icons.Icon_Warning
import de.dh.daps.ui.common.formatters.insulinValue
import de.dh.daps.ui.common.formatters.pluralStringResourceZero
import de.dh.daps.ui.common.formatters.relativeTime
import de.dh.daps.ui.common.formatters.shortDate
import de.dh.daps.ui.common.formatters.shortDateTime
import de.dh.daps.ui.common.formatters.smartTime
import de.dh.daps.ui.common.theme.AppTheme
import de.dh.daps.ui.common.theme.ExtendedTheme

@Composable
fun OverviewTabContent(
    modifier: Modifier = Modifier,
    uiState: OverviewTabUiState = OverviewTabUiState.Loading,
    onRefreshPumpStatus: () -> Unit = {},
    onNavigateToCoreDecisions: () -> Unit = {}
) {
    when (uiState) {
        is OverviewTabUiState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        is OverviewTabUiState.Content -> {
            Column(
                modifier = modifier
            ) {
                // Section Algorithm
                SectionHeader(title = stringResource(id = R.string.overview_section_aps_system))
                Spacer(modifier = Modifier.height(8.dp))

                ApsCard(
                    state = uiState.apsSystem,
                    onNavigateToCoreDecisions = onNavigateToCoreDecisions
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Section System
                SectionHeader(title = stringResource(id = R.string.overview_section_system))
                Spacer(modifier = Modifier.height(8.dp))

                AndroidSystemCard(state = uiState.androidSystem)

                Spacer(modifier = Modifier.height(16.dp))

                // Section Glucose Source
                SectionHeader(title = stringResource(id = R.string.overview_section_glucose_source))
                Spacer(modifier = Modifier.height(8.dp))

                OverviewGlucoseSourceCard(state = uiState.glucoseSource)

                Spacer(modifier = Modifier.height(16.dp))

                // Section Pump
                SectionHeader(title = stringResource(id = R.string.overview_section_pump))
                Spacer(modifier = Modifier.height(8.dp))

                OverviewPumpCard(
                    state = uiState.insulinPump,
                    onRefresh = onRefreshPumpStatus
                )
            }
        }
    }
}

@Composable
private fun ApsCard(
    state: OverviewApsSystemUiState,
    onNavigateToCoreDecisions: () -> Unit = {}
) {
    FramedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.overview_section_aps_system),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )

            when (state) {
                is OverviewApsSystemUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
                is OverviewApsSystemUiState.Content -> {
                    var showIssuesDialog by remember { mutableStateOf(false) }

                    ControlDetailRow(
                        label = stringResource(id = R.string.overview_status_label),
                        modifier = Modifier.clickable {
                            showIssuesDialog = true
                        }
                    ) {
                        StatusMetricText(metric = state.status)
                    }

                    if (showIssuesDialog) {
                        ApsIssuesDialog(
                            state = state,
                            onDismiss = { showIssuesDialog = false }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_aps_mode_label)) {
                                StatusMetricText(metric = state.mode)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_aps_last_calculation_label)) {
                                StatusMetricText(metric = state.lastCalculation)
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onNavigateToCoreDecisions,
                                modifier = Modifier.height(28.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.overview_aps_show_history_log),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApsIssuesDialog(
    state: OverviewApsSystemUiState.Content,
    onDismiss: () -> Unit
) {
    val isSuspended = state.mode.value == ApsMode.Suspend
    val displayIssues = state.unintendedIssues

    AppAlertDialog(
        onDismissRequest = onDismiss,
        titleText = stringResource(id = R.string.overview_aps_issues_dialog_title),
        content = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (isSuspended) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(id = R.string.overview_aps_info_suspended),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (displayIssues.isEmpty()) {
                    Text(
                        text = stringResource(id = R.string.overview_aps_no_issues),
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    displayIssues.forEach { issue ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icon_Warning,
                                contentDescription = null,
                                tint = ExtendedTheme.semanticColors.bad,
                                modifier = Modifier
                                    .size(20.dp)
                                    .padding(top = 2.dp)
                            )
                            Text(
                                text = formatApsIssue(issue),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        },
        confirmButtonText = stringResource(id = de.dh.daps.common.R.string.action_close),
        onConfirm = onDismiss,
        dismissButtonText = null
    )
}

@Composable
private fun formatApsIssue(issue: ApsIssue): String = when (issue) {
    is ApsIssue.StaleBG -> stringResource(id = R.string.aps_issue_stale_bg, issue.minutes)
    is ApsIssue.BluetoothDisabled -> stringResource(id = R.string.alarm_type_system_bluetooth_off_desc)
    is ApsIssue.Core -> when (val coreIssue = issue.issue) {
        is CoreIssue.NoRecentValues -> stringResource(id = R.string.core_issue_no_recent_values, coreIssue.minutes)
        is CoreIssue.NoisyValues -> stringResource(id = R.string.core_issue_noisy_values)
        is CoreIssue.InternalError -> stringResource(
            id = R.string.core_issue_internal_error,
            coreIssue.message ?: ""
        )
        is CoreIssue.TherapyLockBusy -> stringResource(
            id = R.string.core_issue_therapy_lock_busy,
            smartTime(coreIssue.since)
        )
        is CoreIssue.NoPumpConnection -> stringResource(id = R.string.core_issue_no_pump_connection)
        is CoreIssue.AlgorithmInactive -> stringResource(id = R.string.core_issue_algorithm_inactive, coreIssue.minutes)
    }
    is ApsIssue.Pump -> when (issue.issue) {
        is PumpIssue.NoPumpBound -> stringResource(id = R.string.pump_issue_no_pump_bound)
        is PumpIssue.ConnectionMissing -> stringResource(id = R.string.pump_issue_connection_missing)
        is PumpIssue.Inoperative -> stringResource(id = R.string.pump_issue_inoperative)
        is PumpIssue.Occlusion -> stringResource(id = R.string.pump_issue_occlusion)
        is PumpIssue.CommandFailed -> stringResource(id = R.string.pump_issue_command_failed)
        is PumpIssue.LowInsulin -> stringResource(id = R.string.pump_issue_low_insulin)
        is PumpIssue.LowBattery -> stringResource(id = R.string.pump_issue_low_battery)
        is PumpIssue.CatheterChangeWarn -> stringResource(id = R.string.pump_issue_catheter_change_warn)
        is PumpIssue.CatheterChangeExpired -> stringResource(id = R.string.pump_issue_catheter_change_expired)
        is PumpIssue.PatchChangeWarn -> stringResource(id = R.string.pump_issue_patch_change_warn)
        is PumpIssue.PatchChangeExpired -> stringResource(id = R.string.pump_issue_patch_change_expired)
        is PumpIssue.Expired -> stringResource(id = R.string.pump_issue_expired)
        is PumpIssue.Maintenance -> stringResource(id = R.string.pump_issue_maintenance)
        is PumpIssue.CoordinatorError -> stringResource(id = R.string.pump_issue_coordinator_error)
        is PumpIssue.StaleBluetoothBond -> stringResource(id = R.string.pump_issue_stale_bluetooth_bond)
        is PumpIssue.Other -> stringResource(id = R.string.pump_issue_other)
    }
    is ApsIssue.GlucoseSource -> when (val gsIssue = issue.issue) {
        is GlucoseSourceIssue.NoGlucoseSourceBound -> stringResource(id = R.string.glucose_source_issue_no_source_bound)
        is GlucoseSourceIssue.Expired -> stringResource(id = R.string.glucose_source_issue_expired)
        is GlucoseSourceIssue.SensorError -> stringResource(id = R.string.glucose_source_issue_sensor_error)
        is GlucoseSourceIssue.StaleBluetoothBond -> stringResource(id = R.string.glucose_source_issue_stale_bluetooth_bond)
        is GlucoseSourceIssue.Other -> gsIssue.message ?: stringResource(id = R.string.glucose_source_issue_other)
    }
    is ApsIssue.Other -> issue.message ?: stringResource(id = R.string.aps_issue_other)
}

@Composable
private fun AndroidSystemCard(
    state: OverviewAndroidSystemUiState
) {
    FramedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.overview_android_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )

            when (state) {
                is OverviewAndroidSystemUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
                is OverviewAndroidSystemUiState.Content -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_android_bluetooth_status)) {
                                StatusMetricText(metric = state.bluetoothStatus)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_android_phone_battery)) {
                                StatusMetricText(metric = state.phoneBattery)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_android_permissions)) {
                                StatusMetricText(
                                    metric = state.permissionsStatus,
                                    formatValue = { count ->
                                        pluralStringResourceZero(
                                            pluralsResId = R.plurals.overview_android_permissions_missing,
                                            zeroResId = R.string.overview_android_permissions_all_granted,
                                            quantity = count,
                                            count
                                        )
                                    }
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_android_daps_service)) {
                                StatusMetricText(metric = state.dapsServiceStatus)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewGlucoseSourceCard(
    state: OverviewGlucoseSourceUiState
) {
    FramedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            when (state) {
                is OverviewGlucoseSourceUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
                is OverviewGlucoseSourceUiState.NoneConfigured -> {
                    Text(
                        text = stringResource(id = R.string.overview_glucose_source_none_configured),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is OverviewGlucoseSourceUiState.Content -> {
                    Text(
                        text = state.sensorName.asString(),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_status_label)) {
                                StatusMetricText(metric = state.status)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_glucose_source_expiration_label)) {
                                StatusMetricText(
                                    metric = state.sensorExpiration,
                                    isDateTime = true
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_last_connection_label)) {
                                StatusMetricText(metric = state.lastConnection)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_glucose_source_last_reading_label)) {
                                StatusMetricText(metric = state.lastReading)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewPumpCard(
    state: OverviewPumpUiState,
    onRefresh: () -> Unit = {}
) {
    FramedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            when (state) {
                is OverviewPumpUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
                is OverviewPumpUiState.NoneConfigured -> {
                    Text(
                        text = stringResource(id = R.string.overview_pump_none_configured),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is OverviewPumpUiState.Content -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.pumpName.asString(),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onRefresh) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(id = R.string.overview_pump_cd_refresh_status),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_status_label)) {
                                StatusMetricText(metric = state.state)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            val label = when (state.nextExpirationType) {
                                PumpReplaceableComponent.PATCH -> stringResource(id = R.string.overview_pump_next_patch_change_label)
                                PumpReplaceableComponent.CATHETER -> stringResource(id = R.string.overview_pump_next_catheter_change_label)
                                null -> stringResource(id = R.string.overview_pump_next_expiration_label)
                            }
                            ControlDetailRow(label = label) {
                                StatusMetricText(
                                    metric = state.nextExpiration
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_pump_battery_label)) {
                                StatusMetricText(metric = state.battery)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_pump_reservoir_label)) {
                                val volumeMl = state.reservoir.value?.toMl(state.insulinConcentration)
                                val detailText = if (volumeMl != null) {
                                    stringResource(R.string.system_control_pump_reservoir_detail_format, volumeMl, state.insulinConcentration.uValue)
                                } else null
                                StatusMetricText(
                                    metric = state.reservoir,
                                    detailText = detailText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_last_connection_label)) {
                                StatusMetricText(metric = state.lastConnection)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ControlDetailRow(label = stringResource(id = R.string.overview_pump_last_insulin_label)) {
                                StatusMetricText(metric = state.lastInsulin)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> StatusMetricText(
    metric: StatusMetric<T>,
    modifier: Modifier = Modifier,
    isDateTime: Boolean = false,
    detailText: String? = null,
    formatValue: @Composable ((T) -> String)? = null
) {
    val glucoseUnit = LocalGlucoseUnit.current
    val expDate = metric.value as? ExpirationDate
    val timestamp = metric.value as? Timestamp ?: (expDate as? ExpirationDate.Hard)?.dateTime

    val isSet = metric.value != null && (timestamp == null || timestamp.isValid())

    val formattedValue = if (metric.value != null && formatValue != null) {
        formatValue(metric.value)
    } else {
        when (val v = metric.value) {
            is Boolean -> if (v) stringResource(id = R.string.label_active) else stringResource(id = R.string.label_inactive)
            is ApsSystemStatus -> when (v) {
                ApsSystemStatus.Active -> stringResource(id = R.string.label_active)
                ApsSystemStatus.Ready -> stringResource(id = R.string.label_ready)
                ApsSystemStatus.Calculating -> stringResource(id = R.string.label_calculating)
                ApsSystemStatus.Inactive -> stringResource(id = R.string.label_inactive)
                ApsSystemStatus.Suspended -> stringResource(id = R.string.overview_aps_status_suspended)
                is ApsSystemStatus.Issues -> pluralStringResourceZero(
                    pluralsResId = R.plurals.overview_aps_issues_count,
                    zeroResId = R.string.label_ready,
                    quantity = v.count,
                    v.count
                )
            }
            is ApsMode -> when (v) {
                ApsMode.AutoCorrection -> stringResource(R.string.aps_mode_auto_correction)
                ApsMode.Manual -> stringResource(R.string.aps_mode_manual)
                ApsMode.Suspend -> stringResource(R.string.aps_mode_suspend_short)
            }
            is OverviewPumpState -> when (v) {
                OverviewPumpState.ACTIVE -> stringResource(id = R.string.label_active)
                OverviewPumpState.SUSPENDED -> stringResource(id = R.string.overview_pump_state_suspended)
                OverviewPumpState.ERROR -> stringResource(id = R.string.overview_pump_state_error)
                OverviewPumpState.EXPIRED -> stringResource(id = R.string.overview_glucose_source_status_expired)
            }
            is GlucoseSourceStatus -> when (v) {
                GlucoseSourceStatus.Ok -> stringResource(id = R.string.overview_glucose_source_status_ok)
                GlucoseSourceStatus.Expired -> stringResource(id = R.string.overview_glucose_source_status_expired)
                GlucoseSourceStatus.Error -> stringResource(id = R.string.overview_glucose_source_status_error)
            }
            is Int -> "$v%"
            is InsulinAmount -> insulinValue(v)
            is BgReading -> "${v.value.toString(glucoseUnit)} ${glucoseUnitLabel(glucoseUnit)}"
            is Timestamp -> if (v.isValid()) {
                if (isDateTime) {
                    shortDateTime(v)
                } else {
                    smartTime(v)
                }
            } else stringResource(id = R.string.system_control_value_not_available)
            is ExpirationDate -> when (v) {
                is ExpirationDate.Hard -> shortDateTime(v.dateTime)
                is ExpirationDate.Approximate -> shortDate(v.date)
            }
            is String -> v
            null -> stringResource(id = R.string.system_control_value_not_available)
            else -> v.toString()
        }
    }
    val relativeTime = when (val v = metric.value) {
        is Timestamp -> if (v.isValid()) {
            val rel = relativeTime(v)
            if (rel.isNotEmpty()) "($rel)" else null
        } else null
        is ExpirationDate -> {
            val rel = relativeTime(v)
            if (rel.isNotEmpty()) "($rel)" else null
        }
        else -> null
    }

    StatusValueText(
        value = formattedValue,
        relativeTime = relativeTime,
        detailText = detailText,
        status = if (isSet) metric.status else null,
        modifier = modifier
    )
}

@Composable
private fun StatusValueText(
    value: String,
    modifier: Modifier = Modifier,
    relativeTime: String? = null,
    detailText: String? = null,
    status: ValueStatus? = null,
    reserveIconSpace: Boolean = true
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (status != null) {
                val (icon, tint) = when (status) {
                    ValueStatus.GOOD -> Icons.Default.Check to ExtendedTheme.semanticColors.good
                    ValueStatus.WARNING -> Icons.Default.Warning to ExtendedTheme.semanticColors.warning
                    ValueStatus.BAD -> Icons.Default.Error to ExtendedTheme.semanticColors.bad
                }
                Icon(
                    imageVector = icon,
                    contentDescription = status.name,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            } else if (reserveIconSpace) {
                Spacer(modifier = Modifier.size(16.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (relativeTime != null) {
            Text(
                text = relativeTime,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = if (status != null || reserveIconSpace) 20.dp else 0.dp)
            )
        }
        if (detailText != null) {
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = if (status != null || reserveIconSpace) 20.dp else 0.dp)
            )
        }
    }
}

internal fun sampleOverviewTabUiState(): OverviewTabUiState = OverviewTabUiState.Content(
    androidSystem = OverviewAndroidSystemUiState.Content(
        bluetoothStatus = StatusMetric(true, status = ValueStatus.GOOD),
        phoneBattery = StatusMetric(82, status = ValueStatus.GOOD),
        permissionsStatus = StatusMetric(0, status = ValueStatus.GOOD),
        dapsServiceStatus = StatusMetric(true, status = ValueStatus.GOOD)
    ),
    apsSystem = OverviewApsSystemUiState.Content(
        mode = StatusMetric(ApsMode.AutoCorrection, status = ValueStatus.GOOD),
        lastCalculation = StatusMetric(Timestamp(System.currentTimeMillis() - 120_000), status = ValueStatus.GOOD),
        issues = emptyList()
    ),
    glucoseSource = OverviewGlucoseSourceUiState.Content(
        sensorName = UiText.DynamicString("SimBody Virtueller Glukosesensor"),
        status = StatusMetric(GlucoseSourceStatus.Ok, status = ValueStatus.GOOD),
        lastConnection = StatusMetric(Timestamp(System.currentTimeMillis() - 60_000), status = ValueStatus.GOOD),
        lastReading = StatusMetric(Timestamp(System.currentTimeMillis() - 120_000), status = ValueStatus.GOOD),
        sensorExpiration = StatusMetric(Timestamp(System.currentTimeMillis() + 864_000_000), status = ValueStatus.GOOD)
    ),
    insulinPump = OverviewPumpUiState.Content(
        pumpName = UiText.DynamicString("SimBody Virtuelle Insulinpumpe"),
        state = StatusMetric(OverviewPumpState.ACTIVE, status = ValueStatus.GOOD),
        lastInsulin = StatusMetric(Timestamp(System.currentTimeMillis() - 600_000), status = ValueStatus.GOOD),
        battery = StatusMetric(85, status = ValueStatus.GOOD),
        reservoir = StatusMetric(InsulinAmount(140.0), status = ValueStatus.GOOD),
        lastConnection = StatusMetric(Timestamp(System.currentTimeMillis() - 60_000), status = ValueStatus.GOOD),
        nextExpiration = StatusMetric(
            value = ExpirationDate.Hard(Timestamp(System.currentTimeMillis() + 172_800_000)),
            status = ValueStatus.GOOD
        ),
        nextExpirationType = PumpReplaceableComponent.CATHETER,
        insulinConcentration = InsulinConcentration.U100
    )
)

internal fun sampleOverviewTabLoadingUiState(): OverviewTabUiState = OverviewTabUiState.Content(
    androidSystem = OverviewAndroidSystemUiState.Loading,
    apsSystem = OverviewApsSystemUiState.Loading,
    glucoseSource = OverviewGlucoseSourceUiState.Loading,
    insulinPump = OverviewPumpUiState.Loading
)

@Preview(showBackground = true, heightDp = 1200, name = "Overview Tab - Content Mode")
@Preview(showBackground = true, heightDp = 1200, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Overview Tab - Content Mode - Dark")
@Composable
fun OverviewTabPreview() {
    AppTheme {
        Surface {
            OverviewTabContent(
                uiState = sampleOverviewTabUiState(),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

internal fun sampleOverviewTabExpiredUiState(): OverviewTabUiState = OverviewTabUiState.Content(
    androidSystem = OverviewAndroidSystemUiState.Content(
        bluetoothStatus = StatusMetric(true, status = ValueStatus.GOOD),
        phoneBattery = StatusMetric(82, status = ValueStatus.GOOD),
        permissionsStatus = StatusMetric(0, status = ValueStatus.GOOD),
        dapsServiceStatus = StatusMetric(true, status = ValueStatus.GOOD)
    ),
    apsSystem = OverviewApsSystemUiState.Content(
        mode = StatusMetric(ApsMode.AutoCorrection, status = ValueStatus.WARNING),
        lastCalculation = StatusMetric(Timestamp(System.currentTimeMillis() - 120_000), status = ValueStatus.GOOD),
        issues = listOf(ApsIssue.StaleBG(15))
    ),
    glucoseSource = OverviewGlucoseSourceUiState.Content(
        sensorName = UiText.DynamicString("SimBody Virtueller Glukosesensor"),
        status = StatusMetric(GlucoseSourceStatus.Expired, status = ValueStatus.BAD),
        lastConnection = StatusMetric(Timestamp(System.currentTimeMillis() - 60_000), status = ValueStatus.GOOD),
        lastReading = StatusMetric(Timestamp(System.currentTimeMillis() - 900_000), status = ValueStatus.WARNING),
        sensorExpiration = StatusMetric(Timestamp(System.currentTimeMillis() - 7_200_000), status = ValueStatus.BAD)
    ),
    insulinPump = OverviewPumpUiState.Content(
        pumpName = UiText.DynamicString("SimBody Virtuelle Insulinpumpe"),
        state = StatusMetric(OverviewPumpState.EXPIRED, status = ValueStatus.BAD),
        lastInsulin = StatusMetric(Timestamp(System.currentTimeMillis() - 600_000), status = ValueStatus.GOOD),
        battery = StatusMetric(45, status = ValueStatus.GOOD),
        reservoir = StatusMetric(InsulinAmount(15.0), status = ValueStatus.WARNING),
        lastConnection = StatusMetric(Timestamp(System.currentTimeMillis() - 60_000), status = ValueStatus.GOOD),
        nextExpiration = StatusMetric(
            value = ExpirationDate.Hard(Timestamp(System.currentTimeMillis() - 7_200_000)),
            status = ValueStatus.BAD
        ),
        nextExpirationType = PumpReplaceableComponent.CATHETER,
        insulinConcentration = InsulinConcentration.U100
    )
)

@Preview(showBackground = true, heightDp = 1200, name = "Overview Tab - Expired Mode")
@Preview(showBackground = true, heightDp = 1200, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Overview Tab - Expired Mode - Dark")
@Composable
fun OverviewTabExpiredPreview() {
    AppTheme {
        Surface {
            OverviewTabContent(
                uiState = sampleOverviewTabExpiredUiState(),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 300, name = "Overview Tab - Loading Mode")
@Preview(showBackground = true, heightDp = 300, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Overview Tab - Loading Mode - Dark")
@Composable
fun OverviewTabLoadingPreview() {
    AppTheme {
        Surface {
            OverviewTabContent(
                uiState = OverviewTabUiState.Loading,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 750, name = "Overview Tab - Cards Loading Mode")
@Composable
fun OverviewTabCardsLoadingPreview() {
    AppTheme {
        Surface {
            OverviewTabContent(
                uiState = sampleOverviewTabLoadingUiState(),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

internal fun sampleOverviewTabNotConfiguredUiState(): OverviewTabUiState = OverviewTabUiState.Content(
    androidSystem = OverviewAndroidSystemUiState.Content(
        bluetoothStatus = StatusMetric(true, status = ValueStatus.GOOD),
        phoneBattery = StatusMetric(82, status = ValueStatus.GOOD),
        permissionsStatus = StatusMetric(0, status = ValueStatus.GOOD),
        dapsServiceStatus = StatusMetric(true, status = ValueStatus.GOOD)
    ),
    apsSystem = OverviewApsSystemUiState.Content(
        mode = StatusMetric(ApsMode.AutoCorrection, status = ValueStatus.GOOD),
        lastCalculation = StatusMetric(Timestamp(System.currentTimeMillis() - 120_000), status = ValueStatus.GOOD),
        issues = emptyList()
    ),
    glucoseSource = OverviewGlucoseSourceUiState.NoneConfigured,
    insulinPump = OverviewPumpUiState.NoneConfigured
)

@Preview(showBackground = true, heightDp = 800, name = "Overview Tab - Not Configured Mode")
@Preview(showBackground = true, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Overview Tab - Not Configured Mode - Dark")
@Composable
fun OverviewTabNotConfiguredPreview() {
    AppTheme {
        Surface {
            OverviewTabContent(
                uiState = sampleOverviewTabNotConfiguredUiState(),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}