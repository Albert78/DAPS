package de.dh.daps.ui.screens.history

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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.formatters.LocalCarbsUnit
import de.dh.daps.ui.common.formatters.LocalGlucoseUnit
import de.dh.daps.ui.common.formatters.shortDate
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.controls.history.BgHistoryChart
import de.dh.daps.ui.controls.history.BgHistoryChartState
import de.dh.daps.ui.controls.history.BgOverviewChart
import de.dh.daps.ui.controls.history.HistoryDiagramData
import de.dh.daps.ui.controls.history.createSampleReadings
import de.dh.daps.ui.controls.history.rememberBgHistoryChartState

@Composable
fun HistoryScreen(
    historyViewModel: HistoryViewModel
) {
    val historyUiState by historyViewModel.historyUiState.collectAsState()

    HistoryContent(
        historyUiState = historyUiState,
        onPreviousDayClick = { historyViewModel.navigatePreviousDay() },
        onNextDayClick = { historyViewModel.navigateNextDay() }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryContent(
    historyUiState: HistoryUiState,
    onPreviousDayClick: () -> Unit = {},
    onNextDayClick: () -> Unit = {}
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val initialShowHours = if (isLandscape) {
        HistoryDiagramData.INITIAL_SHOW_HOURS_LANDSCAPE
    } else {
        HistoryDiagramData.INITIAL_SHOW_HOURS_PORTRAIT
    }
    val chartState = key(historyUiState.dayOffset, isLandscape) {
        rememberBgHistoryChartState(initialShowHours = initialShowHours)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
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
                scrollBehavior = scrollBehavior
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
                val glucoseUnit = LocalGlucoseUnit.current
                val carbsUnit = LocalCarbsUnit.current
                val diagramData = HistoryDiagramData.create(
                    readings = historyUiState.readings,
                    glucoseUnit = glucoseUnit,
                    carbsUnit = carbsUnit,
                    insulinApplications = historyUiState.insulinApplications,
                    meals = historyUiState.meals,
                    isLatestDay = historyUiState.isLatestDay,
                    endTimestampMs = historyUiState.endTimestampMs
                )

                if (isLandscape) {
                    HistoryLandscapeContent(
                        diagramData = diagramData,
                        chartState = chartState
                    )
                } else {
                    HistoryPortraitContent(
                        historyUiState = historyUiState,
                        diagramData = diagramData,
                        chartState = chartState,
                        onPreviousDayClick = onPreviousDayClick,
                        onNextDayClick = onNextDayClick
                    )
                }
            }
        }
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
            .padding(horizontal = 8.dp, vertical = 4.dp),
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
    diagramData: HistoryDiagramData?,
    chartState: BgHistoryChartState,
    onPreviousDayClick: () -> Unit,
    onNextDayClick: () -> Unit,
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
            BgHistoryChart(
                diagramData = diagramData,
                showMarkers = true,
                controlledState = chartState,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.height(16.dp))
            BgOverviewChart(
                diagramData = diagramData,
                state = chartState,
                modifier = Modifier.padding(bottom = 16.dp)
            )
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
    diagramData: HistoryDiagramData?,
    chartState: BgHistoryChartState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize()
    ) {
        if (diagramData != null) {
            BgHistoryChart(
                diagramData = diagramData,
                showMarkers = true,
                controlledState = chartState,
                modifier = Modifier.weight(1f)
            )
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

fun createSampleHistoryUiState(
    size: Int = 120,
    minsInterval: Short = 5,
    base: Double = 120.0,
    amplitude: Double = 20.0,
    noiseFactor: Double = 2.0,
    dayOffset: Int = 0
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
        dayOffset = dayOffset,
        startTimestampMs = startMs,
        endTimestampMs = endMs,
        canNavigatePrevious = true,
        canNavigateNext = dayOffset > 0,
        isLatestDay = dayOffset == 0
    )
}

@Preview(name = "Portrait", showBackground = true)
@Composable
fun HistoryScreenPortraitPreview() {
    AppPreview {
        HistoryContent(
            historyUiState = createSampleHistoryUiState()
        )
    }
}

@Preview(name = "Landscape", showBackground = true, device = "spec:parent=pixel_5,orientation=landscape")
@Composable
fun HistoryScreenLandscapePreview() {
    AppPreview {
        HistoryContent(
            historyUiState = createSampleHistoryUiState()
        )
    }
}