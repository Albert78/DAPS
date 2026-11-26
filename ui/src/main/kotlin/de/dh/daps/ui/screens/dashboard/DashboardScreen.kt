package de.dh.daps.ui.screens.dashboard

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.alarm.ActiveAlarm
import de.dh.daps.common.domain.model.alarm.ActiveAlarmGroup
import de.dh.daps.ui.common.titleResId
import de.dh.daps.common.domain.model.alarm.AlarmSeverity
import de.dh.daps.common.domain.model.alarm.AlarmType
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgReading
import de.dh.daps.common.domain.model.data.BgSampleKind
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.engine.ApsMode
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.InsulinOrigin
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.common.navigation.ManualControlInitialDialog
import de.dh.daps.core.orchestration.ActiveRecommendations
import de.dh.daps.core.orchestration.ApsRecommendation
import de.dh.daps.ui.R
import de.dh.daps.ui.activities.AlarmActivity
import de.dh.daps.ui.common.formatters.LocalCarbsUnit
import de.dh.daps.ui.common.formatters.LocalGlucoseUnit
import de.dh.daps.ui.common.formatters.carbsValue
import de.dh.daps.ui.common.composables.ExpandableInfoCard
import de.dh.daps.ui.common.composables.NormalButton
import de.dh.daps.ui.common.composables.PrimaryButton
import de.dh.daps.ui.common.composables.WarningBanner
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.executeRecommendationAction
import de.dh.daps.ui.common.formatters.formatDuration
import de.dh.daps.ui.common.getBolusRecommendationText
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.theme.ExtendedTheme
import de.dh.daps.ui.controls.apscontrol.ApsControlCard
import de.dh.daps.ui.controls.history.RecentHistoryAndImpactChartOrDefault
import de.dh.daps.ui.controls.history.RecentHistoryAndImpactDiagramData
import de.dh.daps.ui.controls.history.createSampleReadings
import de.dh.daps.ui.controls.history.rememberBgHistoryChartState
import de.dh.daps.ui.controls.state.CurrentBgUiState
import de.dh.daps.ui.controls.state.CurrentStateView
import de.dh.daps.ui.controls.state.SystemViewModel
import de.dh.daps.ui.controls.state.createSampleGoodBgUiState
import de.dh.daps.ui.screens.fullscreenalerts.getAlarmTypeTitle
import de.dh.daps.ui.screens.permissions.PermissionStatus
import de.dh.daps.ui.screens.permissions.PermissionsUiModel
import de.dh.daps.ui.screens.permissions.PermissionsViewModel
import de.dh.daps.ui.screens.therapy.ActiveTherapyStatusUiState
import de.dh.daps.ui.screens.therapy.CurrentTherapyUiState
import de.dh.daps.ui.screens.therapy.CurrentTherapyViewModel
import de.dh.daps.ui.screens.therapy.InsulinProfileUiState
import de.dh.daps.ui.screens.therapy.TherapyAdjustmentUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    systemViewModel: SystemViewModel,
    recentHistoryViewModel: RecentHistoryViewModel,
    currentTherapyViewModel: CurrentTherapyViewModel,
    permissionsViewModel: PermissionsViewModel,
    onFixPermissions: () -> Unit,
    onNavigateToTherapySettings: () -> Unit,
    onNavigateToMealCorrectionBolus: () -> Unit = {},
    onNavigateToSystemControl: () -> Unit,
    onNavigateToManualControl: (ManualControlInitialDialog) -> Unit = {},
    onAdjustmentClick: () -> Unit,
    onHistoryChartClick: () -> Unit,
    onNavigateToGlucoseSourceSetup: () -> Unit = {},
    onNavigateToPumpSetup: () -> Unit = {},
    extraContent: (@Composable () -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentBgUiState by systemViewModel.currentBgUiState.collectAsState()
    val recentHistoryUiState by recentHistoryViewModel.recentHistoryUiState.collectAsState()
    val iob by systemViewModel.iob.collectAsState()
    val cob by systemViewModel.cob.collectAsState()
    val currentTherapyUiState by currentTherapyViewModel.uiState.collectAsState()
    val permissionsUiState by permissionsViewModel.uiState.collectAsState()

    DashboardContent(
        dashboardUiState = uiState,
        currentBgUiState = currentBgUiState,
        recentHistoryUiState = recentHistoryUiState,
        iob = iob,
        cob = cob,
        currentTherapyUiState = currentTherapyUiState,
        permissionsUiState = permissionsUiState,
        onFixPermissionsClick = onFixPermissions,
        onNavigateToTherapySettings = onNavigateToTherapySettings,
        onNavigateToMealCorrectionBolus = onNavigateToMealCorrectionBolus,
        isMealCorrectionBolusAllowed = uiState.isMealCorrectionBolusAllowed,
        onNavigateToSystemControl = onNavigateToSystemControl,
        onNavigateToManualControl = onNavigateToManualControl,
        onHistoryChartClick = onHistoryChartClick,
        onApsModeSelect = { viewModel.setApsMode(it) },
        onAdjustmentClick = onAdjustmentClick,
        onSnoozeAllAlarms = { min -> viewModel.snoozeAllAlarms(min) },
        onCancelSnooze = { type -> viewModel.cancelSnooze(type) },
        onNavigateToGlucoseSourceSetup = onNavigateToGlucoseSourceSetup,
        onNavigateToPumpSetup = onNavigateToPumpSetup,
        extraContent = extraContent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardContent(
    dashboardUiState: DashboardUiState,
    currentBgUiState: CurrentBgUiState,
    recentHistoryUiState: RecentHistoryUiState,
    iob: InsulinAmount,
    cob: Double,
    currentTherapyUiState: CurrentTherapyUiState,
    permissionsUiState: PermissionsUiModel,
    onFixPermissionsClick: () -> Unit,
    onNavigateToTherapySettings: () -> Unit,
    onNavigateToMealCorrectionBolus: () -> Unit = {},
    isMealCorrectionBolusAllowed: Boolean,
    onNavigateToSystemControl: () -> Unit,
    onNavigateToManualControl: (ManualControlInitialDialog) -> Unit = {},
    onHistoryChartClick: (() -> Unit)?,
    onApsModeSelect: (ApsMode) -> Unit,
    onAdjustmentClick: () -> Unit,
    onSnoozeAllAlarms: (Int) -> Unit = {},
    onCancelSnooze: (AlarmType) -> Unit = {},
    onNavigateToGlucoseSourceSetup: () -> Unit = {},
    onNavigateToPumpSetup: () -> Unit = {},
    extraContent: (@Composable () -> Unit)? = null
) {
    var carbsVisible by remember { mutableStateOf(true) }
    var insulinVisible by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = screenTitle(
                    text = stringResource(id = R.string.dashboard_screen_title),
                    iconPainter = painterResource(id = R.drawable.ic_app_logo)
                ),
                navigationIcon = {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Permissions warning header
            if (!permissionsUiState.isPermissionsConfigComplete) {
                WarningBanner(
                    warningText = stringResource(id = R.string.dashboard_permissions_missing),
                    actionText = stringResource(id = R.string.dashboard_fix_permissions_link),
                    onActionClick = onFixPermissionsClick
                )
            }

            // Glucose source warning header
            if (!dashboardUiState.isGlucoseSourceConfigured) {
                WarningBanner(
                    warningText = stringResource(id = R.string.dashboard_glucose_source_missing),
                    actionText = stringResource(id = R.string.dashboard_configure_link),
                    onActionClick = onNavigateToGlucoseSourceSetup
                )
            }

            // Pump warning header
            if (!dashboardUiState.isPumpConfigured) {
                WarningBanner(
                    warningText = stringResource(id = R.string.dashboard_pump_missing),
                    actionText = stringResource(id = R.string.dashboard_configure_link),
                    onActionClick = onNavigateToPumpSetup
                )
            }

            // Active firing alarm banner
            dashboardUiState.activeAlarmGroup?.let { activeGroup ->
                val context = LocalContext.current
                ActiveAlarmGroupBanner(
                    alarmGroup = activeGroup,
                    onSnoozeAll = onSnoozeAllAlarms,
                    onBannerClick = {
                        context.startActivity(AlarmActivity.createStartIntent(context, muted = true))
                    }
                )
            }

            // Snoozed alarms banners
            val subsumedSnoozedAlarms = dashboardUiState.snoozedAlarms.map { (alarmType, _) ->
                alarmType.subsumedAlarms
            }.flatten()
            dashboardUiState.snoozedAlarms
                .filter { (alarmType, _) -> !subsumedSnoozedAlarms.contains(alarmType) }
                .forEach { (alarmType, snoozeState) ->
                    SnoozedAlarmBanner(
                        alarmType = alarmType,
                        snoozedUntil = snoozeState.snoozedUntil,
                        onCancelSnooze = { onCancelSnooze(alarmType) }
                    )
                }

            CurrentStateView(
                currentBgUiState = currentBgUiState,
                iob = iob,
                cob = cob,
                modifier = Modifier.fillMaxWidth(),
                carbsVisible = carbsVisible,
                onCarbsToggle = { carbsVisible = it },
                insulinVisible = insulinVisible,
                onInsulinToggle = { insulinVisible = it },
                onSystemClick = onNavigateToSystemControl
            )

            DashboardRecommendationsSection(
                activeRecommendations = dashboardUiState.activeRecommendations,
                onNavigateToMealCorrectionBolus = onNavigateToMealCorrectionBolus,
                onNavigateToManualControl = onNavigateToManualControl
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.dashboard_history_title),
                style = MaterialTheme.typography.bodyLarge
            )

            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                val chartState = rememberBgHistoryChartState()
                val glucoseUnit = LocalGlucoseUnit.current
                val carbsUnit = LocalCarbsUnit.current
                if (recentHistoryUiState.isLoading || currentTherapyUiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    RecentHistoryAndImpactChartOrDefault(
                        diagramData = RecentHistoryAndImpactDiagramData.create(
                            readings = recentHistoryUiState.readings,
                            glucoseUnit = glucoseUnit,
                            carbsUnit = carbsUnit,
                            insulinApplications = recentHistoryUiState.insulinApplications,
                            meals = recentHistoryUiState.meals,
                            profile = currentTherapyUiState.activeTherapyStatus.profile.profile
                        ),
                        state = chartState,
                        onChartClick = onHistoryChartClick,
                        showCarbs = carbsVisible,
                        showInsulin = insulinVisible
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            ApsControlCard(
                modifier = Modifier.fillMaxWidth(),
                activeTherapyStatus = currentTherapyUiState.activeTherapyStatus,
                selectedMode = dashboardUiState.apsMode,
                availableModes = dashboardUiState.availableApsModes,
                onModeChange = onApsModeSelect,
                onAdjustmentClick = onAdjustmentClick,
                onProfileClick = onNavigateToTherapySettings,
                onManualControlClick = { onNavigateToManualControl(ManualControlInitialDialog.NONE) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            PrimaryButton(
                onClick = { onNavigateToMealCorrectionBolus() },
                enabled = isMealCorrectionBolusAllowed,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.dashboard_meal_correction_bolus_button),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (extraContent != null) {
                Spacer(modifier = Modifier.height(40.dp))
                extraContent()
            }
        }
    }
}

@Composable
fun getAlarmGroupHeroTitles(heroAlarms: List<ActiveAlarm>): String {
    val titles = mutableListOf<String>()
    for (alarm in heroAlarms) {
        titles.add(stringResource(id = alarm.titleResId))
    }
    return titles.joinToString(", ")
}

@Composable
fun ActiveAlarmGroupBanner(
    alarmGroup: ActiveAlarmGroup,
    onSnoozeAll: (Int) -> Unit,
    onBannerClick: () -> Unit
) {
    val isCritical = alarmGroup.highestSeverity == AlarmSeverity.CRITICAL
    val containerColor = if (isCritical) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
    val contentColor = if (isCritical) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer

    val heroTitles = getAlarmGroupHeroTitles(alarmGroup.heroAlarms)
    val titleText = if (alarmGroup.otherAlarms.isNotEmpty()) {
        "$heroTitles (+${alarmGroup.otherAlarms.size} weitere Alarme)"
    } else {
        heroTitles
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        onClick = onBannerClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                NormalButton(
                    onClick = { onSnoozeAll(15) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor)
                ) {
                    Text(stringResource(R.string.alarm_action_snooze_15))
                }
                Spacer(modifier = Modifier.width(8.dp))
                NormalButton(
                    onClick = { onSnoozeAll(30) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor)
                ) {
                    Text(stringResource(R.string.alarm_action_snooze_30))
                }
            }
        }
    }
}

@Composable
fun SnoozedAlarmBanner(
    alarmType: AlarmType,
    snoozedUntil: Timestamp,
    onCancelSnooze: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val timeStr = timeFormat.format(Date(snoozedUntil.ms))
    val text = stringResource(
        R.string.alarm_snoozed_until_format,
        getAlarmTypeTitle(alarmType),
        timeStr
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "⚠️ $text",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCancelSnooze) {
                Text(stringResource(R.string.alarm_action_unsnooze))
            }
        }
    }
}

@Composable
fun DashboardRecommendationsSection(
    activeRecommendations: ActiveRecommendations,
    onNavigateToMealCorrectionBolus: () -> Unit,
    onNavigateToManualControl: (ManualControlInitialDialog) -> Unit,
    modifier: Modifier = Modifier
) {
    if (activeRecommendations.isNotEmpty) {
        Column(
            modifier = modifier.padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            activeRecommendations.carbs?.let { carbRec ->
                DashboardCarbRecommendationCard(
                    recommendation = carbRec,
                    onApply = { executeRecommendationAction(carbRec, onNavigateToMealCorrectionBolus, onNavigateToManualControl) }
                )
            }
            activeRecommendations.bolus?.let { bolusRec ->
                DashboardBolusRecommendationCard(
                    recommendation = bolusRec,
                    onApply = { executeRecommendationAction(bolusRec, onNavigateToMealCorrectionBolus, onNavigateToManualControl) }
                )
            }
            activeRecommendations.tempBasal?.let { tempBasalRec ->
                DashboardTempBasalRecommendationCard(
                    recommendation = tempBasalRec,
                    onApply = { executeRecommendationAction(tempBasalRec, onNavigateToMealCorrectionBolus, onNavigateToManualControl) }
                )
            }
        }
    }
}

@Composable
fun DashboardCarbRecommendationCard(
    recommendation: ApsRecommendation.Carbs,
    onApply: () -> Unit
) {
    val carbsGrams = recommendation.amountInGram.toDouble()
    val carbsText = carbsValue(carbsGrams)
    ExpandableInfoCard(
        infoText = stringResource(R.string.recommendation_carbs_info_title, carbsText),
        detailText = stringResource(R.string.recommendation_carbs_info_text, carbsText),
        imageVector = Icons.Default.Lightbulb,
        iconTint = ExtendedTheme.semanticColors.warning,
        actionButtonText = stringResource(R.string.manual_control_apply_recommendation),
        onActionButtonClick = onApply,
        initiallyExpanded = false,
        expandable = true
    )
}

@Composable
fun DashboardBolusRecommendationCard(
    recommendation: ApsRecommendation.Bolus,
    onApply: () -> Unit
) {
    ExpandableInfoCard(
        infoText = stringResource(R.string.recommendation_bolus_info_title, recommendation.amount.iu),
        detailText = getBolusRecommendationText(recommendation),
        imageVector = Icons.Default.Lightbulb,
        iconTint = ExtendedTheme.semanticColors.warning,
        actionButtonText = stringResource(R.string.manual_control_apply_recommendation),
        onActionButtonClick = onApply,
        initiallyExpanded = false,
        expandable = true
    )
}

@Composable
fun DashboardTempBasalRecommendationCard(
    recommendation: ApsRecommendation.TempBasal,
    onApply: () -> Unit
) {
    ExpandableInfoCard(
        infoText = stringResource(R.string.recommendation_temp_basal_info_title, recommendation.percent),
        detailText = stringResource(R.string.recommendation_temp_basal_info_text, recommendation.percent,
            formatDuration(recommendation.duration)
        ),
        imageVector = Icons.Default.Lightbulb,
        iconTint = ExtendedTheme.semanticColors.warning,
        actionButtonText = stringResource(R.string.manual_control_apply_recommendation),
        onActionButtonClick = onApply,
        initiallyExpanded = false,
        expandable = true
    )
}

fun createSampleRecentHistoryUiState(
    size: Int = 120,
    minsInterval: Short = 5,
    base: Double = 90.0,
    amplitude: Double = 10.0,
    noiseFactor: Double = 1.0
): RecentHistoryUiState {
    val now = Timestamp.now()
    val rawReadings = createSampleReadings(
        size = size,
        minsInterval = minsInterval,
        base = base,
        amplitude = amplitude,
        noiseFactor = noiseFactor
    )
    val readings = if (rawReadings.isNotEmpty()) {
        rawReadings.dropLast(1) + BgReading(
            value = BgValue.fromMgDl(83),
            sampleKind = BgSampleKind.Value,
            timestamp = now.minusMinutes(12)
        ) + BgReading(
            value = BgValue.fromMgDl(87),
            sampleKind = BgSampleKind.Value,
            timestamp = now.minusMinutes(7)
        ) + BgReading(
            value = BgValue.fromMgDl(90),
            sampleKind = BgSampleKind.Value,
            timestamp = now.minusMinutes(2)
        )
    } else {
        rawReadings
    }

    val sampleMealType = MealType(
        id = "1",
        name = "Normal",
        components = listOf(CarbCurveComponentData(100, Minutes(90))),
        cat = Minutes(180)
    )

    val sampleInsulinType = InsulinType(
        id = "1",
        name = "Rapid",
        activeSubstance = "Insulin aspart",
        peak = Minutes(60.toShort()),
        dia = Minutes(300.toShort())
    )

    val meals = listOf(
        MealEntry(
            id = 1,
            timestamp = now.minusMinutes(30),
            carbGrams = 30.0,
            mealType = sampleMealType
        )
    )

    val insulinApplications = listOf(
        // Bolus 10 min before meal (40 min ago)
        InsulinApplication(
            id = 1,
            timestamp = now.minusMinutes(35),
            amount = InsulinAmount(2.0),
            insulinType = sampleInsulinType,
            origin = InsulinOrigin.Manual,
            meal = true
        ),
        // 4 basal doses distributed over the last hour (total 0.5 I.E.)
        InsulinApplication(
            id = 2,
            timestamp = now.minusMinutes(60),
            amount = InsulinAmount(0.125),
            insulinType = sampleInsulinType,
            origin = InsulinOrigin.Pump,
            basal = true
        ),
        InsulinApplication(
            id = 3,
            timestamp = now.minusMinutes(45),
            amount = InsulinAmount(0.125),
            insulinType = sampleInsulinType,
            origin = InsulinOrigin.Pump,
            basal = true
        ),
        InsulinApplication(
            id = 4,
            timestamp = now.minusMinutes(30),
            amount = InsulinAmount(0.125),
            insulinType = sampleInsulinType,
            origin = InsulinOrigin.Pump,
            basal = true
        ),
        InsulinApplication(
            id = 5,
            timestamp = now.minusMinutes(15),
            amount = InsulinAmount(0.125),
            insulinType = sampleInsulinType,
            origin = InsulinOrigin.Pump,
            basal = true
        )
    )

    return RecentHistoryUiState(
        isLoading = false,
        isError = false,
        readings = readings,
        insulinApplications = insulinApplications,
        meals = meals
    )
}

@Preview(showBackground = true, name = "Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Mode")
@Composable
fun DashboardPreview() {
    AppPreview {
        DashboardContent(
            dashboardUiState = DashboardUiState(
                isLoading = false,
                isError = false,
                apsMode = ApsMode.AutoCorrection
            ),
            currentBgUiState = createSampleGoodBgUiState(),
            recentHistoryUiState = createSampleRecentHistoryUiState(),
            iob = InsulinAmount(1.57),
            cob = 12.0,
            currentTherapyUiState = CurrentTherapyUiState(
                isLoading = false,
                activeTherapyStatus = ActiveTherapyStatusUiState(
                    profile = InsulinProfileUiState(
                        name = "Normal",
                        activeProfileId = null,
                        isfRange = "50",
                        crRange = "10.0",
                        basalRange = "0.50"
                    ),
                    adjustment = TherapyAdjustmentUiState(
                        percentage = 0,
                        targetBgOverride = null,
                        lowThresholdOverride = null,
                        adjustmentHint = null
                    ),
                    currentIsf = BgDelta.fromMgDl(50),
                    currentCr = 10.0,
                    currentBasal = InsulinAmount(0.5),
                    activeAlertProfileName = "Draußen",
                    target = BgValue.fromMgDl(110),
                    lowThreshold = BgValue.fromMgDl(70),
                    baseTarget = BgValue.fromMgDl(110),
                    baseLow = BgValue.fromMgDl(70)
                )
            ),
            permissionsUiState = PermissionsUiModel(
                isLoading = false,
                alarmPermissionStatus = PermissionStatus.Granted,
                notificationPermissionStatus = PermissionStatus.Granted,
                fullscreenPermissionStatus = PermissionStatus.Granted,
                ignoreBatteryOptimizationPermissionStatus = PermissionStatus.Granted,
                autoRevokePermissionsPermissionStatus = PermissionStatus.Granted,
                numPermissionsMissing = 0,
                permissionsMissingText = ""
            ),
            onFixPermissionsClick = {},
            onNavigateToTherapySettings = {},
            onNavigateToSystemControl = {},
            onHistoryChartClick = {},
            onApsModeSelect = {},
            onAdjustmentClick = {},
            onNavigateToMealCorrectionBolus = {},
            isMealCorrectionBolusAllowed = true
        )
    }
}

@Preview(showBackground = true, name = "Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Mode")
@Composable
fun DashboardPermissionsWarningPreview() {
    AppPreview {
        DashboardContent(
                dashboardUiState = DashboardUiState(
                    isLoading = false,
                    isError = false,
                    apsMode = ApsMode.AutoCorrection
                ),
                currentBgUiState = createSampleGoodBgUiState(),
                recentHistoryUiState = createSampleRecentHistoryUiState(),
                iob = InsulinAmount(1.57),
                cob = 12.0,
                currentTherapyUiState = CurrentTherapyUiState(
                    isLoading = false,
                    activeTherapyStatus = ActiveTherapyStatusUiState(
                        profile = InsulinProfileUiState(
                            name = "Normal",
                            activeProfileId = null,
                            isfRange = "50",
                            crRange = "10.0",
                            basalRange = "0.50"
                        ),
                        adjustment = TherapyAdjustmentUiState(
                            percentage = 0,
                            targetBgOverride = null,
                            lowThresholdOverride = null,
                            adjustmentHint = null
                        ),
                        currentIsf = BgDelta.fromMgDl(50),
                        currentCr = 10.0,
                        currentBasal = InsulinAmount(0.5),
                        activeAlertProfileName = "Draußen",
                        target = BgValue.fromMgDl(110),
                        lowThreshold = BgValue.fromMgDl(70),
                        baseTarget = BgValue.fromMgDl(110),
                        baseLow = BgValue.fromMgDl(70)
                    )
                ),
                permissionsUiState = PermissionsUiModel(
                    isLoading = false,
                    alarmPermissionStatus = PermissionStatus.Granted,
                    notificationPermissionStatus = PermissionStatus.Denied,
                    fullscreenPermissionStatus = PermissionStatus.Granted,
                    ignoreBatteryOptimizationPermissionStatus = PermissionStatus.Granted,
                    autoRevokePermissionsPermissionStatus = PermissionStatus.Granted,
                    numPermissionsMissing = 1,
                    permissionsMissingText = "1 permission missing"
                ),
                onFixPermissionsClick = {},
                onNavigateToTherapySettings = {},
                onNavigateToSystemControl = {},
                onHistoryChartClick = {},
                onApsModeSelect = {},
                onAdjustmentClick = {},
                onNavigateToMealCorrectionBolus = {},
                isMealCorrectionBolusAllowed = true
            )
    }
}

@Preview(showBackground = true, name = "Recommendations - All Types")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Recommendations - Dark")
@Composable
fun DashboardRecommendationsPreview() {
    AppPreview {
        Column(modifier = Modifier.padding(16.dp)) {
            DashboardRecommendationsSection(
                activeRecommendations = ActiveRecommendations(
                    carbs = ApsRecommendation.Carbs(amountInGram = 20),
                    bolus = ApsRecommendation.Bolus(
                        amount = InsulinAmount(2.5),
                        correctionPart = InsulinAmount(1.5),
                        basalPart = InsulinAmount(1.0)
                    ),
                    tempBasal = ApsRecommendation.TempBasal(duration = Minutes.ofHours(2), percent = 150)
                ),
                onNavigateToMealCorrectionBolus = {},
                onNavigateToManualControl = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Recommendations - Carbs Only")
@Composable
fun DashboardCarbRecommendationPreview() {
    AppPreview {
        Column(modifier = Modifier.padding(16.dp)) {
            DashboardRecommendationsSection(
                activeRecommendations = ActiveRecommendations(
                    carbs = ApsRecommendation.Carbs(amountInGram = 15)
                ),
                onNavigateToMealCorrectionBolus = {},
                onNavigateToManualControl = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Active Alarm Banner - Critical")
@Composable
fun ActiveAlarmGroupBannerCriticalPreview() {
    AppPreview {
        Box(modifier = Modifier.padding(16.dp)) {
            ActiveAlarmGroupBanner(
                alarmGroup = ActiveAlarmGroup(
                    heroAlarms = listOf(ActiveAlarm.CriticalLowBg(BgValue.fromMgDl(55))),
                    otherAlarms = emptyList(),
                    highestSeverity = AlarmSeverity.CRITICAL,
                    primaryAlarm = ActiveAlarm.CriticalLowBg(BgValue.fromMgDl(55))
                ),
                onSnoozeAll = {},
                onBannerClick = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Active Alarm Banner - Warning")
@Composable
fun ActiveAlarmGroupBannerWarningPreview() {
    AppPreview {
        Box(modifier = Modifier.padding(16.dp)) {
            ActiveAlarmGroupBanner(
                alarmGroup = ActiveAlarmGroup(
                    heroAlarms = listOf(ActiveAlarm.LowBg(BgValue.fromMgDl(65))),
                    otherAlarms = listOf(ActiveAlarm.HighBg(BgValue.fromMgDl(250))),
                    highestSeverity = AlarmSeverity.WARNING,
                    primaryAlarm = ActiveAlarm.LowBg(BgValue.fromMgDl(65))
                ),
                onSnoozeAll = {},
                onBannerClick = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Snoozed Alarm Banner")
@Composable
fun SnoozedAlarmBannerPreview() {
    AppPreview {
        Box(modifier = Modifier.padding(16.dp)) {
            SnoozedAlarmBanner(
                alarmType = AlarmType.HIGH_BG,
                snoozedUntil = Timestamp.now().plusMinutes(30),
                onCancelSnooze = {}
            )
        }
    }
}