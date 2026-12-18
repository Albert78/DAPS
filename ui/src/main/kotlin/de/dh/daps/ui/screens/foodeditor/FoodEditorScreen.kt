package de.dh.daps.ui.screens.foodeditor

import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.CarbsUnit
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.NormalTextButton
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.formatters.carbsUnitLabel
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.util.OrientedImage
import de.dh.daps.common.R as CommonR

private data class InitialFoodEditorValues(
    val name: String,
    val description: String,
    val portionSize: String,
    val carbsGrams: String,
    val selectedMealTypeId: String?,
    val category: String,
    val notes: String,
    val imagePaths: List<String>,
    val isFavorite: Boolean
)

@Composable
fun FoodEditorScreen(
    viewModel: FoodEditorViewModel,
    onNavigateUp: () -> Unit,
    onNavigateToPhotoDetail: (foodId: Long, initialIndex: Int) -> Unit = { _, _ -> }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    FoodEditorContent(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onNavigateToPhotoDetail = onNavigateToPhotoDetail,
        onNameChanged = viewModel::onNameChanged,
        onDescriptionChanged = viewModel::onDescriptionChanged,
        onPortionSizeChanged = viewModel::onPortionSizeChanged,
        onCarbsGramsChanged = viewModel::onCarbsGramsChanged,
        onMealTypeSelected = viewModel::onMealTypeSelected,
        onCategoryChanged = viewModel::onCategoryChanged,
        onNotesChanged = viewModel::onNotesChanged,
        onFavoriteToggled = viewModel::onFavoriteToggled,
        onPhotosAdded = viewModel::onPhotosAdded,
        onRequestCameraPhoto = viewModel::prepareCameraPhotoUri,
        onCameraPhotoCaptured = viewModel::onCameraPhotoCaptured,
        onPhotoRemoved = viewModel::onPhotoRemoved,
        onSave = { viewModel.saveFoodItem(onSuccess = onNavigateUp) },
        onDelete = { viewModel.deleteFoodItem(onSuccess = onNavigateUp) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodEditorContent(
    uiState: FoodEditorUiState,
    onNavigateUp: () -> Unit,
    onNavigateToPhotoDetail: (foodId: Long, initialIndex: Int) -> Unit = { _, _ -> },
    onNameChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onPortionSizeChanged: (String) -> Unit,
    onCarbsGramsChanged: (String) -> Unit,
    onMealTypeSelected: (String?) -> Unit,
    onCategoryChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onFavoriteToggled: () -> Unit,
    onPhotosAdded: (List<Uri>) -> Unit,
    onRequestCameraPhoto: () -> Pair<Uri, String>? = { null },
    onCameraPhotoCaptured: (String, Boolean) -> Unit = { _, _ -> },
    onPhotoRemoved: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit
) {
    var showDiscardConfirmation by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAddPhotoOptionsDialog by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var pendingCameraPath by remember { mutableStateOf<String?>(null) }
    var mealTypeDropdownExpanded by remember { mutableStateOf(false) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    val initialValues = remember(uiState.isLoading) {
        if (!uiState.isLoading) {
            InitialFoodEditorValues(
                name = uiState.name,
                description = uiState.description,
                portionSize = uiState.portionSize,
                carbsGrams = uiState.carbsGrams,
                selectedMealTypeId = uiState.selectedMealTypeId,
                category = uiState.category,
                notes = uiState.notes,
                imagePaths = uiState.imagePaths,
                isFavorite = uiState.isFavorite
            )
        } else null
    }

    val hasChanges = remember(
        uiState.name,
        uiState.description,
        uiState.portionSize,
        uiState.carbsGrams,
        uiState.selectedMealTypeId,
        uiState.category,
        uiState.notes,
        uiState.imagePaths,
        uiState.isFavorite,
        initialValues
    ) {
        if (initialValues == null) false
        else {
            uiState.name != initialValues.name ||
                    uiState.description != initialValues.description ||
                    uiState.portionSize != initialValues.portionSize ||
                    uiState.carbsGrams != initialValues.carbsGrams ||
                    uiState.selectedMealTypeId != initialValues.selectedMealTypeId ||
                    uiState.category != initialValues.category ||
                    uiState.notes != initialValues.notes ||
                    uiState.imagePaths != initialValues.imagePaths ||
                    uiState.isFavorite != initialValues.isFavorite
        }
    }

    fun handleBack() {
        if (hasChanges) {
            showDiscardConfirmation = true
        } else {
            onNavigateUp()
        }
    }

    BackHandler(onBack = ::handleBack)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPhotosAdded(uris)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        pendingCameraPath?.let { path ->
            onCameraPhotoCaptured(path, success)
            pendingCameraPath = null
        }
    }

    val isEditing = uiState.id != ID_UNDEFINED
    val titleRes = if (isEditing) R.string.food_editor_title_edit else R.string.food_editor_title_new

    Scaffold(
        topBar = {
            TopAppBar(
                title = screenTitle(stringResource(id = titleRes)),
                navigationIcon = {
                    IconButton(onClick = ::handleBack) {
                        Icon(
                            imageVector = if (hasChanges) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(
                                id = if (hasChanges) CommonR.string.cd_cancel
                                else CommonR.string.cd_navigate_up
                            )
                        )
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(id = CommonR.string.action_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(
                        onClick = onSave,
                        enabled = !uiState.isSaving && uiState.isSaveEnabled
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(id = CommonR.string.action_save)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .contentScrollIndicator(scrollState)
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Multi-Photo Picker Section
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (uiState.imagePaths.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(uiState.imagePaths, key = { it }) { path ->
                                    Box(
                                        modifier = Modifier
                                            .size(120.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                if (uiState.id != ID_UNDEFINED) {
                                                    val idx = uiState.imagePaths.indexOf(path).coerceAtLeast(0)
                                                    onNavigateToPhotoDetail(uiState.id, idx)
                                                }
                                            }
                                    ) {
                                        OrientedImage(
                                            imagePath = path,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                            placeholder = {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.PhotoCamera,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        )

                                        // Delete Overlay Button
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(28.dp)
                                                .background(
                                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                                    shape = CircleShape
                                                )
                                                .clickable { onPhotoRemoved(path) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(id = R.string.food_editor_photo_remove),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { showAddPhotoOptionsDialog = true }
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddAPhoto,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.food_editor_photo_add)
                            )
                        }
                    }
                }

                // Name Field
                OutlinedTextField(
                    value = uiState.name,
                    onValueChange = onNameChanged,
                    label = { Text(stringResource(id = R.string.food_editor_name_label)) },
                    isError = uiState.nameError,
                    supportingText = if (uiState.nameError) {
                        { Text(stringResource(id = R.string.food_editor_name_required)) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Carbs Field
                OutlinedTextField(
                    value = uiState.carbsGrams,
                    onValueChange = onCarbsGramsChanged,
                    label = {
                        Text(
                            stringResource(
                                id = R.string.food_editor_carbs_label,
                                carbsUnitLabel(uiState.carbsUnit)
                            )
                        )
                    },
                    isError = uiState.carbsError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (uiState.carbsUnit == CarbsUnit.KE) KeyboardType.Decimal else KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Portion Size Field
                OutlinedTextField(
                    value = uiState.portionSize,
                    onValueChange = onPortionSizeChanged,
                    label = { Text(stringResource(id = R.string.food_editor_portion_size_label)) },
                    placeholder = { Text(stringResource(id = R.string.food_editor_portion_size_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Category Field
                val filteredCategories = remember(uiState.existingCategories, uiState.category) {
                    if (uiState.category.isBlank()) {
                        uiState.existingCategories
                    } else {
                        uiState.existingCategories.filter {
                            it.contains(uiState.category, ignoreCase = true)
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = categoryDropdownExpanded && filteredCategories.isNotEmpty(),
                    onExpandedChange = { categoryDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = uiState.category,
                        onValueChange = {
                            onCategoryChanged(it)
                            categoryDropdownExpanded = true
                        },
                        label = { Text(stringResource(id = R.string.food_editor_category_label)) },
                        placeholder = { Text(stringResource(id = R.string.food_editor_category_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, true)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (filteredCategories.isNotEmpty()) {
                        ExposedDropdownMenu(
                            expanded = categoryDropdownExpanded,
                            onDismissRequest = { categoryDropdownExpanded = false }
                        ) {
                            filteredCategories.forEach { categoryOption ->
                                DropdownMenuItem(
                                    text = { Text(categoryOption) },
                                    onClick = {
                                        onCategoryChanged(categoryOption)
                                        categoryDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Suggestion Chips below Category Field
                if (uiState.existingCategories.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        items(uiState.existingCategories) { categoryOption ->
                            SuggestionChip(
                                onClick = {
                                    onCategoryChanged(categoryOption)
                                    categoryDropdownExpanded = false
                                },
                                label = { Text(categoryOption) }
                            )
                        }
                    }
                }

                // Meal Type Dropdown
                if (uiState.availableMealTypes.isNotEmpty()) {
                    val selectedMealType = uiState.availableMealTypes.find { it.id == uiState.selectedMealTypeId }
                    ExposedDropdownMenuBox(
                        expanded = mealTypeDropdownExpanded,
                        onExpandedChange = { mealTypeDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedMealType?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(id = R.string.food_editor_food_type_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = mealTypeDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = mealTypeDropdownExpanded,
                            onDismissRequest = { mealTypeDropdownExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.food_editor_meal_type_none)) },
                                onClick = {
                                    onMealTypeSelected(null)
                                    mealTypeDropdownExpanded = false
                                }
                            )
                            uiState.availableMealTypes.forEach { mealType ->
                                DropdownMenuItem(
                                    text = { Text(mealType.name) },
                                    onClick = {
                                        onMealTypeSelected(mealType.id)
                                        mealTypeDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Favorite Switch Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = if (uiState.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(id = R.string.food_editor_favorite_label),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    Switch(
                        checked = uiState.isFavorite,
                        onCheckedChange = { onFavoriteToggled() }
                    )
                }

                // Description Field
                OutlinedTextField(
                    value = uiState.description,
                    onValueChange = onDescriptionChanged,
                    label = { Text(stringResource(id = R.string.food_editor_description_label)) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Notes Field
                OutlinedTextField(
                    value = uiState.notes,
                    onValueChange = onNotesChanged,
                    label = { Text(stringResource(id = R.string.food_editor_notes_label)) },
                    minLines = 3,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Save Button
                Button(
                    onClick = onSave,
                    enabled = !uiState.isSaving && uiState.isSaveEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(stringResource(id = CommonR.string.action_save))
                    }
                }
            }
        }
    }

    // Photo Add Options Dialog (Camera vs Gallery)
    if (showAddPhotoOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showAddPhotoOptionsDialog = false },
            title = { Text(stringResource(id = R.string.food_editor_photo_add)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            showAddPhotoOptionsDialog = false
                            val cameraTarget = onRequestCameraPhoto()
                            if (cameraTarget != null) {
                                pendingCameraPath = cameraTarget.second
                                cameraLauncher.launch(cameraTarget.first)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(stringResource(id = R.string.food_editor_photo_take))
                        }
                    }

                    TextButton(
                        onClick = {
                            showAddPhotoOptionsDialog = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(stringResource(id = R.string.food_editor_photo_gallery))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddPhotoOptionsDialog = false }) {
                    Text(stringResource(id = CommonR.string.cd_cancel))
                }
            }
        )
    }

    // Photo Preview Dialog
    previewImagePath?.let { path ->
        AlertDialog(
            onDismissRequest = { previewImagePath = null },
            confirmButton = {
                TextButton(onClick = { previewImagePath = null }) {
                    Text(stringResource(id = CommonR.string.cd_close))
                }
            },
            text = {
                OrientedImage(
                    imagePath = path,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(id = R.string.food_editor_delete_title)) },
            text = { Text(stringResource(id = R.string.food_editor_delete_message, uiState.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete()
                        showDeleteDialog = false
                    }
                ) {
                    Text(stringResource(id = CommonR.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(id = CommonR.string.cd_cancel))
                }
            }
        )
    }

    // Discard / Save Confirmation Dialog
    if (showDiscardConfirmation) {
        AppAlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            titleText = stringResource(id = R.string.food_editor_discard_title),
            content = { Text(stringResource(id = R.string.food_editor_discard_message)) },
            confirmButton = {
                NormalTextButton(
                    onClick = {
                        showDiscardConfirmation = false
                        onSave()
                    },
                    enabled = !uiState.nameError && !uiState.carbsError && !uiState.isSaving
                ) {
                    Text(stringResource(id = CommonR.string.action_save))
                }
            },
            dismissButton = {
                NormalTextButton(onClick = {
                    showDiscardConfirmation = false
                    onNavigateUp()
                }) {
                    Text(stringResource(id = R.string.discard_confirm_button))
                }
            }
        )
    }
}

@Preview(showBackground = true, name = "New Food Item - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "New Food Item - Dark")
@Composable
fun FoodEditorNewPreview() {
    AppPreview {
        FoodEditorContent(
            uiState = FoodEditorUiState(
                isLoading = false
            ),
            onNavigateUp = {},
            onNameChanged = {},
            onDescriptionChanged = {},
            onPortionSizeChanged = {},
            onCarbsGramsChanged = {},
            onMealTypeSelected = {},
            onCategoryChanged = {},
            onNotesChanged = {},
            onFavoriteToggled = {},
            onPhotosAdded = {},
            onPhotoRemoved = {},
            onSave = {},
            onDelete = {}
        )
    }
}

@Preview(showBackground = true, name = "Edit Food Item - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Edit Food Item - Dark")
@Composable
fun FoodEditorEditPreview() {
    AppPreview {
        FoodEditorContent(
            uiState = FoodEditorUiState(
                id = 1L,
                name = "Apfel",
                description = "Frischer Apfel aus der Region",
                portionSize = "1 Stück (120g)",
                carbsGrams = "15",
                category = "Obst",
                notes = "Sehr bekömmlich",
                isFavorite = true,
                isLoading = false
            ),
            onNavigateUp = {},
            onNameChanged = {},
            onDescriptionChanged = {},
            onPortionSizeChanged = {},
            onCarbsGramsChanged = {},
            onMealTypeSelected = {},
            onCategoryChanged = {},
            onNotesChanged = {},
            onFavoriteToggled = {},
            onPhotosAdded = {},
            onPhotoRemoved = {},
            onSave = {},
            onDelete = {}
        )
    }
}