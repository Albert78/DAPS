package de.dh.daps.ui.screens.history

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.GlucoseUnit
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.core.aps.CoreInsight
import de.dh.daps.core.aps.CoreReasoning
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.FastScrollbar
import de.dh.daps.ui.common.composables.animateScrollToItemFast
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.formatters.LocalGlucoseUnit
import de.dh.daps.ui.common.formatters.carbsValue
import de.dh.daps.ui.common.formatters.crValue
import de.dh.daps.ui.common.formatters.formatDuration
import de.dh.daps.ui.common.formatters.glucoseValue
import de.dh.daps.ui.common.formatters.insulinValue
import de.dh.daps.ui.common.formatters.isfValue
import de.dh.daps.ui.common.theme.AppPreview
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import kotlin.math.abs
import de.dh.daps.common.R as CommonR

@Composable
fun CoreDecisionsList(
    insights: List<CoreInsight>,
    modifier: Modifier = Modifier,
    selectedTimestamp: Timestamp? = null,
    onInsightSelected: ((CoreInsight) -> Unit)? = null,
) {
    val coroutineScope = rememberCoroutineScope()
    val locale = LocalLocale.current.platformLocale
    val badgeFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("dd.MM. HH:00", locale)
    }

    val groupedEntries = remember(insights) {
        insights.groupBy { insight ->
            Instant.ofEpochMilli(insight.timestamp.ms)
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime()
                .truncatedTo(ChronoUnit.HOURS)
        }
    }
    val hoursList = remember(groupedEntries) {
        groupedEntries.keys.toList()
    }
    val hourHeaderIndices = remember(groupedEntries) {
        val map = mutableMapOf<LocalDateTime, Int>()
        var currentIndex = 0
        groupedEntries.forEach { (hour, entries) ->
            map[hour] = currentIndex
            currentIndex += 1 + entries.size
        }
        map
    }
    val itemIndexToHour = remember(groupedEntries) {
        val list = mutableListOf<LocalDateTime>()
        groupedEntries.forEach { (hour, entries) ->
            list.add(hour)
            entries.forEach { _ ->
                list.add(hour)
            }
        }
        list
    }
    val insightIndexMap = remember(groupedEntries) {
        val map = mutableMapOf<Long, Int>()
        var currentIndex = 0
        groupedEntries.forEach { (_, entries) ->
            currentIndex += 1
            entries.forEach { insight ->
                map[insight.timestamp.ms] = currentIndex
                currentIndex += 1
            }
        }
        map
    }

    val closestInsight = remember(selectedTimestamp, insights) {
        if (selectedTimestamp == null || insights.isEmpty()) null
        else {
            insights.minByOrNull { abs(it.timestamp.ms - selectedTimestamp.ms) }
        }
    }
    val selectedInsightTimestamp = closestInsight?.timestamp?.ms

    val listState = rememberLazyListState()

    LaunchedEffect(selectedInsightTimestamp) {
        if (selectedInsightTimestamp != null) {
            val targetIndex = insightIndexMap[selectedInsightTimestamp]
            if (targetIndex != null && targetIndex >= 0) {
                val layoutInfo = listState.layoutInfo
                val viewportHeight = layoutInfo.viewportSize.height
                val scrollOffset = -(viewportHeight / 3)
                listState.animateScrollToItemFast(
                    index = targetIndex,
                    scrollOffset = scrollOffset
                )
            }
        }
    }

    val centerInsightTimestamp by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2

            layoutInfo.visibleItemsInfo
                .filter { itemInfo -> itemInfo.key is Long }
                .minByOrNull { itemInfo ->
                    val itemCenter = itemInfo.offset + (itemInfo.size / 2)
                    abs(itemCenter - viewportCenter)
                }
                ?.key as? Long
        }
    }

    LaunchedEffect(centerInsightTimestamp, listState.isScrollInProgress) {
        if (listState.isScrollInProgress && centerInsightTimestamp != null) {
            val insight = insights.find { it.timestamp.ms == centerInsightTimestamp }
            if (insight != null) {
                onInsightSelected?.invoke(insight)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (insights.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.core_decisions_no_insights),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .contentScrollIndicator(
                        scrollableState = listState,
                        showTopGradient = false,
                        topIconPadding = 48.dp
                    )
            ) {
                groupedEntries.entries.forEachIndexed { index, (hour, entries) ->
                    val previousHour = if (index > 0) hoursList[index - 1] else null
                    val nextHour = if (index < hoursList.size - 1) hoursList[index + 1] else null

                    val onPreviousClick: (() -> Unit)? = previousHour?.let { targetHour ->
                        {
                            hourHeaderIndices[targetHour]?.let { targetIndex ->
                                coroutineScope.launch {
                                    listState.animateScrollToItemFast(targetIndex)
                                }
                            }
                        }
                    }

                    val onNextClick: (() -> Unit)? = nextHour?.let { targetHour ->
                        {
                            hourHeaderIndices[targetHour]?.let { targetIndex ->
                                coroutineScope.launch {
                                    listState.animateScrollToItemFast(targetIndex)
                                }
                            }
                        }
                    }

                    stickyHeader {
                        HourHeader(
                            hour = hour,
                            count = entries.size,
                            onPreviousHourClick = onPreviousClick,
                            onNextHourClick = onNextClick
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    items(entries, key = { it.timestamp.ms }) { insight ->
                        val isSelected = insight.timestamp.ms == selectedInsightTimestamp
                        InsightCard(
                            insight = insight,
                            isSelected = isSelected,
                            onClick = { onInsightSelected?.invoke(insight) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            FastScrollbar(
                listState = listState,
                getBadgeText = { index ->
                    itemIndexToHour.getOrNull(index)?.format(badgeFormatter)
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(top = 68.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
fun HourHeader(
    hour: LocalDateTime,
    count: Int,
    onPreviousHourClick: (() -> Unit)? = null,
    onNextHourClick: (() -> Unit)? = null
) {
    val locale = LocalLocale.current.platformLocale
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEEE, dd. MMMM yyyy", locale) }
    val timeFormatter = remember(locale) { DateTimeFormatter.ofPattern("HH:mm", locale) }

    val dateStr = remember(hour, dateFormatter) { hour.format(dateFormatter) }
    val startTimeStr = remember(hour, timeFormatter) { hour.format(timeFormatter) }
    val endTimeStr = remember(hour, timeFormatter) { hour.plusHours(1).format(timeFormatter) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$startTimeStr – $endTimeStr Uhr ($count)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onPreviousHourClick?.invoke() },
                    enabled = onPreviousHourClick != null
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = stringResource(id = R.string.cd_history_nav_previous_hour)
                    )
                }
                IconButton(
                    onClick = { onNextHourClick?.invoke() },
                    enabled = onNextHourClick != null
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(id = R.string.cd_history_nav_next_hour)
                    )
                }
            }
        }
    }
}

@Composable
fun InsightCard(
    insight: CoreInsight,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val locale = LocalLocale.current.platformLocale
    val dateTimeFormat = remember(locale) { SimpleDateFormat("HH:mm:ss", locale) }
    val glucoseUnit = LocalGlucoseUnit.current
    val unitStr = when (glucoseUnit) {
        GlucoseUnit.MG_DL -> stringResource(CommonR.string.glucose_unit_mgdl)
        GlucoseUnit.MMOL -> stringResource(CommonR.string.glucose_unit_mmol)
    }
    val devStr = when (glucoseUnit) {
        GlucoseUnit.MG_DL -> String.format(locale, "%+.1f", insight.deviationPerTick.mgdl)
        GlucoseUnit.MMOL -> String.format(locale, "%+.2f", insight.deviationPerTick.mmol)
    }

    val cardBorder = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else null

    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        CardDefaults.cardColors().containerColor
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable { onClick() } else Modifier
            ),
        border = cardBorder,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = dateTimeFormat.format(Date(insight.timestamp.ms)),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
                Spacer(Modifier.width(4.dp).weight(1f))
                Text(
                    text = insight.reasoning.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (insight.reasoning == CoreReasoning.INTERNAL_ERROR) Color.Red else MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                MetricItem(stringResource(id = R.string.core_insight_label_bg), "${glucoseValue(insight.bgFiltered, glucoseUnit)} ${stringResource(
                    CommonR.string.bg_raw_format, glucoseValue(insight.bgOriginal, glucoseUnit))}")
                Spacer(modifier = Modifier.width(16.dp))
                MetricItem(stringResource(id = R.string.core_insight_label_iob), insulinValue(insight.futureActiveInsulin))
                Spacer(modifier = Modifier.width(16.dp))
                MetricItem(stringResource(id = R.string.core_insight_label_cob), carbsValue(insight.futureActiveCarbs))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                MetricItem(stringResource(id = R.string.core_insight_label_pred_peak), "${glucoseValue(insight.predictedBgAtCorrection, glucoseUnit)} $unitStr")
                Spacer(modifier = Modifier.width(16.dp))
                MetricItem(stringResource(id = R.string.core_insight_label_dev), devStr)
                Spacer(modifier = Modifier.width(16.dp))
                MetricItem(stringResource(id = R.string.core_insight_label_target), "${glucoseValue(insight.targetBg, glucoseUnit)} $unitStr")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                MetricItem(stringResource(id = R.string.core_insight_label_isf), isfValue(insight.isf, glucoseUnit))
                Spacer(modifier = Modifier.width(16.dp))
                MetricItem(stringResource(id = R.string.core_insight_label_cr), crValue(insight.cr))
            }

            val actionText = when {
                insight.actionBolus != null && insight.actionBolus!! > InsulinAmount.ZERO -> {
                    stringResource(id = R.string.core_insight_action_bolus, insulinValue(insight.actionBolus))
                }
                insight.actionTempBasalPercent != null -> {
                    val durationText = insight.actionTempBasalDuration?.let { formatDuration(it) } ?: ""
                    stringResource(
                        id = R.string.core_insight_action_temp_basal,
                        insight.actionTempBasalPercent!!,
                        durationText
                    )
                }
                else -> null
            }

            actionText?.let {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 0.5.dp)
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
fun MetricItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.8f)
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

fun createSampleCoreInsights(baseTimeMs: Long = System.currentTimeMillis()): List<CoreInsight> {
    return listOf(
        CoreInsight(
            timestamp = Timestamp(baseTimeMs - 5 * 60 * 1000L),
            bgOriginal = BgValue.fromMgDl(145),
            bgFiltered = BgValue.fromMgDl(142),
            deviationPerTick = BgDelta.fromMgDl(3.5),
            futureActiveInsulin = InsulinAmount(1.2),
            futureActiveCarbs = 25.0,
            predictedBgAtCorrection = BgValue.fromMgDl(160),
            targetBg = BgValue.fromMgDl(100),
            isf = BgDelta.fromMgDl(40.0),
            cr = 10.0,
            actionBolus = InsulinAmount(1.5),
            actionTempBasalPercent = null,
            actionTempBasalDuration = null,
            reasoning = CoreReasoning.MEAL_OR_CORRECTION_BOLUS
        ),
        CoreInsight(
            timestamp = Timestamp(baseTimeMs - 20 * 60 * 1000L),
            bgOriginal = BgValue.fromMgDl(130),
            bgFiltered = BgValue.fromMgDl(128),
            deviationPerTick = BgDelta.fromMgDl(1.8),
            futureActiveInsulin = InsulinAmount(2.1),
            futureActiveCarbs = 30.0,
            predictedBgAtCorrection = BgValue.fromMgDl(140),
            targetBg = BgValue.fromMgDl(100),
            isf = BgDelta.fromMgDl(40.0),
            cr = 10.0,
            actionBolus = null,
            actionTempBasalPercent = 140,
            actionTempBasalDuration = Minutes(30),
            reasoning = CoreReasoning.NORMAL_CONDITION_SAFETY_BASAL
        ),
        CoreInsight(
            timestamp = Timestamp(baseTimeMs - 65 * 60 * 1000L),
            bgOriginal = BgValue.fromMgDl(110),
            bgFiltered = BgValue.fromMgDl(108),
            deviationPerTick = BgDelta.fromMgDl(-1.2),
            futureActiveInsulin = InsulinAmount(2.8),
            futureActiveCarbs = 0.0,
            predictedBgAtCorrection = BgValue.fromMgDl(85),
            targetBg = BgValue.fromMgDl(100),
            isf = BgDelta.fromMgDl(40.0),
            cr = 10.0,
            actionBolus = null,
            actionTempBasalPercent = 50,
            actionTempBasalDuration = Minutes(30),
            reasoning = CoreReasoning.LOW_PREDICTED_LOW_BASAL
        ),
        CoreInsight(
            timestamp = Timestamp(baseTimeMs - 125 * 60 * 1000L),
            bgOriginal = BgValue.fromMgDl(75),
            bgFiltered = BgValue.fromMgDl(76),
            deviationPerTick = BgDelta.fromMgDl(-2.5),
            futureActiveInsulin = InsulinAmount(0.8),
            futureActiveCarbs = 0.0,
            predictedBgAtCorrection = BgValue.fromMgDl(62),
            targetBg = BgValue.fromMgDl(100),
            isf = BgDelta.fromMgDl(40.0),
            cr = 10.0,
            actionBolus = null,
            actionTempBasalPercent = 0,
            actionTempBasalDuration = Minutes(30),
            reasoning = CoreReasoning.LOW_PREDICTED_CARBS_SUGGESTION
        )
    )
}

@Preview(showBackground = true, name = "Core Decisions List - Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Core Decisions List - Dark Mode")
@Composable
fun CoreDecisionsListPreview() {
    AppPreview {
        CoreDecisionsList(
            insights = createSampleCoreInsights()
        )
    }
}

@Preview(showBackground = true, name = "Core Decisions List - Empty")
@Composable
fun CoreDecisionsListEmptyPreview() {
    AppPreview {
        CoreDecisionsList(
            insights = emptyList()
        )
    }
}