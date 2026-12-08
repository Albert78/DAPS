package de.dh.daps.ui.screens.therapy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.therapy.TherapyAdjustment
import de.dh.daps.ui.R
import de.dh.daps.ui.common.ConfigurableDisplayStrategy
import de.dh.daps.ui.common.formatters.glucoseValue
import de.dh.daps.ui.common.icons.Icon_Therapy_Adjustment
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.theme.NeutralGrey
import de.dh.daps.ui.common.theme.SoftBlue
import de.dh.daps.ui.common.theme.SoftRed

/**
 * Shared reusable quick-selection (presets) component for therapy adjustments.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TherapyAdjustmentPresetsSection(
    presets: List<TherapyAdjustment>,
    onPresetApplied: (TherapyAdjustment) -> Unit,
    modifier: Modifier = Modifier
) {
    if (presets.isEmpty()) return

    val sortedPresets = remember(presets) {
        presets.sortedWith(TherapyAdjustment.COMPARATOR_BY_EFFECT)
    }

    val displayStrategyInsulin = remember {
        ConfigurableDisplayStrategy(
            positiveColor = SoftRed,
            negativeColor = SoftBlue,
            neutralColor = NeutralGrey,
            positivePrefix = "+",
            suffix = "%"
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icon_Therapy_Adjustment,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.therapy_adjustment_presets_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sortedPresets.forEach { preset ->
                val isNeutral = preset.percentage == 0 &&
                        preset.targetBgMgDl == null &&
                        preset.lowThresholdMgDl == null &&
                        preset.alertProfileOverrideId == null

                SuggestionChip(
                    onClick = { onPresetApplied(preset) },
                    label = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (isNeutral) {
                                    Text(
                                        text = stringResource(R.string.therapy_adjustment_preset_neutral_subtitle),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = displayStrategyInsulin.format(preset.percentage.toDouble()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = displayStrategyInsulin.color(preset.percentage.toDouble())
                                    )
                                    val targetBg = preset.targetBgMgDl
                                    if (targetBg != null) {
                                        val targetValue = BgValue.fromMgDl(targetBg.toInt())
                                        Text(
                                            text = "• ${glucoseValue(targetValue, withUnit = true)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Presets Section")
@Composable
private fun TherapyAdjustmentPresetsSectionPreview() {
    AppPreview(modifier = Modifier.padding(16.dp)) {
        TherapyAdjustmentPresetsSection(
            presets = listOf(
                TherapyAdjustment(name = "Fahrrad fahren", percentage = -30, targetBgMgDl = 150, lowThresholdMgDl = 100),
                TherapyAdjustment(name = "Stress", percentage = 20, targetBgMgDl = 115, lowThresholdMgDl = 75)
            ),
            onPresetApplied = {}
        )
    }
}