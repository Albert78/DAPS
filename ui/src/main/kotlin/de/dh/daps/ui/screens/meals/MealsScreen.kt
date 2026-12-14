package de.dh.daps.ui.screens.meals

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.ui.R
import de.dh.daps.ui.common.formatters.carbsValue
import de.dh.daps.ui.common.composables.animateScrollToItemFast
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.theme.AppPreview
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import de.dh.daps.common.R as CommonR

@Composable
fun MealsScreen(
    viewModel: MealsViewModel,
    onAddMeal: () -> Unit,
    onEditMeal: (MealEntry) -> Unit,
    onNavigateUp: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()

    MealsContent(
        uiState = uiState,
        onAddMeal = onAddMeal,
        onEditMeal = onEditMeal,
        onNavigateUp = onNavigateUp,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealsContent(
    uiState: MealsUiState,
    onAddMeal: () -> Unit,
    onEditMeal: (MealEntry) -> Unit,
    onNavigateUp: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = screenTitle(stringResource(id = R.string.meals_screen_title)),
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(id = CommonR.string.cd_navigate_up),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddMeal) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(id = R.string.cd_add_meal)
                )
            }
        }
    ) { innerPadding ->
        if (uiState.meals.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.meals_empty_list),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val listState = rememberLazyListState()
            val coroutineScope = rememberCoroutineScope()
            val groupedMeals = remember(uiState.meals) {
                uiState.meals
                    .sortedByDescending { it.timestamp }
                    .groupBy {
                        Instant.ofEpochMilli(it.timestamp.ms)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }
            }
            val dailyCarbsMap = remember(groupedMeals) {
                groupedMeals.mapValues { (_, meals) ->
                    meals.sumOf { it.carbGrams }
                }
            }
            val datesList = remember(groupedMeals) { groupedMeals.keys.toList() }
            val dateHeaderIndices = remember(groupedMeals) {
                val map = mutableMapOf<LocalDate, Int>()
                var currentIndex = 0
                groupedMeals.forEach { (date, meals) ->
                    map[date] = currentIndex
                    currentIndex += 1 + meals.size
                }
                map
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .contentScrollIndicator(
                        scrollableState = listState,
                        showTopGradient = false,
                        topIconPadding = 48.dp
                    ),
                contentPadding = PaddingValues(bottom = 88.dp)
            ) {
                groupedMeals.entries.forEachIndexed { index, (date, meals) ->
                    val totalCarbs = dailyCarbsMap[date]
                    val previousDate = if (index > 0) datesList[index - 1] else null
                    val nextDate = if (index < datesList.size - 1) datesList[index + 1] else null

                    val onPreviousClick: (() -> Unit)? = previousDate?.let { targetDate ->
                        {
                            dateHeaderIndices[targetDate]?.let { targetIndex ->
                                coroutineScope.launch {
                                    listState.animateScrollToItemFast(targetIndex)
                                }
                            }
                        }
                    }

                    val onNextClick: (() -> Unit)? = nextDate?.let { targetDate ->
                        {
                            dateHeaderIndices[targetDate]?.let { targetIndex ->
                                coroutineScope.launch {
                                    listState.animateScrollToItemFast(targetIndex)
                                }
                            }
                        }
                    }

                    stickyHeader {
                        DateHeader(
                            date = date,
                            totalCarbs = totalCarbs,
                            onPreviousDayClick = onPreviousClick,
                            onNextDayClick = onNextClick
                        )
                    }
                    items(meals) { meal ->
                        val isEditable = remember(meal.timestamp, uiState.editThresholdHours) {
                            meal.timestamp >= Timestamp.now().minusHours(uiState.editThresholdHours)
                        }

                        MealItem(
                            meal = meal,
                            isEditable = isEditable,
                            onEditClick = { onEditMeal(meal) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun DateHeader(
    date: LocalDate,
    totalCarbs: Double? = null,
    onPreviousDayClick: (() -> Unit)? = null,
    onNextDayClick: (() -> Unit)? = null
) {
    val formatter = remember { DateTimeFormatter.ofPattern("EEEE, dd. MMMM yyyy", Locale.getDefault()) }
    val dateString = remember(date) { date.format(formatter) }
    val formattedCarbs = carbsValue(totalCarbs)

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
                    text = dateString,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(id = R.string.meals_daily_carbs_label, formattedCarbs),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onPreviousDayClick?.invoke() },
                    enabled = onPreviousDayClick != null
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = stringResource(id = R.string.cd_history_nav_next_day)
                    )
                }
                IconButton(
                    onClick = { onNextDayClick?.invoke() },
                    enabled = onNextDayClick != null
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(id = R.string.cd_history_nav_previous_day)
                    )
                }
            }
        }
    }
}

@Composable
fun MealItem(
    meal: MealEntry,
    isEditable: Boolean,
    onEditClick: () -> Unit,
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
    val timeString = remember(meal.timestamp) {
        Instant.ofEpochMilli(meal.timestamp.ms)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    ListItem(
        modifier = if (isEditable) Modifier.clickable(onClick = onEditClick) else Modifier,
        headlineContent = {
            Text(text = carbsValue(meal.carbGrams))
        },
        supportingContent = {
            Text(text = meal.mealType.name)
        },
        trailingContent = {
            Text(
                text = timeString,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    )
}

@Preview(showBackground = true, name = "Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Mode")
@Composable
fun MealsPreview() {
    AppPreview {
        MealsContent(
            uiState = MealsUiState(),
            onAddMeal = {},
            onEditMeal = {},
            onNavigateUp = {}
        )
    }
}

@Preview(showBackground = true, name = "With Data")
@Composable
fun MealsWithDataPreview() {
    val sampleMealType = MealType(
        name = "Normal",
        components = listOf(CarbCurveComponentData(100, Minutes(45.toShort()))),
        cat = Minutes(180.toShort())
    )
    val sampleMeals = listOf(
        MealEntry(id = 1, timestamp = Timestamp.now().minusHours(8), carbGrams = 45.0, mealType = sampleMealType),
        MealEntry(id = 2, timestamp = Timestamp.now().minusHours(5), carbGrams = 15.0, mealType = sampleMealType),
        MealEntry(id = 3, timestamp = Timestamp.now().minusHours(26), carbGrams = 60.0, mealType = sampleMealType)
    )

    AppPreview {
        MealsContent(
            uiState = MealsUiState(meals = sampleMeals),
            onAddMeal = {},
            onEditMeal = {},
            onNavigateUp = {}
        )
    }
}