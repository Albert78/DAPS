package de.dh.daps.ui.screens.reminders

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.reminder.Reminder
import de.dh.daps.common.domain.model.reminder.ReminderType
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.FramedCard
import de.dh.daps.ui.common.composables.NormalTextButton
import de.dh.daps.ui.common.composables.ScreenTitle
import de.dh.daps.ui.common.icons.Icon_Cgm_Sensor
import de.dh.daps.ui.common.icons.Icon_Check_Yes
import de.dh.daps.ui.common.icons.Icon_Delete
import de.dh.daps.ui.common.icons.Icon_Meal
import de.dh.daps.ui.common.icons.Icon_Plugin
import de.dh.daps.ui.common.icons.Icon_Pump_Device
import de.dh.daps.ui.common.icons.Icon_Reminders
import de.dh.daps.ui.common.icons.Icon_Screen_Back
import de.dh.daps.ui.common.formatters.relativeTimeUntil
import de.dh.daps.ui.common.formatters.shortDateTime
import de.dh.daps.ui.common.theme.AppPreview
import kotlinx.coroutines.launch
import de.dh.daps.common.R as CommonR

@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel,
    onNavigateUp: () -> Unit,
    onNavigateToPastReminders: () -> Unit,
    onAddReminder: () -> Unit,
    onEditReminder: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    RemindersContent(
        uiState = uiState,
        onSnooze = { id, minutes -> viewModel.snoozeReminder(id, minutes) },
        onDismiss = { id -> viewModel.dismissReminder(id) },
        onDelete = { id -> viewModel.deleteReminder(id) },
        onUndo = { viewModel.restoreLastRemovedReminder() },
        onNavigateUp = onNavigateUp,
        onNavigateToPastReminders = onNavigateToPastReminders,
        onAddReminder = onAddReminder,
        onEditReminder = onEditReminder
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersContent(
    uiState: RemindersUiState,
    onSnooze: (Long, Int) -> Unit,
    onDismiss: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onUndo: () -> Unit,
    onNavigateUp: () -> Unit,
    onNavigateToPastReminders: () -> Unit,
    onAddReminder: () -> Unit,
    onEditReminder: (Long) -> Unit
) {
    var reminderToDelete by remember { mutableStateOf<Reminder?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val actionUndoLabel = stringResource(CommonR.string.action_undo)
    val snackbarDismissedText = stringResource(R.string.reminders_snackbar_dismissed)

    val showUndoSnackbar: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionUndoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndo()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { ScreenTitle(text = stringResource(R.string.reminders_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icon_Screen_Back,
                            contentDescription = stringResource(CommonR.string.cd_navigate_up)
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(CommonR.string.cd_more_options)
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.reminders_menu_past_reminders)) },
                                onClick = {
                                    showMenu = false
                                    onNavigateToPastReminders()
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddReminder,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.cd_add_reminder)
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.activeReminders.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icon_Reminders,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.reminders_empty_state_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.reminders_empty_state_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = uiState.activeReminders,
                        key = { it.id }
                    ) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            onEdit = { onEditReminder(reminder.id) },
                            onSnooze = { minutes -> onSnooze(reminder.id, minutes) },
                            onDismiss = {
                                onDismiss(reminder.id)
                                showUndoSnackbar(snackbarDismissedText)
                            },
                            onDelete = { reminderToDelete = reminder }
                        )
                    }
                }
            }
        }
    }

    reminderToDelete?.let { reminder ->
        val titleText = reminder.title.ifBlank { stringResource(CommonR.string.notification_reminder_title) }
        AppAlertDialog(
            onDismissRequest = { reminderToDelete = null },
            titleText = stringResource(R.string.delete_reminder_title),
            content = {
                Text(text = stringResource(R.string.delete_reminder_message, titleText))
            },
            confirmButton = {
                NormalTextButton(
                    onClick = {
                        onDelete(reminder.id)
                        reminderToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(text = stringResource(CommonR.string.action_delete))
                }
            },
            dismissButton = {
                NormalTextButton(onClick = { reminderToDelete = null }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun ReminderCard(
    reminder: Reminder,
    onEdit: () -> Unit,
    onSnooze: (Int) -> Unit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val icon = when (reminder.type) {
        ReminderType.MEAL -> Icon_Meal
        ReminderType.PLUGIN -> Icon_Plugin
        ReminderType.PUMP -> Icon_Pump_Device
        ReminderType.CGM -> Icon_Cgm_Sensor
        ReminderType.CUSTOM -> Icon_Reminders
    }

    val titleText = reminder.title.ifBlank { stringResource(CommonR.string.notification_reminder_title) }
    val formattedTime = shortDateTime(reminder.reminderTimestamp)
    val relativeTime = relativeTimeUntil(reminder.reminderTimestamp)

    FramedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "($relativeTime)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icon_Delete,
                        contentDescription = stringResource(R.string.cd_reminders_action_delete),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                    )
                }
            }

            if (reminder.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = reminder.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = { onSnooze(15) },
                        label = { Text(stringResource(R.string.reminders_snooze_15m)) }
                    )
                    AssistChip(
                        onClick = { onSnooze(30) },
                        label = { Text(stringResource(R.string.reminders_snooze_30m)) }
                    )
                    AssistChip(
                        onClick = { onSnooze(60) },
                        label = { Text(stringResource(R.string.reminders_snooze_1h)) }
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icon_Check_Yes,
                        contentDescription = stringResource(R.string.cd_reminders_action_dismiss),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Empty State - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Empty State - Dark")
@Composable
fun RemindersEmptyPreview() {
    AppPreview {
        RemindersContent(
            uiState = RemindersUiState(activeReminders = emptyList()),
            onSnooze = { _, _ -> },
            onDismiss = {},
            onDelete = {},
            onUndo = {},
            onNavigateUp = {},
            onNavigateToPastReminders = {},
            onAddReminder = {},
            onEditReminder = {}
        )
    }
}

@Preview(showBackground = true, name = "With Reminders - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "With Reminders - Dark")
@Composable
fun RemindersWithDataPreview() {
    val sampleReminders = listOf(
        Reminder(
            id = 1,
            type = ReminderType.MEAL,
            title = "Nahrungserinnerung",
            description = "Mahlzeit mit 45g Kohlenhydraten",
            reminderTimestamp = Timestamp.now().plusMinutes(15)
        ),
        Reminder(
            id = 2,
            type = ReminderType.PUMP,
            title = "Pod-Wechsel fällig",
            description = "Reservoir fast leer. Bitte Pod tauschen.",
            reminderTimestamp = Timestamp.now().plusMinutes(45)
        ),
        Reminder(
            id = 3,
            type = ReminderType.CGM,
            title = "Sensor-Wechsel fällig",
            description = "Glukosesensor läuft in 1 Stunde ab.",
            reminderTimestamp = Timestamp.now().plusHours(2)
        )
    )

    AppPreview {
        RemindersContent(
            uiState = RemindersUiState(activeReminders = sampleReminders),
            onSnooze = { _, _ -> },
            onDismiss = {},
            onDelete = {},
            onUndo = {},
            onNavigateUp = {},
            onNavigateToPastReminders = {},
            onAddReminder = {},
            onEditReminder = {}
        )
    }
}