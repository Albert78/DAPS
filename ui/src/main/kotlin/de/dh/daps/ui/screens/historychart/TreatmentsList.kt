package de.dh.daps.ui.screens.historychart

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.InsulinOrigin
import de.dh.daps.common.domain.model.therapy.InsulinStatus
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.FastScrollbar
import de.dh.daps.ui.common.composables.animateScrollToItemFast
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.formatters.LocalCarbsUnit
import de.dh.daps.ui.common.formatters.carbsValue
import de.dh.daps.ui.common.formatters.insulinValue
import de.dh.daps.ui.common.icons.Insulin
import de.dh.daps.ui.common.icons.Meal
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.abs

sealed interface HistoryTreatmentItem {
    val timestamp: Timestamp
    val key: String

    data class Insulin(
        val application: InsulinApplication
    ) : HistoryTreatmentItem {
        override val timestamp: Timestamp get() = application.timestamp
        override val key: String get() = "insulin_${application.id}_${application.timestamp.ms}"
    }

    data class Meal(
        val meal: MealEntry
    ) : HistoryTreatmentItem {
        override val timestamp: Timestamp get() = meal.timestamp
        override val key: String get() = "meal_${meal.id}_${meal.timestamp.ms}"
    }
}

@Composable
fun TreatmentsList(
    meals: List<MealEntry>,
    insulinApplications: List<InsulinApplication>,
    modifier: Modifier = Modifier,
    selectedTimestamp: Timestamp? = null,
    onTreatmentSelected: ((Timestamp) -> Unit)? = null,
) {
    val locale = LocalLocale.current.platformLocale
    val badgeFormatter = remember(locale) {
        SimpleDateFormat("HH:mm", locale)
    }

    val treatments = remember(meals, insulinApplications) {
        val list = mutableListOf<HistoryTreatmentItem>()
        meals.mapTo(list) { HistoryTreatmentItem.Meal(it) }
        insulinApplications.mapTo(list) { HistoryTreatmentItem.Insulin(it) }
        list.sortedBy { it.timestamp.ms }
    }

    val closestTreatment = remember(selectedTimestamp, treatments) {
        if (selectedTimestamp == null || treatments.isEmpty()) null
        else {
            treatments.minByOrNull { abs(it.timestamp.ms - selectedTimestamp.ms) }
        }
    }
    val selectedTreatmentKey = closestTreatment?.key

    val listState = rememberLazyListState()

    LaunchedEffect(selectedTreatmentKey) {
        if (selectedTreatmentKey != null) {
            val targetIndex = treatments.indexOfFirst { it.key == selectedTreatmentKey }
            if (targetIndex >= 0) {
                val layoutInfo = listState.layoutInfo
                val viewportHeight = layoutInfo.viewportSize.height
                val visibleItem = layoutInfo.visibleItemsInfo.find { it.index == targetIndex }
                val itemHeight = visibleItem?.size
                    ?: layoutInfo.visibleItemsInfo.firstOrNull()?.size
                    ?: (viewportHeight / 2)
                val scrollOffset = -(viewportHeight / 2 - itemHeight / 2)
                listState.animateScrollToItemFast(
                    index = targetIndex,
                    scrollOffset = scrollOffset
                )
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (treatments.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.history_no_data),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            val getBadgeText: (Int) -> String? = remember(treatments, badgeFormatter) {
                { index ->
                    treatments.getOrNull(index)?.let { item ->
                        badgeFormatter.format(Date(item.timestamp.ms))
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
                items(treatments, key = { it.key }) { item ->
                    val isSelected = item.key == selectedTreatmentKey
                    val onClick = remember(item, onTreatmentSelected) {
                        if (onTreatmentSelected != null) {
                            { onTreatmentSelected(item.timestamp) }
                        } else null
                    }
                    when (item) {
                        is HistoryTreatmentItem.Meal -> {
                            MealTreatmentCard(
                                meal = item.meal,
                                isSelected = isSelected,
                                onClick = onClick,
                                timeFormatter = badgeFormatter,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        is HistoryTreatmentItem.Insulin -> {
                            InsulinTreatmentCard(
                                application = item.application,
                                isSelected = isSelected,
                                onClick = onClick,
                                timeFormatter = badgeFormatter,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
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
            )
        }
    }
}

@Composable
private fun MealTreatmentCard(
    meal: MealEntry,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    timeFormatter: SimpleDateFormat,
    modifier: Modifier = Modifier
) {
    val carbsUnit = LocalCarbsUnit.current
    val carbsText = carbsValue(meal.carbGrams, carbsUnit)
    val timeText = remember(meal.timestamp, timeFormatter) {
        timeFormatter.format(Date(meal.timestamp.ms))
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

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(12.dp),
        border = cardBorder,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Meal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = carbsText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                val mealTypeLabel = if (meal.mealType.symbol != null) {
                    "${meal.mealType.symbol} ${meal.mealType.name}"
                } else {
                    meal.mealType.name
                }
                Text(
                    text = mealTypeLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (meal.description.isNotBlank()) {
                    Text(
                        text = meal.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (meal.administeredInsulinAmount.iu > 0.0) {
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val insulinStr = insulinValue(meal.administeredInsulinAmount.iu)
                        CategoryBadge(text = "Insulin: $insulinStr")
                    }
                }
            }
        }
    }
}

@Composable
private fun InsulinTreatmentCard(
    application: InsulinApplication,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    timeFormatter: SimpleDateFormat,
    modifier: Modifier = Modifier
) {
    val insulinText = insulinValue(application.amount.iu)
    val timeText = remember(application.timestamp, timeFormatter) {
        timeFormatter.format(Date(application.timestamp.ms))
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

    val isInvalidated = application.status == InsulinStatus.Invalidated

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(12.dp),
        border = cardBorder,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Insulin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = insulinText,
                        style = if (isInvalidated) {
                            MaterialTheme.typography.titleMedium.copy(
                                textDecoration = TextDecoration.LineThrough,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val originText = when (application.origin) {
                        InsulinOrigin.Pump -> stringResource(id = R.string.insulin_origin_pump)
                        InsulinOrigin.Manual -> stringResource(id = R.string.insulin_origin_manual)
                    }
                    Text(
                        text = originText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = "• ${application.insulinType.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (application.status != InsulinStatus.Confirmed || application.basal || application.correction || application.meal) {
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (application.status != InsulinStatus.Confirmed) {
                            StatusBadge(application.status)
                        }
                        if (application.basal) CategoryBadge(stringResource(R.string.insulin_category_basal))
                        if (application.correction) CategoryBadge(stringResource(R.string.insulin_category_correction))
                        if (application.meal) CategoryBadge(stringResource(R.string.insulin_category_meal))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(status: InsulinStatus) {
    if (status == InsulinStatus.Confirmed) return
    val (text, containerColor, contentColor) = when (status) {
        InsulinStatus.Scheduled -> Triple(
            stringResource(id = R.string.insulin_status_scheduled),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        InsulinStatus.Cancelled -> Triple(
            stringResource(id = R.string.insulin_status_cancelled),
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        InsulinStatus.Invalidated -> Triple(
            stringResource(id = R.string.insulin_status_invalidated),
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        InsulinStatus.Confirmed -> Triple("", Color.Transparent, Color.Unspecified)
    }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = containerColor,
        modifier = Modifier.padding(vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun CategoryBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.padding(vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}