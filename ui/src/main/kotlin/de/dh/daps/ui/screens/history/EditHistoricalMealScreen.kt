package de.dh.daps.ui.screens.history

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import de.dh.daps.common.HISTORICAL_MEAL_MAX_PAST_MINUTES
import de.dh.daps.common.MEAL_ADD_THRESHOLD_HOURS
import de.dh.daps.common.MEAL_EDIT_THRESHOLD_HOURS
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.common.domain.model.therapy.getDefaultMealTypes
import de.dh.daps.core.therapy.TherapyManager
import de.dh.daps.core.therapy.TreatmentLock
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AbsoluteTimeStepper
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.CarbsValueStepper
import de.dh.daps.ui.common.composables.FoodTypeSelector
import de.dh.daps.ui.common.composables.FramedCard
import de.dh.daps.ui.common.composables.ImageCaptionWithSwitch
import de.dh.daps.ui.common.composables.NormalTextButton
import de.dh.daps.ui.common.composables.RoundOutlinedButton
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.formatters.insulinValue
import de.dh.daps.ui.common.formatters.shortDate
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.treatmentlock.TreatmentLockScreen
import de.dh.daps.ui.common.treatmentlock.TreatmentLockViewModel
import de.dh.daps.ui.controls.meal.BolusPlanEditorDialog
import de.dh.daps.ui.controls.meal.PlannedBolusUiModel
import de.dh.daps.common.R as CommonR

private data class InitialMealValues(
    val carbsGrams: Double,
    val timestamp: Timestamp,
    val mealType: MealType?,
    val pendingDeferredBoluses: List<PlannedBolusUiModel>,
    val isMealReminderEnabled: Boolean
)

@Composable
fun EditHistoricalMealScreen(
    viewModel: EditHistoricalMealViewModel,
    onNavigateUp: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    EditHistoricalMealContent(
        uiState = uiState,
        therapyManager = viewModel.therapyManager,
        onSaveDeferredBoluses = { lock, onDone ->
            viewModel.saveDeferredBoluses(lock, onDone)
        },
        onNavigateUp = onNavigateUp,
        onDelete = { viewModel.deleteMeal(onNavigateUp) },
        onCarbsChange = { viewModel.onCarbsChange(it) },
        onTimestampChange = { viewModel.onTimestampChange(it) },
        onMealTypeChange = { viewModel.onMealTypeChange(it) },
        onToggleMealReminder = { viewModel.onToggleMealReminder() },
        onOpenBolusPlanSheet = { viewModel.onOpenBolusPlanSheet() },
        onCloseBolusPlanSheet = { viewModel.onCloseBolusPlanSheet() },
        onAddDeferredBolus = { viewModel.onAddDeferredBolus() },
        onUpdateDeferredBolusTime = { index, time -> viewModel.onUpdateDeferredBolusTime(index, time) },
        onUpdateDeferredBolusAmount = { index, amount -> viewModel.onUpdateDeferredBolusAmount(index, amount) },
        onRemoveDeferredBolus = { index -> viewModel.onRemoveDeferredBolus(index) },
        onSave = { viewModel.saveChanges(onNavigateUp) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditHistoricalMealContent(
    uiState: EditHistoricalMealUiState,
    therapyManager: TherapyManager? = null,
    onSaveDeferredBoluses: (TreatmentLock, () -> Unit) -> Unit = { _, onDone -> onDone() },
    onNavigateUp: () -> Unit,
    onDelete: () -> Unit,
    onCarbsChange: (Double) -> Unit,
    onTimestampChange: (Timestamp) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onToggleMealReminder: () -> Unit,
    onOpenBolusPlanSheet: () -> Unit,
    onCloseBolusPlanSheet: () -> Unit,
    onAddDeferredBolus: () -> Unit,
    onUpdateDeferredBolusTime: (Int, Timestamp) -> Unit,
    onUpdateDeferredBolusAmount: (Int, InsulinAmount) -> Unit,
    onRemoveDeferredBolus: (Int) -> Unit,
    onSave: () -> Unit
) {
    var showDiscardConfirmation by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    val initialValues = remember(uiState.isLoading) {
        if (!uiState.isLoading) {
            InitialMealValues(
                carbsGrams = uiState.editedCarbsGrams,
                timestamp = uiState.editedTimestamp,
                mealType = uiState.editedMealType,
                pendingDeferredBoluses = uiState.pendingDeferredBoluses,
                isMealReminderEnabled = uiState.isMealReminderEnabled
            )
        } else null
    }

    val hasChanges = remember(
        uiState.editedCarbsGrams,
        uiState.editedTimestamp,
        uiState.editedMealType,
        uiState.pendingDeferredBoluses,
        uiState.isMealReminderEnabled,
        initialValues,
        uiState.isAddMode
    ) {
        if (initialValues == null) false
        else if (uiState.isAddMode) {
            uiState.editedCarbsGrams > 0.0 ||
                    uiState.editedMealType != null ||
                    uiState.pendingDeferredBoluses.isNotEmpty() ||
                    uiState.isMealReminderEnabled ||
                    uiState.editedTimestamp != initialValues.timestamp
        } else {
            uiState.editedCarbsGrams != initialValues.carbsGrams ||
                    uiState.editedTimestamp != initialValues.timestamp ||
                    uiState.editedMealType != initialValues.mealType ||
                    uiState.pendingDeferredBoluses != initialValues.pendingDeferredBoluses ||
                    uiState.isMealReminderEnabled != initialValues.isMealReminderEnabled
        }
    }

    fun handleBack() {
        if (hasChanges) {
            showDiscardConfirmation = true
        } else {
            onNavigateUp()
        }
    }

    BackHandler(onBack = ::handleBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (uiState.isAddMode) R.string.edit_historical_meal_add_screen_title
                            else R.string.edit_historical_meal_edit_screen_title
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = ::handleBack) {
                        Icon(
                            imageVector = if (hasChanges) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(
                                id = if (hasChanges) CommonR.string.cd_cancel
                                else CommonR.string.cd_navigate_up
                            )
                        )
                    }
                },
                actions = {
                    if (!uiState.isAddMode) {
                        IconButton(onClick = { showDeleteConfirmation = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(id = CommonR.string.cd_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(onClick = onSave, enabled = uiState.isFormValid && !uiState.isSaving) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = stringResource(id = CommonR.string.action_save)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .contentScrollIndicator(scrollState)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.isLoading) {
                // Show nothing or a skeleton
            } else if (!uiState.isAddMode && uiState.meal == null) {
                Text(text = stringResource(R.string.meal_not_found))
            } else {
                FramedCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.edit_historical_meal_info_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val now = remember { Timestamp.now() }
                val thresholdMinutes = if (uiState.isAddMode) MEAL_ADD_THRESHOLD_HOURS * 60 else MEAL_EDIT_THRESHOLD_HOURS * 60
                val minTime = remember(uiState.isAddMode, uiState.editedTimestamp) {
                    val minThreshold = now - Minutes(thresholdMinutes.toShort())
                    if (uiState.editedTimestamp < minThreshold) uiState.editedTimestamp else minThreshold
                }
                val maxTime = remember { now - Minutes(HISTORICAL_MEAL_MAX_PAST_MINUTES.toShort()) }

                EditMealCard(
                    carbsGrams = uiState.editedCarbsGrams,
                    timestamp = uiState.editedTimestamp,
                    mealType = uiState.editedMealType,
                    mealTypes = uiState.mealTypes,
                    pendingDeferredBoluses = uiState.pendingDeferredBoluses,
                    administeredInsulinAmount = uiState.administeredInsulinAmount,
                    isMealReminderEnabled = uiState.isMealReminderEnabled,
                    isMealReminderAllowed = uiState.isMealReminderAllowed,
                    minTime = minTime,
                    maxTime = maxTime,
                    onCarbsChange = onCarbsChange,
                    onTimestampChange = onTimestampChange,
                    onMealTypeChange = onMealTypeChange,
                    onToggleMealReminder = onToggleMealReminder,
                    onOpenBolusPlanSheet = onOpenBolusPlanSheet
                )
            }
        }

        if (uiState.isBolusPlanSheetOpen) {
            val initialSheetBoluses = remember(uiState.isBolusPlanSheetOpen) {
                uiState.pendingDeferredBoluses
            }
            val hasBolusChanges = uiState.pendingDeferredBoluses != initialSheetBoluses
            val confirmButtonText = stringResource(
                id = if (hasBolusChanges) CommonR.string.action_save else R.string.bolus_plan_editor_done
            )

            val dialogTitle = stringResource(
                if (uiState.administeredInsulinAmount > InsulinAmount.ZERO || !uiState.isAddMode) {
                    R.string.bolus_plan_editor_title_pending
                } else {
                    R.string.bolus_plan_editor_title_planning
                }
            )

            if (therapyManager != null) {
                val lockViewModel: TreatmentLockViewModel = viewModel(
                    key = "EditHistoricalMealBolusPlanLockViewModel",
                    factory = TreatmentLockViewModel.Companion.Factory(
                        tag = "EditHistoricalMealBolusPlan",
                        therapyManager = therapyManager
                    )
                )

                // For the lifecycle management of the treatment lock, see also comments in
                // MainFeatureNavGraph for MealCorrectionBolusRoute
                LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
                    lockViewModel.releaseLock()
                    onCloseBolusPlanSheet()
                }

                DisposableEffect(Unit) {
                    onDispose {
                        lockViewModel.releaseLock()
                    }
                }

                TreatmentLockScreen(
                    viewModel = lockViewModel,
                    title = dialogTitle,
                    onNavigateUp = onCloseBolusPlanSheet
                ) { treatmentLock ->
                    BolusPlanEditorDialog(
                        title = dialogTitle,
                        administeredInsulinAmount = uiState.administeredInsulinAmount,
                        plannedBoluses = uiState.pendingDeferredBoluses,
                        baseTime = uiState.editedTimestamp,
                        confirmButtonText = confirmButtonText,
                        onUpdateBolusTime = onUpdateDeferredBolusTime,
                        onUpdateBolusAmount = onUpdateDeferredBolusAmount,
                        onAddDeferredBolus = onAddDeferredBolus,
                        onRemoveDeferredBolus = onRemoveDeferredBolus,
                        onDismissRequest = onCloseBolusPlanSheet,
                        onConfirm = {
                            onSaveDeferredBoluses(treatmentLock) {
                                onCloseBolusPlanSheet()
                            }
                        }
                    )
                }
            } else {
                BolusPlanEditorDialog(
                    title = dialogTitle,
                    administeredInsulinAmount = uiState.administeredInsulinAmount,
                    plannedBoluses = uiState.pendingDeferredBoluses,
                    baseTime = uiState.editedTimestamp,
                    confirmButtonText = confirmButtonText,
                    onUpdateBolusTime = onUpdateDeferredBolusTime,
                    onUpdateBolusAmount = onUpdateDeferredBolusAmount,
                    onAddDeferredBolus = onAddDeferredBolus,
                    onRemoveDeferredBolus = onRemoveDeferredBolus,
                    onDismissRequest = onCloseBolusPlanSheet,
                    onConfirm = onCloseBolusPlanSheet
                )
            }
        }
    }

    if (showDiscardConfirmation) {
        AppAlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            titleText = stringResource(id = R.string.edit_historical_meal_discard_title),
            content = { Text(stringResource(id = R.string.edit_historical_meal_discard_message)) },
            confirmButton = {
                NormalTextButton(
                    onClick = {
                        showDiscardConfirmation = false
                        onSave()
                    },
                    enabled = uiState.isFormValid && !uiState.isSaving
                ) {
                    Text(stringResource(id = CommonR.string.action_save))
                }
            },
            dismissButton = {
                NormalTextButton(onClick = {
                    showDiscardConfirmation = false
                    onNavigateUp()
                }) {
                    Text(stringResource(id = R.string.discard_confirm_button))
                }
            }
        )
    }

    if (showDeleteConfirmation) {
        AppAlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            titleText = stringResource(id = R.string.delete_meal_title),
            confirmButtonText = stringResource(id = CommonR.string.action_delete),
            onConfirm = {
                showDeleteConfirmation = false
                onDelete()
            },
            dismissButtonText = stringResource(id = android.R.string.cancel),
            content = { Text(stringResource(id = R.string.delete_meal_message)) }
        )
    }
}

@Composable
fun EditMealCard(
    carbsGrams: Double,
    timestamp: Timestamp,
    mealType: MealType?,
    mealTypes: List<MealType>,
    pendingDeferredBoluses: List<PlannedBolusUiModel>,
    administeredInsulinAmount: InsulinAmount = InsulinAmount.ZERO,
    isMealReminderEnabled: Boolean = false,
    isMealReminderAllowed: Boolean = false,
    minTime: Timestamp? = null,
    maxTime: Timestamp? = null,
    onCarbsChange: (Double) -> Unit,
    onTimestampChange: (Timestamp) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onToggleMealReminder: () -> Unit = {},
    onOpenBolusPlanSheet: () -> Unit
) {
    FramedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.edit_historical_meal_meal_time_label),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = shortDate(timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))

                AbsoluteTimeStepper(
                    currentTime = timestamp,
                    onTimeChange = onTimestampChange,
                    minTime = minTime,
                    maxTime = maxTime,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.edit_historical_meal_carbs_label),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                CarbsValueStepper(
                    carbsGrams = carbsGrams,
                    onValueChange = onCarbsChange
                )
            }

            FoodTypeSelector(
                mealTypes = mealTypes,
                selectedType = mealType,
                onTypeSelected = onMealTypeChange,
                isMandatory = true
            )

            ImageCaptionWithSwitch(
                imageVector = Icons.Default.Notifications,
                text = stringResource(R.string.meal_correction_bolus_reminder_label),
                checked = isMealReminderEnabled,
                onCheckedChange = { onToggleMealReminder() },
                enabled = isMealReminderAllowed,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f))

            if (administeredInsulinAmount > InsulinAmount.ZERO) {
                FramedCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        if (pendingDeferredBoluses.isEmpty()) {
                            Text(
                                text = stringResource(R.string.x_ie_insulin_administered, insulinValue(administeredInsulinAmount.iu, withUnit = false)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.x_ie_insulin_already_administered, insulinValue(administeredInsulinAmount.iu, withUnit = false)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Verzögerte Boli Sektion
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenBolusPlanSheet() }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bolus_plan_editor_title_pending),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val totalAmount = pendingDeferredBoluses.fold(InsulinAmount.ZERO) { acc, next -> acc + next.amount }
                    val count = pendingDeferredBoluses.size
                    val text = if (count == 0) {
                        stringResource(R.string.bolus_plan_editor_no_deferred_boluses)
                    } else {
                        "$count (${insulinValue(totalAmount.iu)})"
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                RoundOutlinedButton(onClick = onOpenBolusPlanSheet) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(text = stringResource(R.string.action_edit))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EditHistoricalMealContentPreview() {
    val sampleMealTypes = getDefaultMealTypes(LocalContext.current)
    val sampleMealType = sampleMealTypes[1]
    val sampleMeal = MealEntry(
        timestamp = Timestamp.now(),
        carbGrams = 40.0,
        mealType = sampleMealType,
        administeredInsulinAmount = InsulinAmount(2.0)
    )
    val sampleUiState = EditHistoricalMealUiState(
        isLoading = false,
        isAddMode = false,
        meal = sampleMeal,
        editedCarbsGrams = 40.0,
        editedTimestamp = Timestamp.now(),
        editedMealType = sampleMealType,
        mealTypes = sampleMealTypes,
        pendingDeferredBoluses = listOf(
            PlannedBolusUiModel(amount = InsulinAmount(1.5), timestamp = Timestamp.now() + Minutes(30))
        ),
        administeredInsulinAmount = InsulinAmount(2.0),
        isMealReminderEnabled = true,
        isSaving = false,
        isFormValid = true
    )

    AppPreview {
        EditHistoricalMealContent(
            uiState = sampleUiState,
            onNavigateUp = {},
            onDelete = {},
            onCarbsChange = {},
            onTimestampChange = {},
            onMealTypeChange = {},
            onToggleMealReminder = {},
            onOpenBolusPlanSheet = {},
            onCloseBolusPlanSheet = {},
            onAddDeferredBolus = {},
            onUpdateDeferredBolusTime = { _, _ -> },
            onUpdateDeferredBolusAmount = { _, _ -> },
            onRemoveDeferredBolus = {},
            onSave = {}
        )
    }
}