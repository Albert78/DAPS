package de.dh.daps.ui.screens.mealcorrectionbolus

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.BOLUS_MAX
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.common.domain.model.therapy.getDefaultMealTypes
import de.dh.daps.core.aps.BolusProjections
import de.dh.daps.core.aps.ProjectedBg
import de.dh.daps.core.therapy.TreatmentLock
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.CarbsValueStepper
import de.dh.daps.ui.common.composables.FoodTypeSelector
import de.dh.daps.ui.common.composables.FramedCard
import de.dh.daps.ui.common.composables.ImageCaptionWithSwitch
import de.dh.daps.ui.common.composables.InsulinAmountStepper
import de.dh.daps.ui.common.composables.PrimaryButton
import de.dh.daps.ui.common.composables.RoundOutlinedButton
import de.dh.daps.ui.common.composables.StepperDefaults
import de.dh.daps.ui.common.composables.TimeStepper
import de.dh.daps.ui.common.composables.TimeStepperDefaults
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.formatters.carbsValue
import de.dh.daps.ui.common.formatters.crValue
import de.dh.daps.ui.common.formatters.glucoseUnitLabel
import de.dh.daps.ui.common.formatters.glucoseValue
import de.dh.daps.ui.common.formatters.insulinValue
import de.dh.daps.ui.common.formatters.isfValue
import de.dh.daps.ui.common.formatters.time
import de.dh.daps.ui.common.formatters.timeDuration
import de.dh.daps.ui.common.icons.Icon_Food_Library
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.theme.ExtendedTheme
import de.dh.daps.ui.controls.meal.BolusPlanEditorDialog
import de.dh.daps.ui.controls.meal.PlannedBolusUiModel
import de.dh.daps.ui.screens.foodlibrary.FoodLibraryViewModel
import de.dh.daps.ui.screens.foodlibrary.FoodSelectionDialog
import kotlin.math.abs
import de.dh.daps.common.R as CommonR

@Composable
fun MealCorrectionBolusScreen(
    viewModel: MealCorrectionBolusViewModel,
    foodLibraryViewModel: FoodLibraryViewModel,
    treatmentLock: TreatmentLock,
    onNavigateUp: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var isFoodSelectionDialogOpen by remember { mutableStateOf(false) }

    MealCorrectionBolusContent(
        uiState = uiState,
        onCarbsChange = { viewModel.onCarbsChange(it) },
        onMealTimeChange = { viewModel.onMealTimeChange(it) },
        onApplySuggestedCarbs = { viewModel.onApplySuggestedCarbs() },
        onApplySuggestedImi = { viewModel.onApplySuggestedImi() },
        onMealTypeChange = { viewModel.onMealTypeChange(it) },
        onManualBolusChange = { viewModel.onManualBolusChange(it) },
        onOpenBolusPlanDialog = { viewModel.onOpenBolusPlanDialog() },
        onCloseBolusPlanDialog = { viewModel.onCloseBolusPlanDialog() },
        onOpenFoodSelectionDialog = { isFoodSelectionDialogOpen = true },
        onUpdateBolusTime = { index, time -> viewModel.onUpdateBolusTime(index, time) },
        onUpdateBolusAmount = { index, amount -> viewModel.onUpdateBolusAmount(index, amount) },
        onAddDeferredBolus = { viewModel.onAddDeferredBolus() },
        onRemoveDeferredBolus = { viewModel.onRemoveDeferredBolus(it) },
        onToggleMealReminder = { viewModel.onToggleMealReminder() },
        onRefreshProjections = { viewModel.onRefreshProjections() },
        onClose = onNavigateUp,
        onSubmit = { viewModel.submit(treatmentLock, onNavigateUp) }
    )

    if (isFoodSelectionDialogOpen) {
        val foodLibraryUiState by foodLibraryViewModel.uiState.collectAsState()
        FoodSelectionDialog(
            uiState = foodLibraryUiState,
            onSearchQueryChanged = foodLibraryViewModel::onSearchQueryChanged,
            onCategorySelected = foodLibraryViewModel::onCategorySelected,
            onToggleFavoritesOnly = foodLibraryViewModel::onToggleFavoritesOnly,
            onFoodSelected = { foodItem ->
                viewModel.onCarbsChange(foodItem.carbsGrams)
                isFoodSelectionDialogOpen = false
            },
            onDismissRequest = { isFoodSelectionDialogOpen = false }
        )
    }
}

@Composable
fun MealCorrectionBolusContent(
    uiState: MealCorrectionBolusUiState,
    onCarbsChange: (Double) -> Unit,
    onMealTimeChange: (Timestamp) -> Unit,
    onApplySuggestedCarbs: () -> Unit,
    onApplySuggestedImi: () -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onManualBolusChange: (Double) -> Unit,
    onOpenBolusPlanDialog: () -> Unit,
    onCloseBolusPlanDialog: () -> Unit,
    onOpenFoodSelectionDialog: () -> Unit = {},
    onUpdateBolusTime: (Int, Timestamp) -> Unit,
    onUpdateBolusAmount: (Int, InsulinAmount) -> Unit,
    onAddDeferredBolus: () -> Unit,
    onRemoveDeferredBolus: (Int) -> Unit,
    onToggleMealReminder: () -> Unit,
    onRefreshProjections: () -> Unit,
    onClose: () -> Unit,
    onSubmit: () -> Unit
) {
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .imePadding()
                .fillMaxSize()
                .contentScrollIndicator(scrollState)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MealCorrectionBolusContextInfo(uiState = uiState, onRefresh = onRefreshProjections)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (uiState.showCloseBanner) {
                    CloseScreenBanner(onClose = onClose)
                }

                // Mahlzeit Card (Carbs + Food Type + Meal Time)
                FramedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = onOpenFoodSelectionDialog,
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(28.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    imageVector = Icon_Food_Library,
                                    contentDescription = stringResource(id = R.string.food_library_screen_title),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.meal_correction_bolus_carbs_label),
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (uiState.suggestedCarbsGrams > 0.0) {
                                Spacer(Modifier.height(4.dp))
                                val isCarbsBelowSuggestion = uiState.input.carbsGrams < uiState.suggestedCarbsGrams - 0.1
                                SuggestionBadge(
                                    label = stringResource(
                                        R.string.meal_correction_bolus_suggested_carbs_format,
                                        carbsValue(uiState.suggestedCarbsGrams)
                                    ),
                                    isHighlighted = isCarbsBelowSuggestion,
                                    onClick = onApplySuggestedCarbs
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            CarbsValueStepper(
                                carbsGrams = uiState.input.carbsGrams,
                                onValueChange = onCarbsChange,
                                style = StepperDefaults.defaultStyle()
                            )
                        }

                        if (uiState.input.carbsGrams > 0.0) {
                            FoodTypeSelector(
                                mealTypes = uiState.mealTypes,
                                selectedType = uiState.input.selectedMealType,
                                onTypeSelected = onMealTypeChange,
                                isMandatory = true
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f))

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stringResource(R.string.meal_correction_bolus_meal_time_label),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                val suggestedMinutes = uiState.suggestedImi?.value?.toInt() ?: 0
                                if (suggestedMinutes > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    val now = Timestamp.now()
                                    val suggestedTimestamp = now + Minutes(suggestedMinutes.toShort())
                                    val isTimeBeforeSuggestion = uiState.input.mealTimestamp < suggestedTimestamp

                                    SuggestionBadge(
                                        label = stringResource(R.string.meal_correction_bolus_suggested_time_format, suggestedMinutes),
                                        isHighlighted = isTimeBeforeSuggestion,
                                        onClick = onApplySuggestedImi
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                TimeStepper(
                                    currentTime = uiState.input.mealTimestamp,
                                    onTimeChange = onMealTimeChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    style = TimeStepperDefaults.defaultStyle()
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(CommonR.string.approx_time_format, time(uiState.input.mealTimestamp)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                uiState.conflictingMeal?.let { conflictingMeal ->
                                    Spacer(Modifier.height(8.dp))
                                    ConflictingMealBadge(
                                        label = stringResource(
                                            R.string.meal_correction_bolus_conflicting_meal_info,
                                            conflictingMeal.time,
                                            carbsValue(conflictingMeal.carbGrams)
                                        )
                                    )
                                }
                            }

                            ImageCaptionWithSwitch(
                                imageVector = Icons.Default.Notifications,
                                text = stringResource(R.string.meal_correction_bolus_reminder_label),
                                checked = uiState.isMealReminderEnabled,
                                onCheckedChange = { onToggleMealReminder() },
                                enabled = uiState.isMealReminderAllowed,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                }

                // Insulin Card (Final Insulin Stepper)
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
                                text = stringResource(R.string.meal_correction_bolus_insulin_label),
                                style = MaterialTheme.typography.titleMedium
                            )

                            val suggestedBolus = uiState.calculation.proposedTotal
                            var showCalculationDialog by remember { mutableStateOf(false) }

                            if (suggestedBolus.iu >= 0.0) {
                                Spacer(Modifier.height(4.dp))
                                val isSuggestedBolusApplied = abs(uiState.input.manualBolus.iu - suggestedBolus.iu) < 0.01

                                SuggestionBadge(
                                    label = stringResource(
                                        R.string.meal_correction_bolus_suggested_insulin_format,
                                        insulinValue(suggestedBolus.iu)
                                    ),
                                    isHighlighted = !isSuggestedBolusApplied,
                                    onClick = { onManualBolusChange(suggestedBolus.iu) },
                                    onInfoClick = { showCalculationDialog = true }
                                )

                                if (showCalculationDialog) {
                                    CalculationDetailsDialog(
                                        uiState = uiState,
                                        onDismiss = { showCalculationDialog = false },
                                        onApply = {
                                            onManualBolusChange(suggestedBolus.iu)
                                            showCalculationDialog = false
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            InsulinAmountStepper(
                                currentValue = uiState.input.manualBolus.iu,
                                onValueChange = onManualBolusChange,
                                minValue = 0.0,
                                maxValue = BOLUS_MAX
                            )
                        }
                    }
                }

                // Insulin Plan Card
                if (uiState.input.manualBolus > InsulinAmount.ZERO || uiState.insulinPlan.isNotEmpty()) {
                    InsulinPlanCard(
                        plan = uiState.insulinPlan,
                        onOpenBolusPlanDialog = onOpenBolusPlanDialog
                    )
                }

                if (uiState.isBolusPlanDialogOpen) {
                    BolusPlanEditorDialog(
                        title = stringResource(R.string.bolus_plan_editor_title_planning),
                        administeredInsulinAmount = InsulinAmount.ZERO,
                        plannedBoluses = uiState.insulinPlan.map { item ->
                            PlannedBolusUiModel(
                                amount = item.amount,
                                timestamp = item.timestamp,
                                timeFromMeal = item.timeFromMeal,
                                label = ""
                            )
                        },
                        baseTime = uiState.input.mealTimestamp,
                        onUpdateBolusTime = onUpdateBolusTime,
                        onUpdateBolusAmount = onUpdateBolusAmount,
                        onAddDeferredBolus = onAddDeferredBolus,
                        onRemoveDeferredBolus = onRemoveDeferredBolus,
                        onDismissRequest = onCloseBolusPlanDialog,
                        onConfirm = onCloseBolusPlanDialog
                    )
                }

                // Bottom Button
                val isInputValid = if (uiState.input.carbsGrams > 0.0) {
                    uiState.input.selectedMealType != null
                } else {
                    uiState.input.manualBolus > InsulinAmount.ZERO
                }

                PrimaryButton(
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = uiState.submissionStatus == SubmissionStatus.NotSubmitted && isInputValid
                ) {
                    Text(
                        if (uiState.submissionStatus == SubmissionStatus.Success) stringResource(R.string.meal_correction_bolus_administer_button_submitted)
                        else stringResource(R.string.meal_correction_bolus_administer_button)
                    )
                }
            }
        }

        if (uiState.isLoading) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
fun MealCorrectionBolusContextInfo(
    uiState: MealCorrectionBolusUiState,
    onRefresh: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.projections.isProjected) {
                        Text(
                            text = stringResource(CommonR.string.projection_prefix),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }

                    val displayBgValue = uiState.projections.bg
                    val bgText = glucoseValue(displayBgValue, default = "??")
                    val colors = ExtendedTheme.semanticColors
                    val textColor = if (displayBgValue.isInvalid()) {
                        Color.Gray
                    } else when {
                        displayBgValue.mgdl < 55 -> colors.glucoseVeryLow
                        displayBgValue.mgdl < 70 -> colors.glucoseLow
                        displayBgValue.mgdl < 180 -> colors.glucoseTarget
                        displayBgValue.mgdl < 220 -> colors.glucoseElevated
                        else -> colors.glucoseHigh
                    }
                    Text(
                        text = bgText,
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = textColor
                    )
                    Text(
                        text = glucoseUnitLabel(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.Gray,
                        modifier = Modifier
                            .align(Alignment.Bottom)
                            .padding(bottom = 12.dp)
                    )
                }

                Text(
                    text = stringResource(CommonR.string.at_time_format, time(uiState.projections.timestamp)),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(CommonR.string.label_cob),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = carbsValue(uiState.projections.cob),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(CommonR.string.label_net_iob),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = insulinValue(uiState.projections.netIob.iu),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (uiState.isProjectionsStale) {
                Surface(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh_calculations),
                        modifier = Modifier
                            .padding(6.dp)
                            .size(20.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun CloseScreenBanner(
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.weight(2f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Column {
                    Text(
                        text = stringResource(R.string.meal_correction_bolus_close_banner_title),
                        style = MaterialTheme.typography.labelLarge.copy(
                            hyphens = Hyphens.Auto,
                            lineBreak = LineBreak.Paragraph
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = stringResource(R.string.meal_correction_bolus_close_banner_message),
                        style = MaterialTheme.typography.bodySmall.copy(
                            hyphens = Hyphens.Auto,
                            lineBreak = LineBreak.Paragraph
                        ),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 32.dp)
            ) {
                Text(
                    text = stringResource(R.string.meal_correction_bolus_close_banner_button),
                    style = MaterialTheme.typography.labelMedium.copy(
                        hyphens = Hyphens.Auto,
                        lineBreak = LineBreak.Paragraph
                    ),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun CalculationDetailsDialog(
    uiState: MealCorrectionBolusUiState,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        titleText = stringResource(R.string.meal_correction_bolus_calculation_title),
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val impendingLow = uiState.projections.impendingLow
                val bgProjection = impendingLow ?:
                ProjectedBg(uiState.projections.bg, uiState.projections.timestamp)

                Text(
                    text = stringResource(
                        R.string.meal_correction_bolus_calc_factors_label,
                        isfValue(uiState.isf),
                        crValue(uiState.cr, withUnit = false)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (bgProjection.bg.isInvalid()) {
                    Text(
                        text = stringResource(R.string.meal_correction_bolus_calc_no_bg_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    if (impendingLow != null) {
                        Text(
                            text = stringResource(
                                R.string.meal_correction_bolus_calc_low_bg_warning,
                                glucoseValue(impendingLow.bg),
                                time(impendingLow.timestamp)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.meal_correction_bolus_calc_meal_part, insulinValue(uiState.calculation.mealPart.iu, signed = true)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(R.string.meal_correction_bolus_calc_correction_part, insulinValue(uiState.calculation.bgCorrectionPart.iu, signed = true)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (uiState.calculation.iobPart > InsulinAmount.ZERO) {
                        Text(
                            text = stringResource(R.string.meal_correction_bolus_calc_iob_part, insulinValue(-uiState.calculation.iobPart.iu, signed = true)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (uiState.calculation.cobPart > InsulinAmount.ZERO) {
                        Text(
                            text = stringResource(R.string.meal_correction_bolus_calc_cob_part, insulinValue(uiState.calculation.cobPart.iu, signed = true)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (uiState.calculation.futureCarbsPart > InsulinAmount.ZERO) {
                        Text(
                            text = stringResource(R.string.meal_correction_bolus_calc_future_carbs_part, insulinValue(uiState.calculation.futureCarbsPart.iu, signed = true)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (uiState.calculation.deferredBolusPart > InsulinAmount.ZERO) {
                        Text(
                            text = stringResource(R.string.meal_correction_bolus_calc_deferred_part, insulinValue(-uiState.calculation.deferredBolusPart.iu, signed = true)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))

                Text(
                    text = stringResource(R.string.meal_correction_bolus_calc_result_label, insulinValue(uiState.calculation.proposedTotal.iu)),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(onClick = onApply) {
                Text(stringResource(R.string.meal_correction_bolus_apply_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(CommonR.string.action_close))
            }
        }
    )
}

@Composable
fun InsulinPlanCard(
    plan: List<PlannedInsulinUiModel>,
    onOpenBolusPlanDialog: () -> Unit
) {
    FramedCard(
        onClick = onOpenBolusPlanDialog,
        borderWidth = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.meal_correction_bolus_insulin_plan_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                val planSummary = if (plan.isEmpty()) {
                    stringResource(R.string.bolus_plan_editor_no_deferred_boluses)
                } else {
                    buildString {
                        plan.forEachIndexed { index, item ->
                            append(insulinValue(item.amount.iu))
                            if (index < plan.size - 1) append(" + ")
                        }

                        val lastOffset = plan.lastOrNull()?.timeFromNow ?: Minutes(0)
                        append(" (")
                        append(timeDuration(lastOffset))
                        append(")")
                    }
                }
                Text(
                    text = planSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            RoundOutlinedButton(onClick = onOpenBolusPlanDialog) {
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

@Composable
fun SuggestionBadge(
    label: String,
    isHighlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onInfoClick: (() -> Unit)? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isHighlighted) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        },
        contentColor = if (isHighlighted) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(
                start = 10.dp,
                end = if (onInfoClick != null) 4.dp else 10.dp,
                top = 4.dp,
                bottom = 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lightbulb,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (onInfoClick != null) {
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clickable { onInfoClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = stringResource(R.string.meal_correction_bolus_calculation_title),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ConflictingMealBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(
                start = 10.dp,
                end = 10.dp,
                top = 6.dp,
                bottom = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Preview(showBackground = true, name = "Default Mode", heightDp = 1050)
@Preview(showBackground = true, name = "Default Mode - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, heightDp = 1050)
@Composable
fun MealCorrectionBolusDefaultPreview() {
    val sampleMealTypes = getDefaultMealTypes(LocalContext.current)
    AppPreview {
        MealCorrectionBolusContent(
            uiState = MealCorrectionBolusUiState(
                isLoading = false,
                suggestedImi = Minutes(15),
                suggestedCarbsGrams = 30.0,
                input = MealInput(
                    carbsGrams = 45.0,
                    selectedMealType = sampleMealTypes[0],
                    manualBolus = InsulinAmount(5.3),
                    mealTimestamp = Timestamp.now().plusMinutes(15),
                ),
                mealTypes = sampleMealTypes,
                projections = BolusProjections(
                    timestamp = Timestamp.now().plusMinutes(15),
                    bg = BgValue.fromMgDl(145),
                    isProjected = true,
                    netIob = InsulinAmount(1.2),
                    cob = 25.0,
                    futureCarbs = 10.0
                ),
                targetBg = BgValue.fromMgDl(100),
                isf = BgDelta.fromMgDl(50),
                cr = 10.0,
                calculation = BolusCalculationDetails(
                    mealPart = InsulinAmount(4.5),
                    bgCorrectionPart = InsulinAmount(0.8),
                    proposedTotal = InsulinAmount(5.3),
                ),
                submissionStatus = SubmissionStatus.NotSubmitted,
                isMealReminderAllowed = true,
                isMealReminderEnabled = true
            ),
            onCarbsChange = {},
            onMealTimeChange = {},
            onApplySuggestedCarbs = {},
            onApplySuggestedImi = {},
            onMealTypeChange = {},
            onManualBolusChange = {},
            onOpenBolusPlanDialog = {},
            onCloseBolusPlanDialog = {},
            onUpdateBolusTime = { _, _ -> },
            onUpdateBolusAmount = { _, _ -> },
            onAddDeferredBolus = {},
            onRemoveDeferredBolus = {},
            onToggleMealReminder = {},
            onRefreshProjections = {},
            onClose = {},
            onSubmit = {}
        )
    }
}

@Preview(showBackground = true, name = "Default Mode", heightDp = 1050)
@Preview(showBackground = true, name = "Default Mode - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, heightDp = 1050)
@Composable
fun MealCorrectionBolusScreenshotLowPreview() {
    val sampleMealTypes = getDefaultMealTypes(LocalContext.current)
    val now = remember { Timestamp.now() }
    AppPreview {
        MealCorrectionBolusContent(
            uiState = MealCorrectionBolusUiState(
                isLoading = false,
                suggestedImi = Minutes(0),
                suggestedCarbsGrams = 10.0,
                input = MealInput(
                    carbsGrams = 60.0,
                    selectedMealType = sampleMealTypes[1],
                    manualBolus = InsulinAmount(5.25),
                    mealTimestamp = now,
                ),
                conflictingMeal = ConflictingMealInfo(time = "12:30", carbGrams = 45.0),
                mealTypes = sampleMealTypes,
                projections = BolusProjections(
                    timestamp = now,
                    bg = BgValue.fromMgDl(70),
                    isProjected = true,
                    netIob = InsulinAmount(0.15),
                    cob = 0.0,
                    futureCarbs = 0.0
                ),
                targetBg = BgValue.fromMgDl(100),
                isf = BgDelta.fromMgDl(50),
                cr = 10.0,
                calculation = BolusCalculationDetails(
                    mealPart = InsulinAmount(6.0),
                    bgCorrectionPart = InsulinAmount(-0.6),
                    iobPart = InsulinAmount(0.15),
                    proposedTotal = InsulinAmount(5.25),
                ),
                insulinPlan = listOf(
                    PlannedInsulinUiModel.create(
                        amount = InsulinAmount(3.49),
                        timeFromMeal = Minutes(0),
                        mealTimestamp = now,
                        now = now,
                        partWeight = 70
                    ),
                    PlannedInsulinUiModel.create(
                        amount = InsulinAmount(1.76),
                        timeFromMeal = Minutes(150),
                        mealTimestamp = now,
                        now = now,
                        partWeight = 30
                    )
                ),
                submissionStatus = SubmissionStatus.NotSubmitted,
                isMealReminderAllowed = true,
                isMealReminderEnabled = true
            ),
            onCarbsChange = {},
            onMealTimeChange = {},
            onApplySuggestedCarbs = {},
            onApplySuggestedImi = {},
            onMealTypeChange = {},
            onManualBolusChange = {},
            onOpenBolusPlanDialog = {},
            onCloseBolusPlanDialog = {},
            onUpdateBolusTime = { _, _ -> },
            onUpdateBolusAmount = { _, _ -> },
            onAddDeferredBolus = {},
            onRemoveDeferredBolus = {},
            onToggleMealReminder = {},
            onRefreshProjections = {},
            onClose = {},
            onSubmit = {}
        )
    }
}

@Preview(showBackground = true, name = "Default Mode", heightDp = 1050)
@Preview(showBackground = true, name = "Default Mode - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, heightDp = 1050)
@Composable
fun MealCorrectionBolusScreenshotHighPreview() {
    val sampleMealTypes = getDefaultMealTypes(LocalContext.current)
    val now = remember { Timestamp.now() }
    val mealTimestamp = remember { now.plusMinutes(15) }
    AppPreview {
        MealCorrectionBolusContent(
            uiState = MealCorrectionBolusUiState(
                isLoading = false,
                suggestedImi = Minutes(10),
                suggestedCarbsGrams = 0.0,
                input = MealInput(
                    carbsGrams = 40.0,
                    selectedMealType = sampleMealTypes[2],
                    manualBolus = InsulinAmount(4.9),
                    mealTimestamp = mealTimestamp,
                    mealTimeFromNow = Minutes(15),
                ),
                mealTypes = sampleMealTypes,
                projections = BolusProjections(
                    timestamp = mealTimestamp,
                    bg = BgValue.fromMgDl(145),
                    isProjected = true,
                    netIob = InsulinAmount.ZERO,
                    cob = 0.0,
                    futureCarbs = 0.0
                ),
                targetBg = BgValue.fromMgDl(100),
                isf = BgDelta.fromMgDl(50),
                cr = 10.0,
                calculation = BolusCalculationDetails(
                    mealPart = InsulinAmount(4.0),
                    bgCorrectionPart = InsulinAmount(0.9),
                    iobPart = InsulinAmount.ZERO,
                    proposedTotal = InsulinAmount(4.9),
                ),
                insulinPlan = listOf(
                    PlannedInsulinUiModel.create(
                        amount = InsulinAmount(2.3),
                        timeFromMeal = Minutes(-10),
                        mealTimestamp = mealTimestamp,
                        now = now,
                        partWeight = 35
                    ),
                    PlannedInsulinUiModel.create(
                        amount = InsulinAmount(2.6),
                        timeFromMeal = Minutes(230),
                        mealTimestamp = mealTimestamp,
                        now = now,
                        partWeight = 65
                    )
                ),
                submissionStatus = SubmissionStatus.NotSubmitted,
                isMealReminderAllowed = true,
                isMealReminderEnabled = true
            ),
            onCarbsChange = {},
            onMealTimeChange = {},
            onApplySuggestedCarbs = {},
            onApplySuggestedImi = {},
            onMealTypeChange = {},
            onManualBolusChange = {},
            onOpenBolusPlanDialog = {},
            onCloseBolusPlanDialog = {},
            onUpdateBolusTime = { _, _ -> },
            onUpdateBolusAmount = { _, _ -> },
            onAddDeferredBolus = {},
            onRemoveDeferredBolus = {},
            onToggleMealReminder = {},
            onRefreshProjections = {},
            onClose = {},
            onSubmit = {}
        )
    }
}

@Preview(showBackground = true, name = "Loading State")
@Composable
fun MealCorrectionBolusLoadingPreview() {
    AppPreview {
        MealCorrectionBolusContent(
            uiState = MealCorrectionBolusUiState(
                isLoading = true,
            ),
            onCarbsChange = {},
            onMealTimeChange = {},
            onApplySuggestedCarbs = {},
            onApplySuggestedImi = {},
            onMealTypeChange = {},
            onManualBolusChange = {},
            onOpenBolusPlanDialog = {},
            onCloseBolusPlanDialog = {},
            onUpdateBolusTime = { _, _ -> },
            onUpdateBolusAmount = { _, _ -> },
            onAddDeferredBolus = {},
            onRemoveDeferredBolus = {},
            onToggleMealReminder = {},
            onRefreshProjections = {},
            onClose = {},
            onSubmit = {}
        )
    }
}

@Preview(showBackground = true, name = "0 KE Mode")
@Composable
fun MealCorrectionBolusZeroKePreview() {
    AppPreview {
        MealCorrectionBolusContent(
            uiState = MealCorrectionBolusUiState(
                isLoading = false,
                suggestedImi = Minutes(10),
                suggestedCarbsGrams = 45.0,
                input = MealInput(
                    carbsGrams = 0.0,
                    manualBolus = InsulinAmount(0.8),
                ),
                mealTypes = emptyList(),
                projections = BolusProjections(
                    bg = BgValue.fromMgDl(140),
                ),
                targetBg = BgValue.fromMgDl(100),
                isf = BgDelta.fromMgDl(50),
                cr = 10.0,
                calculation = BolusCalculationDetails(
                    proposedTotal = InsulinAmount(0.8)
                ),
                submissionStatus = SubmissionStatus.NotSubmitted,
                isMealReminderAllowed = true,
                isMealReminderEnabled = true
            ),
            onCarbsChange = {},
            onMealTimeChange = {},
            onApplySuggestedCarbs = {},
            onApplySuggestedImi = {},
            onMealTypeChange = {},
            onManualBolusChange = {},
            onOpenBolusPlanDialog = {},
            onCloseBolusPlanDialog = {},
            onUpdateBolusTime = { _, _ -> },
            onUpdateBolusAmount = { _, _ -> },
            onAddDeferredBolus = {},
            onRemoveDeferredBolus = {},
            onToggleMealReminder = {},
            onRefreshProjections = {},
            onClose = {},
            onSubmit = {}
        )
    }
}