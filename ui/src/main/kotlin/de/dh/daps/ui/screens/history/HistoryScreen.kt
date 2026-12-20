package de.dh.daps.ui.screens.history

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.BOLUS_MAX
import de.dh.daps.common.BOLUS_MIN
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.DeferredBolus
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinApplication
import de.dh.daps.common.domain.model.therapy.InsulinOrigin
import de.dh.daps.common.domain.model.therapy.InsulinStatus
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.MealEntry
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AbsoluteTimeStepper
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.InsulinAmountStepper
import de.dh.daps.ui.common.composables.NormalTextButton
import de.dh.daps.ui.common.composables.PrimaryButton
import de.dh.daps.ui.common.composables.animateScrollToItemFast
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.formatters.carbsValue
import de.dh.daps.ui.common.formatters.insulinValue
import de.dh.daps.ui.common.icons.Insulin
import de.dh.daps.ui.common.icons.Meal
import de.dh.daps.ui.common.theme.AppPreview
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import de.dh.daps.common.R as CommonR

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onAddMeal: () -> Unit,
    onEditMeal: (MealEntry) -> Unit,
    onNavigateUp: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()

    HistoryContent(
        uiState = uiState,
        onFilterModeChange = viewModel::setFilterMode,
        onApplyInsulinFilters = viewModel::setInsulinFilters,
        onAddManualInsulin = viewModel::addManualInsulin,
        onUpdateManualInsulin = viewModel::updateManualInsulin,
        onDeleteInsulin = viewModel::deleteInsulin,
        onToggleInvalidateInsulin = viewModel::toggleInvalidated,
        onDeleteDeferredBolus = viewModel::deleteDeferredBolus,
        onUpdateDeferredBolus = viewModel::updateDeferredBolus,
        onAddMeal = onAddMeal,
        onEditMeal = onEditMeal,
        onDeleteMeal = viewModel::deleteMeal,
        onNavigateUp = onNavigateUp,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryContent(
    uiState: HistoryUiState,
    onFilterModeChange: (HistoryFilterMode) -> Unit = {},
    onApplyInsulinFilters: (Set<InsulinCategoryFilter>, Set<InsulinStatus>) -> Unit = { _, _ -> },
    onAddManualInsulin: (InsulinAmount, InsulinType, Timestamp, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateManualInsulin: (InsulinApplication, InsulinAmount, InsulinType, Timestamp, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteInsulin: (InsulinApplication) -> Unit = {},
    onToggleInvalidateInsulin: (InsulinApplication) -> Unit = {},
    onDeleteDeferredBolus: (DeferredBolus) -> Unit = {},
    onUpdateDeferredBolus: (DeferredBolus, InsulinAmount, Timestamp) -> Unit = { _, _, _ -> },
    onAddMeal: () -> Unit = {},
    onEditMeal: (MealEntry) -> Unit = {},
    onDeleteMeal: (MealEntry) -> Unit = {},
    onNavigateUp: () -> Unit = {},
) {
    var showFilterDialog by remember { mutableStateOf(false) }
    var showAddManualInsulinDialog by remember { mutableStateOf(false) }
    var editingInsulin by remember { mutableStateOf<InsulinApplication?>(null) }
    var deletingInsulin by remember { mutableStateOf<InsulinApplication?>(null) }
    var editingDeferred by remember { mutableStateOf<DeferredBolus?>(null) }
    var deletingDeferred by remember { mutableStateOf<DeferredBolus?>(null) }
    var deletingMeal by remember { mutableStateOf<MealEntry?>(null) }

    var fabMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = screenTitle(stringResource(id = R.string.therapy_history_screen_title)),
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(id = CommonR.string.cd_navigate_up),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showFilterDialog = true }) {
                        if (uiState.isFilterActive) {
                            BadgedBox(badge = { Badge() }) {
                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = stringResource(id = R.string.insulin_history_filter_title)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = stringResource(id = R.string.insulin_history_filter_title)
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { fabMenuExpanded = !fabMenuExpanded }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(id = R.string.cd_add_meal)
                    )
                }
                DropdownMenu(
                    expanded = fabMenuExpanded,
                    onDismissRequest = { fabMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.insulin_history_add_manual_title)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Vaccines,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            fabMenuExpanded = false
                            showAddManualInsulinDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.edit_historical_meal_add_screen_title)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Restaurant,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            fabMenuExpanded = false
                            onAddMeal()
                        }
                    )
                }
            }
        }
    ) { innerPadding ->

        // Dialogs
        if (showFilterDialog) {
            FilterDialog(
                selectedCategories = uiState.selectedCategories,
                selectedStatuses = uiState.selectedStatuses,
                onDismiss = { showFilterDialog = false },
                onApplyFilters = { categories, statuses ->
                    onApplyInsulinFilters(categories, statuses)
                    showFilterDialog = false
                }
            )
        }

        if (showAddManualInsulinDialog) {
            AddManualInsulinDialog(
                availableInsulinTypes = uiState.insulinTypes,
                defaultInsulinType = uiState.defaultInsulinType,
                onDismiss = { showAddManualInsulinDialog = false },
                onConfirm = { amount, type, timestamp, basal, correction, meal ->
                    onAddManualInsulin(amount, type, timestamp, basal, correction, meal)
                    showAddManualInsulinDialog = false
                }
            )
        }

        editingInsulin?.let { entry ->
            AddManualInsulinDialog(
                availableInsulinTypes = uiState.insulinTypes,
                defaultInsulinType = uiState.defaultInsulinType,
                initialAmount = entry.amount,
                initialTimestamp = entry.timestamp,
                initialBasal = entry.basal,
                initialCorrection = entry.correction,
                initialMeal = entry.meal,
                isEditMode = true,
                onDismiss = { editingInsulin = null },
                onConfirm = { amount, type, timestamp, basal, correction, meal ->
                    onUpdateManualInsulin(entry, amount, type, timestamp, basal, correction, meal)
                    editingInsulin = null
                }
            )
        }

        deletingInsulin?.let { entry ->
            AppAlertDialog(
                onDismissRequest = { deletingInsulin = null },
                titleText = stringResource(id = R.string.delete_insulin_title),
                content = {
                    Text(text = stringResource(id = R.string.delete_insulin_message))
                },
                confirmButton = {
                    NormalTextButton(
                        onClick = {
                            onDeleteInsulin(entry)
                            deletingInsulin = null
                        },
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(text = stringResource(id = CommonR.string.action_delete))
                    }
                },
                dismissButton = {
                    NormalTextButton(onClick = { deletingInsulin = null }) {
                        Text(text = stringResource(id = CommonR.string.cd_cancel))
                    }
                }
            )
        }

        deletingDeferred?.let { deferred ->
            AppAlertDialog(
                onDismissRequest = { deletingDeferred = null },
                titleText = stringResource(id = R.string.delete_deferred_bolus_title),
                content = {
                    Text(text = stringResource(id = R.string.delete_deferred_bolus_message))
                },
                confirmButton = {
                    NormalTextButton(
                        onClick = {
                            onDeleteDeferredBolus(deferred)
                            deletingDeferred = null
                        },
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(text = stringResource(id = CommonR.string.action_delete))
                    }
                },
                dismissButton = {
                    NormalTextButton(onClick = { deletingDeferred = null }) {
                        Text(text = stringResource(id = CommonR.string.cd_cancel))
                    }
                }
            )
        }

        editingDeferred?.let { deferred ->
            EditDeferredBolusDialog(
                initialAmount = deferred.amount,
                initialTimestamp = deferred.timestamp,
                onDismiss = { editingDeferred = null },
                onConfirm = { newAmount, newTimestamp ->
                    onUpdateDeferredBolus(deferred, newAmount, newTimestamp)
                    editingDeferred = null
                }
            )
        }

        deletingMeal?.let { meal ->
            AppAlertDialog(
                onDismissRequest = { deletingMeal = null },
                titleText = stringResource(id = R.string.delete_meal_title),
                content = {
                    Text(text = stringResource(id = R.string.delete_meal_message))
                },
                confirmButton = {
                    NormalTextButton(
                        onClick = {
                            onDeleteMeal(meal)
                            deletingMeal = null
                        },
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(text = stringResource(id = CommonR.string.action_delete))
                    }
                },
                dismissButton = {
                    NormalTextButton(onClick = { deletingMeal = null }) {
                        Text(text = stringResource(id = CommonR.string.cd_cancel))
                    }
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.filterMode == HistoryFilterMode.ALL,
                    onClick = { onFilterModeChange(HistoryFilterMode.ALL) },
                    label = { Text(stringResource(id = R.string.therapy_history_filter_all)) }
                )
                FilterChip(
                    selected = uiState.filterMode == HistoryFilterMode.INSULIN_ONLY,
                    onClick = { onFilterModeChange(HistoryFilterMode.INSULIN_ONLY) },
                    label = { Text(stringResource(id = R.string.therapy_history_filter_insulin)) }
                )
                FilterChip(
                    selected = uiState.filterMode == HistoryFilterMode.MEALS_ONLY,
                    onClick = { onFilterModeChange(HistoryFilterMode.MEALS_ONLY) },
                    label = { Text(stringResource(id = R.string.therapy_history_filter_meals)) }
                )
            }

            if (uiState.timelineItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.therapy_history_empty_list),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val listState = rememberLazyListState()
                val coroutineScope = rememberCoroutineScope()

                val groupedItems = remember(uiState.timelineItems) {
                    uiState.timelineItems.groupBy {
                        Instant.ofEpochMilli(it.timestamp.ms)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }
                }

                val datesList = remember(groupedItems) { groupedItems.keys.toList() }
                val dateHeaderIndices = remember(groupedItems) {
                    val map = mutableMapOf<LocalDate, Int>()
                    var currentIndex = 0
                    groupedItems.forEach { (date, items) ->
                        map[date] = currentIndex
                        currentIndex += 1 + items.size
                    }
                    map
                }

                val totalGroupedItems = remember(uiState.allTimelineItems) {
                    uiState.allTimelineItems.groupBy {
                        Instant.ofEpochMilli(it.timestamp.ms)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }
                }

                val dailyTddMap = remember(totalGroupedItems) {
                    totalGroupedItems.mapValues { (_, items) ->
                        items.filterIsInstance<HistoryTimelineItem.Insulin>()
                            .map { it.application }
                            .filter { it.status == InsulinStatus.Confirmed }
                            .sumOf { it.amount.iu }
                    }
                }

                val dailyCarbsMap = remember(totalGroupedItems) {
                    totalGroupedItems.mapValues { (_, items) ->
                        items.filterIsInstance<HistoryTimelineItem.Meal>()
                            .sumOf { it.meal.carbGrams }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .contentScrollIndicator(
                            scrollableState = listState,
                            showTopGradient = false,
                            topIconPadding = 72.dp
                        ),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    groupedItems.entries.forEachIndexed { index, (date, items) ->
                        val totalCount = totalGroupedItems[date]?.size ?: items.size
                        val tdd = dailyTddMap[date]
                        val carbs = dailyCarbsMap[date]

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
                                displayedCount = items.size,
                                totalCount = totalCount,
                                tdd = tdd,
                                carbs = carbs,
                                onPreviousDayClick = onPreviousClick,
                                onNextDayClick = onNextClick
                            )
                        }

                        items(items, key = { it.id }) { item ->
                            when (item) {
                                is HistoryTimelineItem.Insulin -> {
                                    val entry = item.application
                                    val isEditable = remember(entry.timestamp, entry.origin, uiState.editThresholdHours) {
                                        (entry.origin == InsulinOrigin.Manual) && (entry.timestamp >= Timestamp.now().minusHours(uiState.editThresholdHours))
                                    }

                                    InsulinItem(
                                        entry = entry,
                                        isEditable = isEditable,
                                        onEditClick = { editingInsulin = entry },
                                        onDeleteClick = { deletingInsulin = entry },
                                        onToggleInvalidateClick = { onToggleInvalidateInsulin(entry) }
                                    )
                                }
                                is HistoryTimelineItem.Deferred -> {
                                    DeferredBolusItem(
                                        deferredBolus = item.deferredBolus,
                                        onEditClick = { editingDeferred = item.deferredBolus },
                                        onDeleteClick = { deletingDeferred = item.deferredBolus }
                                    )
                                }
                                is HistoryTimelineItem.Meal -> {
                                    MealTimelineItem(
                                        meal = item.meal,
                                        isEditable = item.isEditable,
                                        onEditClick = { onEditMeal(item.meal) },
                                        onDeleteClick = { deletingMeal = item.meal }
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DateHeader(
    date: LocalDate,
    displayedCount: Int = 0,
    totalCount: Int = 0,
    tdd: Double? = null,
    carbs: Double? = null,
    onPreviousDayClick: (() -> Unit)? = null,
    onNextDayClick: (() -> Unit)? = null
) {
    val formatter = remember { DateTimeFormatter.ofPattern("EEEE, dd. MMMM yyyy", Locale.getDefault()) }
    val dateString = remember(date) { date.format(formatter) }

    val countText = if (displayedCount == totalCount) {
        stringResource(id = R.string.insulin_history_header_count_all, displayedCount)
    } else {
        stringResource(id = R.string.insulin_history_header_count_filtered, displayedCount, totalCount)
    }

    val formattedTdd = insulinValue(tdd)
    val formattedCarbs = carbsValue(carbs)
    val totalsText = stringResource(id = R.string.therapy_history_header_totals_format, formattedTdd, formattedCarbs)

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
                    text = countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = totalsText,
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
fun MealTimelineItem(
    meal: MealEntry,
    isEditable: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
    val timeString = remember(meal.timestamp) {
        Instant.ofEpochMilli(meal.timestamp.ms)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    ListItem(
        modifier = if (isEditable) Modifier.clickable(onClick = onEditClick) else Modifier,
        leadingContent = {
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
        },
        headlineContent = {
            Text(
                text = carbsValue(meal.carbGrams),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        supportingContent = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = meal.mealType.name,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(4.dp))
                CategoryBadge(stringResource(R.string.insulin_category_meal))
            }
        },
        trailingContent = {
            var menuExpanded by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = timeString,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(4.dp))
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(id = CommonR.string.cd_more_options),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (isEditable) {
                            DropdownMenuItem(
                                text = { Text(stringResource(id = CommonR.string.cd_edit)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onEditClick()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(id = CommonR.string.action_delete)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun FilterDialog(
    selectedCategories: Set<InsulinCategoryFilter>,
    selectedStatuses: Set<InsulinStatus>,
    onDismiss: () -> Unit,
    onApplyFilters: (Set<InsulinCategoryFilter>, Set<InsulinStatus>) -> Unit
) {
    var tempCategories by remember { mutableStateOf(selectedCategories) }
    var tempStatuses by remember { mutableStateOf(selectedStatuses) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        titleText = stringResource(id = R.string.insulin_history_filter_title),
        content = {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .contentScrollIndicator(scrollState)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = stringResource(id = R.string.insulin_history_filter_category_section),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))

                InsulinCategoryFilter.entries.forEach { category ->
                    val label = when (category) {
                        InsulinCategoryFilter.BASAL -> stringResource(id = R.string.insulin_category_basal)
                        InsulinCategoryFilter.CORRECTION -> stringResource(id = R.string.insulin_category_correction)
                        InsulinCategoryFilter.MEAL -> stringResource(id = R.string.insulin_category_meal)
                        InsulinCategoryFilter.UNCATEGORIZED -> stringResource(id = R.string.insulin_category_uncategorized)
                    }
                    val isChecked = tempCategories.contains(category)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                tempCategories = if (isChecked) {
                                    tempCategories - category
                                } else {
                                    tempCategories + category
                                }
                            }
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                tempCategories = if (checked) {
                                    tempCategories + category
                                } else {
                                    tempCategories - category
                                }
                            }
                        )
                        Text(text = label)
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = stringResource(id = R.string.insulin_history_filter_status_section),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))

                InsulinStatus.entries.forEach { status ->
                    val label = when (status) {
                        InsulinStatus.Confirmed -> stringResource(id = R.string.insulin_status_confirmed)
                        InsulinStatus.Scheduled -> stringResource(id = R.string.insulin_status_scheduled)
                        InsulinStatus.Cancelled -> stringResource(id = R.string.insulin_status_cancelled)
                        InsulinStatus.Invalidated -> stringResource(id = R.string.insulin_status_invalidated)
                    }
                    val isChecked = tempStatuses.contains(status)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                tempStatuses = if (isChecked) {
                                    tempStatuses - status
                                } else {
                                    tempStatuses + status
                                }
                            }
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                tempStatuses = if (checked) {
                                    tempStatuses + status
                                } else {
                                    tempStatuses - status
                                }
                            }
                        )
                        Text(text = label)
                    }
                }
            }
        },
        confirmButton = {
            Column(
                horizontalAlignment = Alignment.End,
            ) {
                NormalTextButton(
                    onClick = {
                        tempCategories = DEFAULT_INSULIN_CATEGORY_FILTERS
                        tempStatuses = emptySet()
                    }
                ) {
                    Text(text = stringResource(id = R.string.insulin_history_filter_action_reset))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NormalTextButton(onClick = onDismiss) {
                        Text(text = stringResource(id = CommonR.string.cd_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    PrimaryButton(
                        onClick = {
                            onApplyFilters(tempCategories, tempStatuses)
                        }
                    ) {
                        Text(text = stringResource(id = R.string.insulin_history_filter_action_apply))
                    }
                }
            }
        },
        dismissButton = null
    )
}

@Composable
fun InsulinItem(
    entry: InsulinApplication,
    isEditable: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleInvalidateClick: (() -> Unit)? = null
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }

    val timeString = remember(entry.timestamp) {
        Instant.ofEpochMilli(entry.timestamp.ms)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    val originString = when (entry.origin) {
        InsulinOrigin.Pump -> stringResource(id = R.string.insulin_origin_pump)
        InsulinOrigin.Manual -> stringResource(id = R.string.insulin_origin_manual)
    }

    ListItem(
        modifier = if (isEditable) Modifier.clickable(onClick = onEditClick) else Modifier,
        leadingContent = {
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
        },
        headlineContent = {
            Text(
                text = stringResource(id = R.string.insulin_unit_label_format, entry.amount.iu),
                style = if (entry.status == InsulinStatus.Invalidated) {
                    MaterialTheme.typography.bodyLarge.copy(
                        textDecoration = TextDecoration.LineThrough,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    MaterialTheme.typography.bodyLarge
                }
            )
        },
        supportingContent = {
            Column {
                Row {
                    Text(text = originString)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = entry.insulinType.name,
                        color = Color.DarkGray
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(entry.status)
                    if (entry.basal) CategoryBadge(stringResource(R.string.insulin_category_basal))
                    if (entry.correction) CategoryBadge(stringResource(R.string.insulin_category_correction))
                    if (entry.meal) CategoryBadge(stringResource(R.string.insulin_category_meal))
                }
            }
        },
        trailingContent = {
            var menuExpanded by remember { mutableStateOf(false) }
            val isInvalidated = entry.status == InsulinStatus.Invalidated
            val canInvalidate = onToggleInvalidateClick != null
            val hasActions = isEditable || canInvalidate

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = timeString,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                if (hasActions) {
                    Spacer(Modifier.width(4.dp))
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(id = CommonR.string.cd_more_options),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (isEditable) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(id = CommonR.string.cd_edit)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onEditClick()
                                    }
                                )
                            }
                            if (canInvalidate) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isInvalidated) stringResource(R.string.insulin_history_action_restore)
                                            else stringResource(R.string.insulin_history_action_invalidate)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Block,
                                            contentDescription = null,
                                            tint = if (isInvalidated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleInvalidateClick()
                                    }
                                )
                            }
                            if (isEditable) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(id = CommonR.string.action_delete)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteClick()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun DeferredBolusItem(
    deferredBolus: DeferredBolus,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
    val timeString = remember(deferredBolus.timestamp) {
        Instant.ofEpochMilli(deferredBolus.timestamp.ms)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    ListItem(
        leadingContent = {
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
        },
        headlineContent = {
            Text(
                text = stringResource(id = R.string.insulin_unit_label_format, deferredBolus.amount.iu),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        supportingContent = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(id = R.string.deferred_bolus_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(InsulinStatus.Scheduled)
                    CategoryBadge(stringResource(R.string.insulin_category_meal))
                }
            }
        },
        trailingContent = {
            var menuExpanded by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = timeString,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Spacer(Modifier.width(4.dp))
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(id = CommonR.string.cd_more_options),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(id = CommonR.string.cd_edit)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onEditClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(id = CommonR.string.action_delete)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun StatusBadge(status: InsulinStatus) {
    if (status == InsulinStatus.Confirmed) return

    val (text, containerColor, contentColor) = when (status) {
        InsulinStatus.Scheduled -> Triple(
            stringResource(R.string.insulin_status_scheduled),
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        InsulinStatus.Cancelled -> Triple(
            stringResource(R.string.insulin_status_cancelled),
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        InsulinStatus.Invalidated -> Triple(
            stringResource(R.string.insulin_status_invalidated),
            MaterialTheme.colorScheme.outlineVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        InsulinStatus.Confirmed -> return
    }

    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor,
        modifier = Modifier.padding(end = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            color = contentColor
        )
    }
}

@Composable
fun CategoryBadge(text: String) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.padding(end = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddManualInsulinDialog(
    availableInsulinTypes: List<InsulinType>,
    defaultInsulinType: InsulinType?,
    initialAmount: InsulinAmount = InsulinAmount.ZERO,
    initialTimestamp: Timestamp = Timestamp.now(),
    initialBasal: Boolean = false,
    initialCorrection: Boolean = false,
    initialMeal: Boolean = false,
    isEditMode: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (InsulinAmount, InsulinType, Timestamp, Boolean, Boolean, Boolean) -> Unit
) {
    var amount by remember { mutableDoubleStateOf(initialAmount.iu) }
    var timestamp by remember { mutableStateOf(initialTimestamp) }
    var basal by remember { mutableStateOf(initialBasal) }
    var correction by remember { mutableStateOf(initialCorrection) }
    var meal by remember { mutableStateOf(initialMeal) }
    var selectedInsulinType by remember { mutableStateOf(defaultInsulinType ?: availableInsulinTypes.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        titleText = if (isEditMode) stringResource(id = R.string.insulin_history_edit_manual_title)
        else stringResource(id = R.string.insulin_history_add_manual_title),
        content = {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .contentScrollIndicator(scrollState)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = stringResource(id = R.string.insulin_history_add_manual_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                if (availableInsulinTypes.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val selectedTypeText = selectedInsulinType?.let { type ->
                            if (!type.activeSubstance.isNullOrBlank()) "${type.name} (${type.activeSubstance})" else type.name
                        } ?: ""
                        OutlinedTextField(
                            value = selectedTypeText,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(id = R.string.insulin_profile_editor_insulin_type_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            availableInsulinTypes.forEach { type ->
                                val typeText = if (!type.activeSubstance.isNullOrBlank()) "${type.name} (${type.activeSubstance})" else type.name
                                DropdownMenuItem(
                                    text = { Text(typeText) },
                                    onClick = {
                                        selectedInsulinType = type
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(id = R.string.insulin_history_add_manual_time_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    val now = remember { Timestamp.now() }
                    val minTime = remember(now) { now.minusHours(10) }
                    val maxTime = remember(now) { now.plusHours(1) }
                    AbsoluteTimeStepper(
                        currentTime = timestamp,
                        onTimeChange = { timestamp = it },
                        minTime = minTime,
                        maxTime = maxTime,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(16.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(id = R.string.insulin_history_add_manual_amount_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    InsulinAmountStepper(
                        currentValue = amount,
                        onValueChange = { amount = it },
                        minValue = BOLUS_MIN,
                        maxValue = BOLUS_MAX
                    )
                }

                Spacer(Modifier.height(16.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { basal = !basal }) {
                        Checkbox(checked = basal, onCheckedChange = { basal = it })
                        Text(text = stringResource(R.string.insulin_category_basal))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { correction = !correction }) {
                        Checkbox(checked = correction, onCheckedChange = { correction = it })
                        Text(text = stringResource(R.string.insulin_category_correction))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { meal = !meal }) {
                        Checkbox(checked = meal, onCheckedChange = { meal = it })
                        Text(text = stringResource(R.string.insulin_category_meal))
                    }
                }
            }
        },
        confirmButton = {
            PrimaryButton(
                onClick = {
                    val type = selectedInsulinType
                    if (amount > 0 && type != null) {
                        onConfirm(InsulinAmount(amount), type, timestamp, basal, correction, meal)
                    }
                },
                enabled = amount > 0 && selectedInsulinType != null
            ) {
                Text(text = stringResource(id = CommonR.string.action_save))
            }
        },
        dismissButton = {
            NormalTextButton(onClick = onDismiss) {
                Text(text = stringResource(id = CommonR.string.cd_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditDeferredBolusDialog(
    initialAmount: InsulinAmount,
    initialTimestamp: Timestamp,
    onDismiss: () -> Unit,
    onConfirm: (InsulinAmount, Timestamp) -> Unit
) {
    var amount by remember { mutableDoubleStateOf(initialAmount.iu) }
    var timestamp by remember { mutableStateOf(initialTimestamp) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        titleText = stringResource(id = R.string.edit_deferred_bolus_title),
        content = {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .contentScrollIndicator(scrollState)
                    .verticalScroll(scrollState)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(id = R.string.insulin_history_add_manual_time_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    val now = remember { Timestamp.now() }
                    val minTime = remember(now, initialTimestamp) { if (initialTimestamp < now) initialTimestamp else now }
                    val maxTime = remember(now) { now.plusHours(6) }
                    AbsoluteTimeStepper(
                        currentTime = timestamp,
                        onTimeChange = { timestamp = it },
                        minTime = minTime,
                        maxTime = maxTime,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(16.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(id = R.string.insulin_history_add_manual_amount_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    InsulinAmountStepper(
                        currentValue = amount,
                        onValueChange = { amount = it },
                        minValue = BOLUS_MIN,
                        maxValue = BOLUS_MAX
                    )
                }
            }
        },
        confirmButton = {
            PrimaryButton(
                onClick = {
                    if (amount > 0) {
                        onConfirm(InsulinAmount(amount), timestamp)
                    }
                },
                enabled = amount > 0
            ) {
                Text(text = stringResource(id = CommonR.string.action_save))
            }
        },
        dismissButton = {
            NormalTextButton(onClick = onDismiss) {
                Text(text = stringResource(id = CommonR.string.cd_cancel))
            }
        }
    )
}

@Preview(showBackground = true, name = "Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Mode")
@Composable
fun HistoryPreview() {
    AppPreview {
        HistoryContent(
            uiState = HistoryUiState(),
            onNavigateUp = {}
        )
    }
}

@Preview(showBackground = true, name = "With Data")
@Composable
fun HistoryWithDataPreview() {
    val sampleInsulinType = InsulinType(name = "Fiasp", activeSubstance = "Insulin aspart", peak = Minutes(50.toShort()), dia = Minutes(300.toShort()))
    val sampleMealType = MealType(name = "Normal", components = listOf(CarbCurveComponentData(100, Minutes(45.toShort()))), cat = Minutes(180.toShort()))
    val sampleItems = listOf(
        HistoryTimelineItem.Deferred(
            DeferredBolus(id = 101, timestamp = Timestamp.now().plusHours(1), amount = InsulinAmount(1.5))
        ),
        HistoryTimelineItem.Meal(
            meal = MealEntry(id = 1, timestamp = Timestamp.now().minusHours(1), carbGrams = 45.0, mealType = sampleMealType),
            isEditable = true
        ),
        HistoryTimelineItem.Insulin(
            InsulinApplication(id = 1, timestamp = Timestamp.now().minusHours(1), amount = InsulinAmount(3.0), insulinType = sampleInsulinType, origin = InsulinOrigin.Manual, meal = true)
        ),
        HistoryTimelineItem.Insulin(
            InsulinApplication(id = 2, timestamp = Timestamp.now().minusHours(5), amount = InsulinAmount(2.5), insulinType = sampleInsulinType, origin = InsulinOrigin.Manual, basal = true)
        )
    )

    AppPreview {
        HistoryContent(
            uiState = HistoryUiState(timelineItems = sampleItems, allTimelineItems = sampleItems),
            onNavigateUp = {}
        )
    }
}