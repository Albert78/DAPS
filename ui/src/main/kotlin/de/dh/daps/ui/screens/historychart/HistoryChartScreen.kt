package de.dh.daps.ui.screens.historychart

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.core.aps.CoreInsight
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.formatters.LocalCarbsUnit
import de.dh.daps.ui.common.formatters.LocalGlucoseUnit
import de.dh.daps.ui.common.formatters.shortDate
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.controls.historychart.HistoryChart
import de.dh.daps.ui.controls.historychart.HistoryChartData
import de.dh.daps.ui.controls.historychart.HistoryChartState
import de.dh.daps.ui.controls.historychart.HistoryOverviewChart
import de.dh.daps.ui.controls.historychart.HistoryViewportState
import de.dh.daps.ui.controls.historychart.ImpactCurvesConfig
import de.dh.daps.ui.controls.historychart.InsulinBarsConfig
import de.dh.daps.ui.controls.historychart.MealBarsConfig
import de.dh.daps.ui.controls.historychart.SelectionConfig
import de.dh.daps.ui.controls.historychart.TargetRangeConfig
import de.dh.daps.ui.controls.historychart.createSampleReadings
import de.dh.daps.ui.controls.historychart.rememberHistoryChartState
import kotlinx.coroutines.launch
import kotlin.math.abs
import de.dh.daps.common.R as CommonR

@Composable
fun HistoryChartScreen(
    historyChartViewModel: HistoryChartViewModel,
    onNavigateUp: () -> Unit = {},
) {
    val historyUiState by historyChartViewModel.historyUiState.collectAsState()

    HistoryChartContent(
        historyUiState = historyUiState,
        onNavigateUp = onNavigateUp,
        onPreviousDayClick = { historyChartViewModel.navigatePreviousDay() },
        onNextDayClick = { historyChartViewModel.navigateNextDay() },
        onShowBarsChanged = historyChartViewModel::setShowBars,
        onShowBasalInsulinChanged = historyChartViewModel::setShowBasalInsulin,
        onShowImpactCurvesChanged = historyChartViewModel::setShowImpactCurves,
        onShowListsChanged = historyChartViewModel::setShowLists
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryChartContent(
    historyUiState: HistoryUiState,
    onNavigateUp: () -> Unit = {},
    onPreviousDayClick: () -> Unit = {},
    onNextDayClick: () -> Unit = {},
    onShowBarsChanged: (Boolean) -> Unit = {},
    onShowBasalInsulinChanged: (Boolean) -> Unit = {},
    onShowImpactCurvesChanged: (Boolean) -> Unit = {},
    onShowListsChanged: (Boolean) -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showDisplaySettingsDialog by rememberSaveable { mutableStateOf(value = false) }
    var isRestoring by remember(historyUiState.dayOffset, isLandscape) { mutableStateOf(true) }

    var viewportState by rememberSaveable(historyUiState.dayOffset, stateSaver = HistoryViewportState.Saver) {
        mutableStateOf(HistoryViewportState())
    }

    val handleTimestampSelected: (Timestamp) -> Unit = remember(historyUiState.dataSignature) {
        { timestamp ->
            val closestInsight = historyUiState.coreInsights.minByOrNull { abs(it.timestamp.ms - timestamp.ms) }
            val selected = if (closestInsight != null && abs(closestInsight.timestamp.ms - timestamp.ms) <= 15 * 60 * 1000L) {
                closestInsight.timestamp
            } else {
                timestamp
            }
            viewportState = viewportState.copy(selectedTimestamp = selected, centerTimestamp = selected)
        }
    }

    val initialShowHours = remember(historyUiState.dayOffset, isLandscape) {
        viewportState.visibleSpanHours ?: (if (isLandscape) 8.0 else HistoryChartData.INITIAL_SHOW_HOURS)
    }
    val chartState = key(historyUiState.dayOffset, isLandscape) {
        rememberHistoryChartState(initialShowHours = initialShowHours)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isLandscape) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.history_screen_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            DateRangeHeader(
                                startTimestamp = Timestamp(historyUiState.startTimestampMs),
                                endTimestamp = Timestamp(historyUiState.endTimestampMs),
                                onPreviousDayClick = onPreviousDayClick,
                                onNextDayClick = onNextDayClick,
                                canNavigatePrevious = historyUiState.canNavigatePrevious,
                                canNavigateNext = historyUiState.canNavigateNext,
                                modifier = Modifier.wrapContentWidth()
                            )
                        }
                    } else {
                        screenTitle(stringResource(id = R.string.history_screen_title))()
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(id = CommonR.string.cd_navigate_up)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showDisplaySettingsDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(id = R.string.history_display_settings_dialog_title)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (historyUiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                val effectiveInsulinApplications = remember(historyUiState.insulinApplications, historyUiState.showBasalInsulin) {
                    if (historyUiState.showBasalInsulin) {
                        historyUiState.insulinApplications
                    } else {
                        historyUiState.insulinApplications.filter { !it.basal }
                    }
                }

                val glucoseUnit = LocalGlucoseUnit.current
                val carbsUnit = LocalCarbsUnit.current
                val diagramData = remember(historyUiState.dataSignature, glucoseUnit, carbsUnit) {
                    HistoryChartData.create(
                        readings = historyUiState.readings,
                        glucoseUnit = glucoseUnit,
                        carbsUnit = carbsUnit,
                        insulinApplications = effectiveInsulinApplications,
                        meals = historyUiState.meals,
                        isLatestDay = historyUiState.isLatestDay,
                        endTimestampMs = historyUiState.endTimestampMs
                    )
                }

                val currentVisibleRange = chartState.visibleRange
                LaunchedEffect(currentVisibleRange, diagramData?.baseTimestamp, isRestoring) {
                    if (!isRestoring) {
                        diagramData?.baseTimestamp?.let { baseTs ->
                            val newCenter = chartState.getCenterTimestamp(baseTs)
                            val newSpan = chartState.getVisibleSpanHours()
                            if (newCenter != null) {
                                if (viewportState.centerTimestamp == null ||
                                    abs(viewportState.centerTimestamp!!.ms - newCenter.ms) > 30_000 ||
                                    viewportState.visibleSpanHours == null ||
                                    abs(viewportState.visibleSpanHours!! - newSpan) > 0.05
                                ) {
                                    viewportState = viewportState.copy(
                                        centerTimestamp = newCenter,
                                        visibleSpanHours = newSpan
                                    )
                                }
                            }
                        }
                    }
                }

                LaunchedEffect(viewportState.selectedTimestamp, historyUiState.dayOffset, isLandscape, chartState.layerWidth) {
                    diagramData?.let { data ->
                        if (chartState.layerWidth > 0f) {
                            val target = viewportState.targetCenter
                            if (target != null) {
                                val isAlreadyVisible = chartState.isTimestampVisible(target, data.baseTimestamp)
                                if (!isAlreadyVisible || isRestoring) {
                                    chartState.scrollToCenter(target, data.baseTimestamp)
                                }
                            } else if (isRestoring) {
                                val targetTimestamp = if (historyUiState.isLatestDay) {
                                    Timestamp.now()
                                } else {
                                    historyUiState.readings.lastOrNull()?.timestamp
                                        ?: Timestamp(historyUiState.endTimestampMs)
                                }
                                chartState.scrollToTimestamp(
                                    timestamp = targetTimestamp,
                                    baseTimestamp = data.baseTimestamp,
                                    positionRatio = 0.75
                                )
                            }
                            isRestoring = false
                        }
                    }
                }

                if (isLandscape) {
                    HistoryLandscapeContent(
                        historyUiState = historyUiState,
                        effectiveInsulinApplications = effectiveInsulinApplications,
                        diagramData = diagramData,
                        chartState = chartState,
                        selectedTimestamp = viewportState.selectedTimestamp,
                        onTimestampSelected = handleTimestampSelected,
                        onInsightSelected = { insight ->
                            viewportState = viewportState.copy(
                                selectedTimestamp = insight.timestamp,
                                centerTimestamp = insight.timestamp
                            )
                        }
                    )
                } else {
                    HistoryPortraitContent(
                        historyUiState = historyUiState,
                        effectiveInsulinApplications = effectiveInsulinApplications,
                        diagramData = diagramData,
                        chartState = chartState,
                        onPreviousDayClick = onPreviousDayClick,
                        onNextDayClick = onNextDayClick,
                        selectedTimestamp = viewportState.selectedTimestamp,
                        onTimestampSelected = handleTimestampSelected,
                        onInsightSelected = { insight ->
                            viewportState = viewportState.copy(
                                selectedTimestamp = insight.timestamp,
                                centerTimestamp = insight.timestamp
                            )
                        }
                    )
                }
            }
        }

        if (showDisplaySettingsDialog) {
            HistoryDisplaySettingsDialog(
                showBars = historyUiState.showBars,
                onShowBarsChanged = onShowBarsChanged,
                showBasalInsulin = historyUiState.showBasalInsulin,
                onShowBasalInsulinChanged = onShowBasalInsulinChanged,
                showImpactCurves = historyUiState.showImpactCurves,
                onShowImpactCurvesChanged = onShowImpactCurvesChanged,
                showLists = historyUiState.showLists,
                onShowListsChanged = onShowListsChanged,
                onDismissRequest = { showDisplaySettingsDialog = false }
            )
        }
    }
}

@Composable
fun HistoryDisplaySettingsDialog(
    showBars: Boolean,
    onShowBarsChanged: (Boolean) -> Unit,
    showBasalInsulin: Boolean,
    onShowBasalInsulinChanged: (Boolean) -> Unit,
    showImpactCurves: Boolean,
    onShowImpactCurvesChanged: (Boolean) -> Unit,
    showLists: Boolean,
    onShowListsChanged: (Boolean) -> Unit,
    onDismissRequest: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (isLandscape) {
        HistoryDisplaySettingsLandscapeContent(
            showBars = showBars,
            onShowBarsChanged = onShowBarsChanged,
            showBasalInsulin = showBasalInsulin,
            onShowBasalInsulinChanged = onShowBasalInsulinChanged,
            showImpactCurves = showImpactCurves,
            onShowImpactCurvesChanged = onShowImpactCurvesChanged,
            showLists = showLists,
            onShowListsChanged = onShowListsChanged,
            onDismissRequest = onDismissRequest
        )
    } else {
        HistoryDisplaySettingsPortraitContent(
            showBars = showBars,
            onShowBarsChanged = onShowBarsChanged,
            showBasalInsulin = showBasalInsulin,
            onShowBasalInsulinChanged = onShowBasalInsulinChanged,
            showImpactCurves = showImpactCurves,
            onShowImpactCurvesChanged = onShowImpactCurvesChanged,
            showLists = showLists,
            onShowListsChanged = onShowListsChanged,
            onDismissRequest = onDismissRequest
        )
    }
}

@Composable
private fun HistoryDisplaySettingsPortraitContent(
    showBars: Boolean,
    onShowBarsChanged: (Boolean) -> Unit,
    showBasalInsulin: Boolean,
    onShowBasalInsulinChanged: (Boolean) -> Unit,
    showImpactCurves: Boolean,
    onShowImpactCurvesChanged: (Boolean) -> Unit,
    showLists: Boolean,
    onShowListsChanged: (Boolean) -> Unit,
    onDismissRequest: () -> Unit
) {
    AppAlertDialog(
        titleText = stringResource(id = R.string.history_display_settings_dialog_title),
        confirmButtonText = stringResource(id = R.string.history_display_settings_close),
        onConfirm = onDismissRequest,
        dismissButtonText = null,
        onDismissRequest = onDismissRequest,
        content = {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .contentScrollIndicator(scrollState)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(id = R.string.history_display_settings_group_chart),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    DisplaySettingToggle(
                        label = stringResource(id = R.string.history_display_settings_show_bars),
                        checked = showBars,
                        onCheckedChange = onShowBarsChanged
                    )
                    DisplaySettingToggle(
                        label = stringResource(id = R.string.history_display_settings_show_impact_curves),
                        checked = showImpactCurves,
                        onCheckedChange = onShowImpactCurvesChanged
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(id = R.string.history_display_settings_group_filter),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    DisplaySettingToggle(
                        label = stringResource(id = R.string.history_display_settings_show_basal_insulin),
                        checked = showBasalInsulin,
                        onCheckedChange = onShowBasalInsulinChanged
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(id = R.string.history_display_settings_group_views),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    DisplaySettingToggle(
                        label = stringResource(id = R.string.history_display_settings_show_core_insights),
                        checked = showLists,
                        onCheckedChange = onShowListsChanged
                    )
                }
            }
        }
    )
}

@Composable
private fun HistoryDisplaySettingsLandscapeContent(
    showBars: Boolean,
    onShowBarsChanged: (Boolean) -> Unit,
    showBasalInsulin: Boolean,
    onShowBasalInsulinChanged: (Boolean) -> Unit,
    showImpactCurves: Boolean,
    onShowImpactCurvesChanged: (Boolean) -> Unit,
    showLists: Boolean,
    onShowListsChanged: (Boolean) -> Unit,
    onDismissRequest: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 680.dp)
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(id = R.string.history_display_settings_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(id = R.string.history_display_settings_close)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .contentScrollIndicator(scrollState)
                    .verticalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.history_display_settings_group_chart),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    DisplaySettingToggle(
                        label = stringResource(id = R.string.history_display_settings_show_bars),
                        checked = showBars,
                        onCheckedChange = onShowBarsChanged
                    )
                    DisplaySettingToggle(
                        label = stringResource(id = R.string.history_display_settings_show_impact_curves),
                        checked = showImpactCurves,
                        onCheckedChange = onShowImpactCurvesChanged
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(id = R.string.history_display_settings_group_filter),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    DisplaySettingToggle(
                        label = stringResource(id = R.string.history_display_settings_show_basal_insulin),
                        checked = showBasalInsulin,
                        onCheckedChange = onShowBasalInsulinChanged
                    )
                }

                VerticalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.height(140.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.history_display_settings_group_views),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    DisplaySettingToggle(
                        label = stringResource(id = R.string.history_display_settings_show_core_insights),
                        checked = showLists,
                        onCheckedChange = onShowListsChanged
                    )
                }
            }
        }
    }
}

@Composable
private fun DisplaySettingToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (enabled) {
                    Modifier.clickable { onCheckedChange(!checked) }
                } else {
                    Modifier
                }
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            },
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled
        )
    }
}

@Composable
fun DateRangeHeader(
    startTimestamp: Timestamp,
    endTimestamp: Timestamp,
    onPreviousDayClick: () -> Unit,
    onNextDayClick: () -> Unit,
    canNavigatePrevious: Boolean,
    canNavigateNext: Boolean,
    modifier: Modifier = Modifier
) {
    val startDateStr = shortDate(startTimestamp)
    val endDateStr = shortDate(endTimestamp)

    val rangeText = remember(startDateStr, endDateStr) {
        if (startDateStr.isNotEmpty() && endDateStr.isNotEmpty()) {
            if (startDateStr == endDateStr) {
                startDateStr
            } else {
                "$startDateStr - $endDateStr"
            }
        } else {
            endDateStr.ifEmpty { startDateStr }
        }
    }

    Row(
        modifier = modifier
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPreviousDayClick,
            enabled = canNavigatePrevious
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(id = R.string.cd_history_nav_previous_day)
            )
        }

        Text(
            text = rangeText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        IconButton(
            onClick = onNextDayClick,
            enabled = canNavigateNext
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(id = R.string.cd_history_nav_next_day)
            )
        }
    }
}

@Composable
private fun HistoryPortraitContent(
    historyUiState: HistoryUiState,
    effectiveInsulinApplications: List<InsulinApplication>,
    diagramData: HistoryChartData?,
    chartState: HistoryChartState,
    onPreviousDayClick: () -> Unit,
    onNextDayClick: () -> Unit,
    selectedTimestamp: Timestamp?,
    onTimestampSelected: (Timestamp) -> Unit,
    onInsightSelected: (CoreInsight) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize()
    ) {
        DateRangeHeader(
            startTimestamp = Timestamp(historyUiState.startTimestampMs),
            endTimestamp = Timestamp(historyUiState.endTimestampMs),
            onPreviousDayClick = onPreviousDayClick,
            onNextDayClick = onNextDayClick,
            canNavigatePrevious = historyUiState.canNavigatePrevious,
            canNavigateNext = historyUiState.canNavigateNext,
            modifier = Modifier.fillMaxWidth()
        )

        if (diagramData != null) {
            HistoryChart(
                data = diagramData,
                state = chartState,
                targetRangeConfig = TargetRangeConfig.defaultFor(diagramData.glucoseUnit),
                impactCurvesConfig = ImpactCurvesConfig(
                    showInsulin = historyUiState.showImpactCurves,
                    showCarbs = historyUiState.showImpactCurves
                ),
                mealBarsConfig = MealBarsConfig(
                    showMealBars = historyUiState.showBars,
                    meals = historyUiState.meals
                ),
                insulinBarsConfig = InsulinBarsConfig(
                    showInsulinBars = historyUiState.showBars,
                    applications = effectiveInsulinApplications
                ),
                selectionConfig = if (historyUiState.showLists) SelectionConfig(
                    selectedTimestamp = selectedTimestamp,
                    onTimestampSelected = onTimestampSelected
                ) else null,
                modifier = if (historyUiState.showLists) Modifier.height(200.dp) else Modifier.weight(1.0f)
            )

            if (historyUiState.showLists) {
                HistoryListsPager(
                    historyUiState = historyUiState,
                    effectiveInsulinApplications = effectiveInsulinApplications,
                    selectedTimestamp = selectedTimestamp,
                    onTimestampSelected = onTimestampSelected,
                    onInsightSelected = onInsightSelected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 16.dp)
                )
            } else {
                HistoryOverviewChart(
                    data = diagramData,
                    state = chartState,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.history_no_data),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HistoryLandscapeContent(
    historyUiState: HistoryUiState,
    effectiveInsulinApplications: List<InsulinApplication>,
    diagramData: HistoryChartData?,
    chartState: HistoryChartState,
    selectedTimestamp: Timestamp?,
    onTimestampSelected: (Timestamp) -> Unit,
    onInsightSelected: (CoreInsight) -> Unit,
    modifier: Modifier = Modifier
) {
    if (diagramData != null) {
        if (historyUiState.showLists) {
            Row(
                modifier = modifier.fillMaxSize()
            ) {
                HistoryChart(
                    data = diagramData,
                    state = chartState,
                    targetRangeConfig = TargetRangeConfig.defaultFor(diagramData.glucoseUnit),
                    impactCurvesConfig = ImpactCurvesConfig(
                        showInsulin = historyUiState.showImpactCurves,
                        showCarbs = historyUiState.showImpactCurves
                    ),
                    mealBarsConfig = MealBarsConfig(
                        showMealBars = historyUiState.showBars,
                        meals = historyUiState.meals
                    ),
                    insulinBarsConfig = InsulinBarsConfig(
                        showInsulinBars = historyUiState.showBars,
                        applications = effectiveInsulinApplications
                    ),
                    selectionConfig = SelectionConfig(
                        selectedTimestamp = selectedTimestamp,
                        onTimestampSelected = onTimestampSelected
                    ),
                    modifier = Modifier
                        .weight(2f)
                        .fillMaxHeight()
                )

                HistoryListsPager(
                    historyUiState = historyUiState,
                    effectiveInsulinApplications = effectiveInsulinApplications,
                    selectedTimestamp = selectedTimestamp,
                    onTimestampSelected = onTimestampSelected,
                    onInsightSelected = onInsightSelected,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = modifier.fillMaxSize()
            ) {
                HistoryChart(
                    data = diagramData,
                    state = chartState,
                    targetRangeConfig = TargetRangeConfig.defaultFor(diagramData.glucoseUnit),
                    impactCurvesConfig = ImpactCurvesConfig(
                        showInsulin = historyUiState.showImpactCurves,
                        showCarbs = historyUiState.showImpactCurves
                    ),
                    mealBarsConfig = MealBarsConfig(
                        showMealBars = historyUiState.showBars,
                        meals = historyUiState.meals
                    ),
                    insulinBarsConfig = InsulinBarsConfig(
                        showInsulinBars = historyUiState.showBars,
                        applications = effectiveInsulinApplications
                    ),
                    selectionConfig = null,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(id = R.string.history_no_data),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HistoryListsPager(
    historyUiState: HistoryUiState,
    effectiveInsulinApplications: List<InsulinApplication>,
    selectedTimestamp: Timestamp?,
    onTimestampSelected: (Timestamp) -> Unit,
    onInsightSelected: (CoreInsight) -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0) { 2 }

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = pagerState.currentPage == 0,
                onClick = {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(0)
                    }
                },
                text = {
                    Text(
                        text = stringResource(id = R.string.history_tab_insights),
                        style = MaterialTheme.typography.titleSmall.copy(
                            hyphens = Hyphens.Auto
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            )
            Tab(
                selected = pagerState.currentPage == 1,
                onClick = {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(1)
                    }
                },
                text = {
                    Text(
                        text = stringResource(id = R.string.history_tab_treatments),
                        style = MaterialTheme.typography.titleSmall.copy(
                            hyphens = Hyphens.Auto
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            when (page) {
                0 -> {
                    CoreDecisionsList(
                        insights = historyUiState.coreInsights,
                        selectedTimestamp = selectedTimestamp,
                        onInsightSelected = onInsightSelected,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                1 -> {
                    TreatmentsList(
                        meals = historyUiState.meals,
                        insulinApplications = effectiveInsulinApplications,
                        selectedTimestamp = selectedTimestamp,
                        onTreatmentSelected = onTimestampSelected,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

fun createSampleHistoryUiState(
    size: Int = 120,
    minsInterval: Short = 5,
    base: Double = 120.0,
    amplitude: Double = 20.0,
    noiseFactor: Double = 2.0,
    dayOffset: Int = 0,
    showLists: Boolean = true,
    showBars: Boolean = true,
    showBasalInsulin: Boolean = true,
    showImpactCurves: Boolean = true
): HistoryUiState {
    val readings = createSampleReadings(
        size = size,
        minsInterval = minsInterval,
        base = base,
        amplitude = amplitude,
        noiseFactor = noiseFactor
    )
    val now = System.currentTimeMillis()
    val endMs = now - dayOffset * 24 * 3600 * 1000L
    val startMs = endMs - 25 * 3600 * 1000L
    return HistoryUiState(
        isLoading = false,
        isError = false,
        readings = readings,
        coreInsights = if (showLists) createSampleCoreInsights(endMs) else emptyList(),
        showLists = showLists,
        showBars = showBars,
        showBasalInsulin = showBasalInsulin,
        showImpactCurves = showImpactCurves,
        dayOffset = dayOffset,
        startTimestampMs = startMs,
        endTimestampMs = endMs,
        canNavigatePrevious = true,
        canNavigateNext = dayOffset > 0,
        isLatestDay = dayOffset == 0
    )
}

@Preview(name = "Portrait with Insights", showBackground = true)
@Composable
fun HistoryChartScreenPortraitWithInsightsPreview() {
    AppPreview {
        HistoryChartContent(
            historyUiState = createSampleHistoryUiState(showLists = true)
        )
    }
}

@Preview(name = "Portrait with Overview Bar", showBackground = true)
@Composable
fun HistoryChartScreenPortraitWithOverviewPreview() {
    AppPreview {
        HistoryChartContent(
            historyUiState = createSampleHistoryUiState(showLists = false)
        )
    }
}

@Preview(name = "Landscape with Insights", showBackground = true, device = "spec:parent=pixel_5,orientation=landscape")
@Composable
fun HistoryChartScreenLandscapeWithInsightsPreview() {
    AppPreview {
        HistoryChartContent(
            historyUiState = createSampleHistoryUiState(showLists = true)
        )
    }
}

@Preview(name = "Landscape Full Width", showBackground = true, device = "spec:parent=pixel_5,orientation=landscape")
@Composable
fun HistoryChartScreenLandscapeFullWidthPreview() {
    AppPreview {
        HistoryChartContent(
            historyUiState = createSampleHistoryUiState(showLists = false)
        )
    }
}

@Preview(name = "Display Settings Dialog - Portrait", showBackground = true, showSystemUi = true)
@Composable
fun HistoryDisplaySettingsDialogPortraitPreview() {
    AppPreview {
        HistoryDisplaySettingsPortraitContent(
            showBars = true,
            onShowBarsChanged = {},
            showBasalInsulin = true,
            onShowBasalInsulinChanged = {},
            showImpactCurves = true,
            onShowImpactCurvesChanged = {},
            showLists = true,
            onShowListsChanged = {},
            onDismissRequest = {}
        )
    }
}

@Preview(name = "Display Settings Dialog - Landscape", showBackground = true, showSystemUi = true, device = "spec:parent=pixel_5,orientation=landscape")
@Composable
fun HistoryDisplaySettingsDialogLandscapePreview() {
    AppPreview {
        HistoryDisplaySettingsLandscapeContent(
            showBars = true,
            onShowBarsChanged = {},
            showBasalInsulin = true,
            onShowBasalInsulinChanged = {},
            showImpactCurves = true,
            onShowImpactCurvesChanged = {},
            showLists = true,
            onShowListsChanged = {},
            onDismissRequest = {}
        )
    }
}