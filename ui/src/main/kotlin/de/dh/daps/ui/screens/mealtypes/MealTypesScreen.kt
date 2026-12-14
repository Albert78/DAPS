package de.dh.daps.ui.screens.mealtypes

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.common.domain.model.therapy.getDefaultMealTypes
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.MealTypeIcon
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.composables.isStandardMealType
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.theme.AppPreview
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import de.dh.daps.common.R as CommonR

@Composable
fun MealTypesScreen(
    viewModel: MealTypesViewModel,
    onNavigateToEditor: (String?) -> Unit,
    onNavigateUp: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    MealTypesContent(
        uiState = uiState,
        onToggleFavorite = { viewModel.toggleFavorite(it) },
        onDeleteMealType = { viewModel.deleteMealType(it) },
        onMoveMealTypeUp = { viewModel.moveMealTypeUp(it) },
        onMoveMealTypeDown = { viewModel.moveMealTypeDown(it) },
        onAddMealType = { onNavigateToEditor(null) },
        onEditMealType = { onNavigateToEditor(it.id) },
        onNavigateUp = onNavigateUp
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealTypesContent(
    uiState: MealTypesUiState,
    onToggleFavorite: (MealType) -> Unit,
    onDeleteMealType: (MealType) -> Unit,
    onMoveMealTypeUp: (MealType) -> Unit,
    onMoveMealTypeDown: (MealType) -> Unit,
    onAddMealType: () -> Unit,
    onEditMealType: (MealType) -> Unit,
    onNavigateUp: () -> Unit
) {
    var mealTypeToDelete by remember { mutableStateOf<MealType?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = screenTitle(stringResource(id = R.string.meal_types_screen_title)),
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(id = CommonR.string.cd_navigate_up)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddMealType) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(id = R.string.cd_add_meal_type)
                )
            }
        }
    ) { innerPadding ->
        if (uiState.mealTypes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(id = R.string.meal_types_empty_list),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            val listState = rememberLazyListState()

            var previousSize by remember { mutableIntStateOf(uiState.mealTypes.size) }

            LaunchedEffect(uiState.mealTypes.size) {
                if (uiState.mealTypes.size > previousSize) {
                    delay(100.milliseconds)
                    val targetIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    listState.animateScrollToItem(targetIndex)
                }
                previousSize = uiState.mealTypes.size
            }

            val favorites = remember(uiState.mealTypes) { uiState.mealTypes.filter { it.isFavorite } }
            val otherMealTypes = remember(uiState.mealTypes) { uiState.mealTypes.filter { !it.isFavorite } }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .contentScrollIndicator(listState),
                contentPadding = PaddingValues(bottom = 88.dp)
            ) {
                if (favorites.isNotEmpty()) {
                    item(key = "header_favorites") {
                        Text(
                            text = stringResource(id = R.string.meal_types_section_favorites),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
                        )
                    }
                    itemsIndexed(
                        items = favorites,
                        key = { _, mealType -> mealType.id }
                    ) { index, mealType ->
                        MealTypeItem(
                            mealType = mealType,
                            isFavorite = true,
                            canMoveUp = index > 0,
                            canMoveDown = index < favorites.size - 1,
                            onToggleFavorite = { onToggleFavorite(mealType) },
                            onMoveUp = { onMoveMealTypeUp(mealType) },
                            onMoveDown = { onMoveMealTypeDown(mealType) },
                            onDelete = { mealTypeToDelete = mealType },
                            onClick = { onEditMealType(mealType) }
                        )
                        HorizontalDivider()
                    }
                }

                if (otherMealTypes.isNotEmpty()) {
                    item(key = "header_other") {
                        Text(
                            text = stringResource(id = R.string.meal_types_section_other),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
                        )
                    }
                    itemsIndexed(
                        items = otherMealTypes,
                        key = { _, mealType -> mealType.id }
                    ) { _, mealType ->
                        MealTypeItem(
                            mealType = mealType,
                            isFavorite = false,
                            canMoveUp = false,
                            canMoveDown = false,
                            onToggleFavorite = { onToggleFavorite(mealType) },
                            onMoveUp = {},
                            onMoveDown = {},
                            onDelete = { mealTypeToDelete = mealType },
                            onClick = { onEditMealType(mealType) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    val targetMealType = mealTypeToDelete
    if (targetMealType != null) {
        AppAlertDialog(
            titleText = stringResource(id = R.string.delete_meal_type_title),
            confirmButtonText = stringResource(id = CommonR.string.action_delete),
            onConfirm = {
                mealTypeToDelete = null
                onDeleteMealType(targetMealType)
            },
            dismissButtonText = stringResource(id = android.R.string.cancel),
            onDismissRequest = { mealTypeToDelete = null },
        ) {
            Text(stringResource(id = R.string.delete_meal_type_message, targetMealType.name))
        }
    }
}

@Composable
fun MealTypeItem(
    mealType: MealType,
    isFavorite: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleFavorite: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(mealType.name) },
        supportingContent = {
            Text(stringResource(id = CommonR.string.duration_minutes_format, mealType.cat.value))
        },
        leadingContent = {
            MealTypeIcon(
                mealType = mealType,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = stringResource(id = R.string.cd_favorite_toggle),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete, enabled = !mealType.isStandardMealType()) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(id = CommonR.string.action_delete)
                        )
                    }
                }
                if (isFavorite) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = stringResource(id = CommonR.string.cd_move_up)
                            )
                        }
                        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(id = CommonR.string.cd_move_down)
                            )
                        }
                    }
                }
            }
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun getPreviewMealTypes(): List<MealType> = getDefaultMealTypes(LocalContext.current)

@Preview(showBackground = true, name = "With Items - Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "With 3 Items - Dark Mode")
@Composable
fun MealTypesWithItemsPreview() {
    AppPreview {
        MealTypesContent(
            uiState = MealTypesUiState(mealTypes = getPreviewMealTypes()),
            onToggleFavorite = {},
            onDeleteMealType = {},
            onMoveMealTypeUp = {},
            onMoveMealTypeDown = {},
            onAddMealType = {},
            onEditMealType = {},
            onNavigateUp = {}
        )
    }
}

@Preview(showBackground = true, name = "Empty - Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Empty - Dark Mode")
@Composable
fun MealTypesEmptyPreview() {
    AppPreview {
        MealTypesContent(
            uiState = MealTypesUiState(),
            onToggleFavorite = {},
            onDeleteMealType = {},
            onMoveMealTypeUp = {},
            onMoveMealTypeDown = {},
            onAddMealType = {},
            onEditMealType = {},
            onNavigateUp = {}
        )
    }
}