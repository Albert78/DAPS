package de.dh.daps.ui.screens.historychart

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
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
import de.dh.daps.core.aps.displayName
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
import java.text.SimpleDateFormat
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
    val locale = LocalLocale.current.platformLocale
    val badgeFormatter = remember(locale) {
        SimpleDateFormat("HH:mm", locale)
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
            val targetIndex = insights.indexOfFirst { it.timestamp.ms == selectedInsightTimestamp }
            if (targetIndex >= 0) {
                val layoutInfo = listState.layoutInfo
                val viewportHeight = layoutInfo.viewportSize.height
                val visibleItem = layoutInfo.visibleItemsInfo.find { it.index == targetIndex }
                val itemHeight = visibleItem?.size // Correct size, not available yet if item is outside view
                    ?: layoutInfo.visibleItemsInfo.firstOrNull()?.size // Fall back to size of visible item; the items are similar in size
                    ?: (viewportHeight / 2) // Final fallback
                val scrollOffset = -(viewportHeight / 2 - itemHeight / 2)
                listState.animateScrollToItemFast(
                    index = targetIndex,
                    scrollOffset = scrollOffset
                )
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
            val getBadgeText: (Int) -> String? = remember(insights, badgeFormatter) {
                { index ->
                    insights.getOrNull(index)?.let { insight ->
                        badgeFormatter.format(Date(insight.timestamp.ms))
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .contentScrollIndicator(
                        scrollableState = listState
                    )
            ) {
                items(insights, key = { it.timestamp.ms }) { insight ->
                    val isSelected = insight.timestamp.ms == selectedInsightTimestamp
                    val onClick = remember(insight, onInsightSelected) {
                        if (onInsightSelected != null) {
                            { onInsightSelected(insight) }
                        } else null
                    }
                    InsightCard(
                        insight = insight,
                        isSelected = isSelected,
                        onClick = onClick,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            FastScrollbar(
                listState = listState,
                getBadgeText = getBadgeText,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(top = 68.dp, bottom = 8.dp)
            )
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
    val dateTimeFormat = remember(locale) { SimpleDateFormat("HH:mm", locale) }
    val glucoseUnit = LocalGlucoseUnit.current
    val unitMgDl = stringResource(CommonR.string.glucose_unit_mgdl)
    val unitMmol = stringResource(CommonR.string.glucose_unit_mmol)
    val unitStr = remember(glucoseUnit, unitMgDl, unitMmol) {
        when (glucoseUnit) {
            GlucoseUnit.MG_DL -> unitMgDl
            GlucoseUnit.MMOL -> unitMmol
        }
    }
    val devStr = when (glucoseUnit) {
        GlucoseUnit.MG_DL -> String.format(locale, "%+.1f", insight.deviationPerTick.mgdl)
        GlucoseUnit.MMOL -> String.format(locale, "%+.2f", insight.deviationPerTick.mmol)
    }

    val secondaryColor = MaterialTheme.colorScheme.secondary
    val secondaryContainerColor = MaterialTheme.colorScheme.secondaryContainer
    val defaultContainerColor = CardDefaults.cardColors().containerColor

    val cardBorder = remember(isSelected, secondaryColor) {
        if (isSelected) {
            BorderStroke(2.dp, secondaryColor)
        } else null
    }

    val containerColor = remember(isSelected, secondaryContainerColor, defaultContainerColor) {
        if (isSelected) {
            secondaryContainerColor
        } else {
            defaultContainerColor
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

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

            if (isLandscape) {
                Text(
                    text = insight.reasoning.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (insight.reasoning == CoreReasoning.INTERNAL_ERROR) Color.Red else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateTimeFormat.format(Date(insight.timestamp.ms)),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .graphicsLayer { rotationZ = -90f }
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(placeable.height, placeable.width) {
                                    placeable.placeRelative(
                                        x = (placeable.height - placeable.width) / 2,
                                        y = (placeable.width - placeable.height) / 2
                                    )
                                }
                            }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            MetricItem(stringResource(id = R.string.core_insight_label_bg), glucoseValue(insight.bgFiltered, glucoseUnit))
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
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            MetricItem(stringResource(id = R.string.core_insight_label_isf), isfValue(insight.isf, glucoseUnit))
                            Spacer(modifier = Modifier.width(16.dp))
                            MetricItem(stringResource(id = R.string.core_insight_label_cr), crValue(insight.cr))
                            Spacer(modifier = Modifier.width(16.dp))
                            MetricItem(stringResource(id = R.string.core_insight_label_target), "${glucoseValue(insight.targetBg, glucoseUnit)} $unitStr")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = dateTimeFormat.format(Date(insight.timestamp.ms)),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                    Text(
                        text = insight.reasoning.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (insight.reasoning == CoreReasoning.INTERNAL_ERROR) Color.Red else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricItem(stringResource(id = R.string.core_insight_label_bg), glucoseValue(insight.bgFiltered, glucoseUnit))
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
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricItem(stringResource(id = R.string.core_insight_label_isf), isfValue(insight.isf, glucoseUnit))
                    Spacer(modifier = Modifier.width(16.dp))
                    MetricItem(stringResource(id = R.string.core_insight_label_cr), crValue(insight.cr))
                    Spacer(modifier = Modifier.width(16.dp))
                    MetricItem(stringResource(id = R.string.core_insight_label_target), "${glucoseValue(insight.targetBg, glucoseUnit)} $unitStr")
                }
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
            timestamp = Timestamp(baseTimeMs - 15 * 60 * 1000L),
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
            actionTempBasalPercent = null,
            actionTempBasalDuration = null,
            reasoning = CoreReasoning.NORMAL_CONDITION_SAFETY_BASAL
        ),
        CoreInsight(
            timestamp = Timestamp(baseTimeMs - 20 * 60 * 1000L),
            bgOriginal = BgValue.fromMgDl(80),
            bgFiltered = BgValue.fromMgDl(88),
            deviationPerTick = BgDelta.fromMgDl(0),
            futureActiveInsulin = InsulinAmount.ZERO,
            futureActiveCarbs = 0.0,
            predictedBgAtCorrection = BgValue.fromMgDl(70),
            targetBg = BgValue.fromMgDl(100),
            isf = BgDelta.fromMgDl(40.0),
            cr = 10.0,
            actionBolus = null,
            actionTempBasalPercent = 70,
            actionTempBasalDuration = Minutes(60),
            reasoning = CoreReasoning.LOW_PREDICTED_LOW_BASAL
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
            actionTempBasalDuration = Minutes(60),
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
            actionTempBasalDuration = Minutes(60),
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