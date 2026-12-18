package de.dh.daps.ui.controls.state

import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.core.aps.CoreState
import de.dh.daps.ui.R
import de.dh.daps.ui.common.formatters.carbsValue
import de.dh.daps.ui.common.formatters.deltaValue
import de.dh.daps.ui.common.formatters.glucoseUnitLabel
import de.dh.daps.ui.common.formatters.glucoseValue
import de.dh.daps.ui.common.formatters.insulinValue
import de.dh.daps.ui.common.formatters.relativeTimeAgo
import de.dh.daps.ui.common.formatters.relativeTimeSince
import de.dh.daps.ui.common.icons.CarbsBlood
import de.dh.daps.ui.common.icons.InsulinBlood
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.theme.ColorCarbs
import de.dh.daps.ui.common.theme.ColorInsulin
import de.dh.daps.ui.common.theme.ExtendedTheme
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun CurrentStateView(
    currentStateUiState: CurrentStateUiState,
    modifier: Modifier = Modifier,
    carbsVisible: Boolean = true,
    onCarbsToggle: (Boolean) -> Unit = {},
    insulinVisible: Boolean = true,
    onInsulinToggle: (Boolean) -> Unit = {},
    onSystemClick: () -> Unit = {}
) {
    CurrentStateView(
        glucoseUiState = currentStateUiState.glucoseState,
        apsStatusUiState = currentStateUiState.apsStatusState,
        therapySummaryUiState = currentStateUiState.therapySummaryState,
        modifier = modifier,
        carbsVisible = carbsVisible,
        onCarbsToggle = onCarbsToggle,
        insulinVisible = insulinVisible,
        onInsulinToggle = onInsulinToggle,
        onSystemClick = onSystemClick
    )
}


@Composable
fun CurrentStateView(
    glucoseUiState: GlucoseUiState,
    apsStatusUiState: ApsStatusUiState,
    therapySummaryUiState: TherapySummaryUiState,
    modifier: Modifier = Modifier,
    carbsVisible: Boolean = true,
    onCarbsToggle: (Boolean) -> Unit = {},
    insulinVisible: Boolean = true,
    onInsulinToggle: (Boolean) -> Unit = {},
    onSystemClick: () -> Unit = {}
) {
    val currentBgValue = glucoseUiState.currentBgValue
    val timestamp = currentBgValue?.timestamp

    var diffMs by remember(timestamp) {
        mutableStateOf(timestamp?.let { System.currentTimeMillis() - it.ms })
    }
    LaunchedEffect(timestamp) {
        timestamp?.let { ts ->
            while (true) {
                val now = System.currentTimeMillis()
                val currentDiff = now - ts.ms
                diffMs = currentDiff
                val next10sBoundary = ((currentDiff / 10000) + 1) * 10000
                delay((next10sBoundary - currentDiff).milliseconds)
            }
        }
    }

    val bgText = glucoseValue(currentBgValue?.bgValue, default = "?")

    val deltaText = deltaValue(currentBgValue?.delta, default = "")

    val timeAgoText = if (diffMs != null) {
        val diff = diffMs!!
        if (diff > CurrentStateViewModel.OLD_READINGS_THRESHOLD) {
            stringResource(R.string.current_state_no_values_format, relativeTimeSince(diff))
        } else {
            relativeTimeAgo(diff)
        }
    } else ""

    val colors = ExtendedTheme.semanticColors

    val textColor = if (currentBgValue == null || (currentBgValue.isValueOld)) {
        Color.Gray
    } else when {
        currentBgValue.bgValue.mgdl < 55 -> colors.glucoseVeryLow
        currentBgValue.bgValue.mgdl < 70 -> colors.glucoseLow
        currentBgValue.bgValue.mgdl < 180 -> colors.glucoseTarget
        currentBgValue.bgValue.mgdl < 220 -> colors.glucoseElevated
        else -> colors.glucoseHigh
    }

    val trendRotation = when (currentBgValue?.trend) {
        BgTrend.DoubleUp -> -90f
        BgTrend.SingleUp -> -90f
        BgTrend.FortyFiveUp -> -45f
        BgTrend.Flat -> 0f
        BgTrend.FortyFiveDown -> 45f
        BgTrend.SingleDown -> 90f
        BgTrend.DoubleDown -> 90f
        else -> 0f
    }

    val cobText = if (therapySummaryUiState.isLoading) "-" else carbsValue(therapySummaryUiState.cob)
    val iobText = if (therapySummaryUiState.isLoading) "-" else insulinValue(therapySummaryUiState.iob.iu)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(2.dp, ExtendedTheme.semanticColors.border)
    ) {
        Box {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = bgText,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = textColor
                    )
                    Text(
                        text = glucoseUnitLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                    Spacer(
                        modifier = Modifier.height(16.dp)
                    )
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (currentBgValue?.trend != null && currentBgValue.trend != BgTrend.NotComputable) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier
                                .size(24.dp)
                                .rotate(trendRotation),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (timeAgoText.isNotEmpty()) {
                    Text(
                        text = timeAgoText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    thickness = 1.dp,
                    color = Color.Gray.copy(alpha = 0.3f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.Top
                ) {
                    // Carbs Column
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onCarbsToggle(!carbsVisible) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CarbsBlood,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (carbsVisible) ColorCarbs else Color.Gray.copy(alpha = 0.4f)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.current_state_carbs_label_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray
                            )
                        }
                        Text(
                            text = cobText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (carbsVisible) {
                            HorizontalDivider(
                                modifier = Modifier.width(16.dp).padding(top = 2.dp),
                                thickness = 2.dp,
                                color = ColorCarbs
                            )
                        }
                    }

                    // Insulin Column
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onInsulinToggle(!insulinVisible) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.InsulinBlood,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (insulinVisible) ColorInsulin else Color.Gray.copy(alpha = 0.4f)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.current_state_insulin_label_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray
                            )
                        }
                        Text(
                            text = iobText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (insulinVisible) {
                            HorizontalDivider(
                                modifier = Modifier.width(16.dp).padding(top = 2.dp),
                                thickness = 2.dp,
                                color = ColorInsulin
                            )
                        }
                    }

                    // System Column
                    val coreState = apsStatusUiState.coreState
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val (statusColor, hasIssues) = when {
                        apsStatusUiState.isLoading -> Color.Gray to false
                        apsStatusUiState.apsIssues.isNotEmpty() -> colors.bad to true
                        coreState !is CoreState.Active -> Color.Gray to false
                        apsStatusUiState.isCalculating -> primaryColor to false
                        else -> colors.good to false
                    }

                    val infiniteTransition = rememberInfiniteTransition(label = "calculating_pulse")
                    val pulseAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 750, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pulseAlpha"
                    )

                    val dotAlpha = if (apsStatusUiState.isCalculating) pulseAlpha else 1.0f

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSystemClick() }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                                Surface(
                                    modifier = Modifier.size(8.dp),
                                    shape = RoundedCornerShape(4.dp),
                                    color = statusColor.copy(alpha = dotAlpha)
                                ) {}
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.current_state_algorithm_label_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray
                            )
                        }
                        val labelText = when {
                            apsStatusUiState.isLoading -> "-"
                            coreState !is CoreState.Active -> stringResource(R.string.label_inactive)
                            apsStatusUiState.isCalculating -> stringResource(R.string.label_calculating)
                            else -> stringResource(R.string.label_ready)
                        }
                        if (hasIssues) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp).padding(vertical = 2.dp),
                                tint = colors.glucoseLow
                            )
                        } else {
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            NextReadingIcon(
                diffMs = diffMs,
                readingsTimeDelayMs = glucoseUiState.readingsTimeDelay.inMs(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            )
        }
    }
}

@Composable
private fun NextReadingIcon(
    diffMs: Long?,
    readingsTimeDelayMs: Long,
    modifier: Modifier = Modifier
) {
    if (diffMs == null) return

    val isHourglass = diffMs > readingsTimeDelayMs + 20000

    val tintColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)

    if (isHourglass) {
        Icon(
            imageVector = Icons.Default.HourglassEmpty,
            contentDescription = null,
            modifier = modifier.size(16.dp),
            tint = tintColor
        )
    } else {
        val progress = (diffMs.toFloat() / readingsTimeDelayMs.toFloat()).coerceIn(0f, 1f)
        Canvas(modifier = modifier.size(16.dp)) {
            // Background circle (subtle)
            drawCircle(color = backgroundColor)
            // Progress arc (remaining time, prominent, shrinking clockwise)
            drawArc(
                color = tintColor,
                startAngle = -90f + (progress * 360f),
                sweepAngle = (1f - progress) * 360f,
                useCenter = true
            )
            // Outline
            drawCircle(color = borderColor, style = Stroke(width = 1.dp.toPx()))
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CurrentStateViewPreview() {
    val glucoseState = GlucoseUiState(
        isLoading = false,
        currentBgValue = CurrentBgData.valid(
            bgValue = BgValue.fromMgDl(125),
            delta = BgDelta.fromMgDl(+15),
            trend = BgTrend.FortyFiveUp,
            timestamp = Timestamp.now(),
        )
    )
    val apsState = ApsStatusUiState(
        isLoading = false,
        coreState = CoreState.Active(issues = emptySet()),
        apsIssues = emptySet()
    )
    val therapySummaryState = TherapySummaryUiState(
        isLoading = false,
        iob = InsulinAmount(1.57),
        cob = 12.0
    )
    AppPreview {
        Box(Modifier.padding(16.dp)) {
            CurrentStateView(
                glucoseUiState = glucoseState,
                apsStatusUiState = apsState,
                therapySummaryUiState = therapySummaryState
            )
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun CurrentStateViewCalculatingPreview() {
    val glucoseState = GlucoseUiState(
        isLoading = false,
        currentBgValue = CurrentBgData.valid(
            bgValue = BgValue.fromMgDl(125),
            delta = BgDelta.fromMgDl(+15),
            trend = BgTrend.FortyFiveUp,
            timestamp = Timestamp.now(),
        )
    )
    val apsState = ApsStatusUiState(
        isLoading = false,
        coreState = CoreState.Active(issues = emptySet()),
        apsIssues = emptySet(),
        isCalculating = true
    )
    val therapySummaryState = TherapySummaryUiState(
        isLoading = false,
        iob = InsulinAmount(1.57),
        cob = 12.0
    )
    AppPreview {
        Box(Modifier.padding(16.dp)) {
            CurrentStateView(
                glucoseUiState = glucoseState,
                apsStatusUiState = apsState,
                therapySummaryUiState = therapySummaryState
            )
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun CurrentStateViewOldValuePreview() {
    val timestamp45MinAgo = Timestamp(System.currentTimeMillis() - 45 * 60 * 1000L)
    val glucoseState = GlucoseUiState(
        isLoading = false,
        currentBgValue = CurrentBgData.oldValue(
            bgValue = BgValue.fromMgDl(125),
            timestamp = timestamp45MinAgo,
        )
    )
    val apsState = ApsStatusUiState(
        isLoading = false,
        coreState = CoreState.Active(issues = emptySet()),
        apsIssues = emptySet()
    )
    val therapySummaryState = TherapySummaryUiState(
        isLoading = false,
        iob = InsulinAmount(1.57),
        cob = 12.0
    )
    AppPreview {
        Box(Modifier.padding(16.dp)) {
            CurrentStateView(
                glucoseUiState = glucoseState,
                apsStatusUiState = apsState,
                therapySummaryUiState = therapySummaryState
            )
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun CurrentStateViewInvalidValuePreview() {
    val timestamp121MinAgo = Timestamp(System.currentTimeMillis() - 120 * 60 * 1000L)
    val glucoseState = GlucoseUiState(
        isLoading = false,
        currentBgValue = CurrentBgData.oldValue(
            bgValue = BgValue.INVALID,
            timestamp = timestamp121MinAgo,
        )
    )
    val apsState = ApsStatusUiState(
        isLoading = false,
        coreState = CoreState.Active(issues = emptySet()),
        apsIssues = emptySet()
    )
    val therapySummaryState = TherapySummaryUiState(
        isLoading = false,
        iob = InsulinAmount(1.57),
        cob = 12.0
    )
    AppPreview {
        Box(Modifier.padding(16.dp)) {
            CurrentStateView(
                glucoseUiState = glucoseState,
                apsStatusUiState = apsState,
                therapySummaryUiState = therapySummaryState
            )
        }
    }
}