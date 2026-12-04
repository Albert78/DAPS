package de.dh.daps.ui.screens.foodlibrary

import android.content.res.Configuration
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.dh.daps.common.domain.model.food.FoodItem
import de.dh.daps.common.domain.model.food.FoodSearchManager
import de.dh.daps.common.domain.model.food.FoodSortOrder
import de.dh.daps.common.domain.model.therapy.getDefaultFoodItems
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.formatters.carbsGramsValue
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.common.R as CommonR

@Composable
fun FoodLibraryScreen(
    viewModel: FoodLibraryViewModel,
    onNavigateUp: () -> Unit,
    onNavigateToEditor: (foodId: Long?) -> Unit,
    onNavigateToPhotoDetail: (title: String, portionSize: String, imagePaths: List<String>, initialIndex: Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    FoodLibraryContent(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onNavigateToEditor = onNavigateToEditor,
        onNavigateToPhotoDetail = onNavigateToPhotoDetail,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onCategorySelected = viewModel::onCategorySelected,
        onToggleFavoritesOnly = viewModel::onToggleFavoritesOnly,
        onSortOrderChanged = viewModel::onSortOrderChanged,
        onToggleFavorite = viewModel::onToggleFavorite,
        onDeleteFoodItem = viewModel::onDeleteFoodItem
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodLibraryContent(
    uiState: FoodLibraryUiState,
    onNavigateUp: () -> Unit,
    onNavigateToEditor: (foodId: Long?) -> Unit,
    onNavigateToPhotoDetail: (title: String, portionSize: String, imagePaths: List<String>, initialIndex: Int) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onSortOrderChanged: (FoodSortOrder) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onDeleteFoodItem: (Long) -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<FoodItem?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = screenTitle(stringResource(id = R.string.food_library_screen_title)),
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
            FloatingActionButton(
                onClick = { onNavigateToEditor(null) }
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(id = R.string.cd_add_food_item)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // Search Input
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(stringResource(id = R.string.food_library_search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChanged("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(id = CommonR.string.cd_close)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            // Category Chips Row
            if (uiState.categories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategory == null,
                            onClick = { onCategorySelected(null) },
                            label = { Text(stringResource(id = R.string.food_library_filter_all)) }
                        )
                    }
                    items(uiState.categories) { category ->
                        FilterChip(
                            selected = uiState.selectedCategory == category,
                            onClick = {
                                if (uiState.selectedCategory == category) {
                                    onCategorySelected(null)
                                } else {
                                    onCategorySelected(category)
                                }
                            },
                            label = { Text(category) }
                        )
                    }
                }
            }

            // Favorites Filter & Sort Actions Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = uiState.onlyFavorites,
                    onClick = onToggleFavoritesOnly,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(stringResource(id = R.string.food_library_filter_favorites)) }
                )

                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = stringResource(id = R.string.food_library_sort_by)
                        )
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(id = R.string.food_library_sort_name_asc)) },
                            onClick = {
                                onSortOrderChanged(FoodSortOrder.NAME_ASC)
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(id = R.string.food_library_sort_name_desc)) },
                            onClick = {
                                onSortOrderChanged(FoodSortOrder.NAME_DESC)
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(id = R.string.food_library_sort_carbs_asc)) },
                            onClick = {
                                onSortOrderChanged(FoodSortOrder.CARBS_ASC)
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(id = R.string.food_library_sort_carbs_desc)) },
                            onClick = {
                                onSortOrderChanged(FoodSortOrder.CARBS_DESC)
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(id = R.string.food_library_sort_category_asc)) },
                            onClick = {
                                onSortOrderChanged(FoodSortOrder.CATEGORY_ASC)
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(id = R.string.food_library_sort_favorites_first)) },
                            onClick = {
                                onSortOrderChanged(FoodSortOrder.FAVORITES_FIRST)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            // Food Items List
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (uiState.filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val emptyText = if (uiState.items.isEmpty()) {
                        stringResource(id = R.string.food_library_empty_desc)
                    } else {
                        stringResource(id = R.string.food_library_empty_title)
                    }
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .contentScrollIndicator(listState),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.filteredItems, key = { it.id }) { item ->
                        val dismissState = rememberSwipeToDismissBoxState()

                        androidx.compose.runtime.LaunchedEffect(dismissState.targetValue) {
                            if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                                itemToDelete = item
                                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                            }
                        }

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = true,
                            backgroundContent = {
                                val color = if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    Color.Transparent
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CardDefaults.shape)
                                        .background(color)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = stringResource(id = CommonR.string.action_delete),
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        ) {
                            FoodItemCard(
                                item = item,
                                onClick = { onNavigateToEditor(item.id) },
                                onPhotoClick = { path ->
                                    val idx = item.imagePaths.indexOf(path).coerceAtLeast(0)
                                    onNavigateToPhotoDetail(item.name, item.portionSize, item.imagePaths, idx)
                                },
                                onToggleFavorite = { onToggleFavorite(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog
    itemToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text(stringResource(id = R.string.food_editor_delete_title)) },
            text = { Text(stringResource(id = R.string.food_editor_delete_message, item.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFoodItem(item.id)
                        itemToDelete = null
                    }
                ) {
                    Text(stringResource(id = CommonR.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text(stringResource(id = CommonR.string.cd_cancel))
                }
            }
        )
    }
}

@Composable
fun FoodItemCard(
    item: FoodItem,
    onClick: () -> Unit,
    onPhotoClick: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Food Thumbnail
            val firstPath = item.imagePaths.firstOrNull()
            Box(
                modifier = if (firstPath != null) {
                    Modifier.clickable { onPhotoClick(firstPath) }
                } else Modifier
            ) {
                FoodImageThumbnail(
                    imagePath = firstPath,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                if (item.imagePaths.size > 1) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(topStart = 4.dp, bottomEnd = 8.dp),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Text(
                            text = "📷 ${item.imagePaths.size}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Details Column
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (item.portionSize.isNotEmpty() || item.description.isNotEmpty()) {
                    Text(
                        text = item.portionSize.ifEmpty { item.description },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Carbs Badge
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.food_library_carbs_format, carbsGramsValue(item.carbsGrams)),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    if (item.category.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Favorite Icon Button
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(id = R.string.cd_food_item_favorite),
                    tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FoodImageThumbnail(
    imagePath: String?,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(imagePath) {
        if (!imagePath.isNullOrEmpty()) {
            try {
                BitmapFactory.decodeFile(imagePath)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true, name = "With Items - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "With Items - Dark")
@Composable
fun FoodLibraryWithDataPreview() {
    val sampleItems = getDefaultFoodItems().mapIndexed { index, item ->
        item.copy(id = (index + 1).toLong())
    }

    AppPreview {
        FoodLibraryContent(
            uiState = FoodLibraryUiState(
                isLoading = false,
                items = sampleItems,
                filteredItems = sampleItems,
                categories = FoodSearchManager.extractCategories(sampleItems),
                searchQuery = "",
                selectedCategory = null,
                onlyFavorites = false,
                sortOrder = FoodSortOrder.NAME_ASC
            ),
            onNavigateUp = {},
            onNavigateToEditor = {},
            onNavigateToPhotoDetail = { _, _, _, _ -> },
            onSearchQueryChanged = {},
            onCategorySelected = {},
            onToggleFavoritesOnly = {},
            onSortOrderChanged = {},
            onToggleFavorite = {},
            onDeleteFoodItem = {}
        )
    }
}

@Preview(showBackground = true, name = "Empty - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Empty - Dark")
@Composable
fun FoodLibraryEmptyPreview() {
    AppPreview {
        FoodLibraryContent(
            uiState = FoodLibraryUiState(
                isLoading = false,
                items = emptyList(),
                filteredItems = emptyList()
            ),
            onNavigateUp = {},
            onNavigateToEditor = {},
            onNavigateToPhotoDetail = { _, _, _, _ -> },
            onSearchQueryChanged = {},
            onCategorySelected = {},
            onToggleFavoritesOnly = {},
            onSortOrderChanged = {},
            onToggleFavorite = {},
            onDeleteFoodItem = {}
        )
    }
}