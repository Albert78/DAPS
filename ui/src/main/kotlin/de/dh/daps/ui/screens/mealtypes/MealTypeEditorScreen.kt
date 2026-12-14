package de.dh.daps.ui.screens.mealtypes

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.ID_MEAL_STANDARD
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.FramedCard
import de.dh.daps.ui.common.composables.MealTypeIcon
import de.dh.daps.ui.common.composables.NormalTextButton
import de.dh.daps.ui.common.composables.RoundOutlinedButton
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.composables.getStandardMealTypeDisplayName
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.theme.AppPreview
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import de.dh.daps.common.R as CommonR
import de.dh.daps.ui.common.R as UiCommonR

private data class InitialMealTypeValues(
    val id: String?,
    val name: String,
    val symbol: String?,
    val catInput: String,
    val components: List<CarbCurveComponentData>
)

@Composable
fun MealTypeEditorScreen(
    viewModel: MealTypeEditorViewModel,
    onNavigateUp: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    MealTypeEditorContent(
        uiState = uiState,
        onNameChange = viewModel::onNameChange,
        onSymbolChange = viewModel::onSymbolChange,
        onCatInputChange = viewModel::onCatInputChange,
        onComponentsChange = viewModel::onComponentsChange,
        onSave = { viewModel.save(onNavigateUp) },
        onNavigateUp = onNavigateUp
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealTypeEditorContent(
    uiState: MealTypeEditorUiState,
    onNameChange: (String) -> Unit,
    onSymbolChange: (String) -> Unit,
    onCatInputChange: (String) -> Unit,
    onComponentsChange: (List<CarbCurveComponentData>) -> Unit,
    onSave: () -> Unit,
    onNavigateUp: () -> Unit
) {
    var showDiscardConfirmation by remember { mutableStateOf(false) }

    val initialValues = remember(uiState.isLoading) {
        if (!uiState.isLoading) {
            InitialMealTypeValues(
                id = uiState.id,
                name = uiState.name,
                symbol = uiState.symbol,
                catInput = uiState.catInput,
                components = uiState.components
            )
        } else null
    }

    val hasChanges = remember(
        uiState.name,
        uiState.symbol,
        uiState.catInput,
        uiState.components,
        initialValues
    ) {
        if (initialValues == null) false
        else {
            uiState.name != initialValues.name ||
                    uiState.symbol != initialValues.symbol ||
                    uiState.catInput != initialValues.catInput ||
                    uiState.components != initialValues.components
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

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = screenTitle(
                    if (uiState.id == null) stringResource(R.string.meal_type_editor_title_new)
                    else stringResource(R.string.meal_type_editor_title_edit)
                ),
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
                    IconButton(
                        onClick = onSave,
                        enabled = uiState.isValid && !uiState.isSaving
                    ) {
                        Icon(imageVector = Icons.Default.Save, contentDescription = "Speichern")
                    }
                }
            )
        }
    ) { innerPadding ->
        val listState = rememberLazyListState()

        var previousComponentsSize by remember { mutableIntStateOf(uiState.components.size) }

        LaunchedEffect(uiState.components.size) {
            if (uiState.components.size > previousComponentsSize) {
                delay(100.milliseconds)
                val targetIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                listState.animateScrollToItem(targetIndex)
            }
            previousComponentsSize = uiState.components.size
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .contentScrollIndicator(listState),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OutlinedTextField(
                    value = uiState.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.meal_type_name_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    )
                )
            }

            item {
                FramedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val previewMealType = remember(uiState.id, uiState.name, uiState.symbol) {
                            MealType(
                                id = uiState.id ?: "",
                                name = uiState.name,
                                symbol = uiState.symbol,
                                components = listOf(CarbCurveComponentData(100, Minutes(30))),
                                cat = Minutes(180)
                            )
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                MealTypeIcon(
                                    mealType = previewMealType,
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        val standardDisplayName = previewMealType.getStandardMealTypeDisplayName()
                        if (standardDisplayName != null) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(UiCommonR.string.meal_type_standard_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = standardDisplayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))

                            OutlinedTextField(
                                value = uiState.symbol ?: "",
                                onValueChange = { newValue ->
                                    if (newValue.length <= 1) {
                                        onSymbolChange(newValue)
                                    }
                                },
                                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
                                singleLine = true,
                                modifier = Modifier.width(64.dp),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    imeAction = ImeAction.Next
                                )
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.meal_type_symbol_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.meal_type_symbol_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                MealTypeCarbAbsorptionChart(
                    cat = uiState.catMinutes ?: 180,
                    components = uiState.components
                )
            }

            item {
                OutlinedTextField(
                    value = uiState.catInput,
                    onValueChange = { newVal ->
                        if (newVal.all { it.isDigit() }) {
                            onCatInputChange(newVal)
                        }
                    },
                    label = { Text(stringResource(R.string.meal_type_cat_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    )
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.meal_type_components_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    val totalWeight = uiState.components.sumOf { it.weight }
                    if (totalWeight != 100) {
                        Text(
                            text = stringResource(R.string.error_meal_type_weights_sum),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            itemsIndexed(uiState.components) { index, component ->
                ComponentItem(
                    component = component,
                    onUpdate = { updated ->
                        val newList = uiState.components.toMutableList()
                        newList[index] = updated
                        onComponentsChange(newList)
                    },
                    onDelete = {
                        val newList = uiState.components.toMutableList()
                        newList.removeAt(index)
                        onComponentsChange(newList)
                    }
                )
            }

            item {
                RoundOutlinedButton(
                    onClick = {
                        val lastPeak = uiState.components.lastOrNull()?.peakMinutes
                        val defaultPeak = lastPeak?.let { it + Minutes(30) } ?: Minutes(30)
                        val newList = uiState.components.toMutableList()
                        newList.add(CarbCurveComponentData(0, defaultPeak))
                        onComponentsChange(newList)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Komponente hinzufügen")
                }
            }
        }
    }

    if (showDiscardConfirmation) {
        AppAlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            titleText = stringResource(id = R.string.meal_type_editor_discard_title),
            content = { Text(stringResource(id = R.string.meal_type_editor_discard_message)) },
            confirmButton = {
                NormalTextButton(
                    onClick = {
                        showDiscardConfirmation = false
                        onSave()
                    },
                    enabled = uiState.isValid && !uiState.isSaving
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

@Composable
fun ComponentItem(
    component: CarbCurveComponentData,
    onUpdate: (CarbCurveComponentData) -> Unit,
    onDelete: () -> Unit
) {
    FramedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = if (component.weight == 0) "" else component.weight.toString(),
                    onValueChange = { newVal ->
                        if (newVal.all { it.isDigit() }) {
                            val weight = if (newVal.isEmpty()) 0 else (newVal.toIntOrNull() ?: component.weight)
                            onUpdate(component.copy(weight = weight))
                        }
                    },
                    label = { Text(stringResource(R.string.meal_type_weight_label)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    )
                )
                OutlinedTextField(
                    value = if (component.peakMinutes.value == 0.toShort()) "" else component.peakMinutes.value.toString(),
                    onValueChange = { newVal ->
                        if (newVal.all { it.isDigit() }) {
                            val peak = if (newVal.isEmpty()) 0 else (newVal.toIntOrNull() ?: component.peakMinutes.value.toInt())
                            onUpdate(component.copy(peakMinutes = Minutes(peak.toShort())))
                        }
                    },
                    label = { Text(stringResource(R.string.meal_type_peak_label)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    )
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Löschen")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = if (component.riseTau.value == 0.toShort()) "" else component.riseTau.value.toString(),
                    onValueChange = { newVal ->
                        if (newVal.all { it.isDigit() }) {
                            val rise = if (newVal.isEmpty()) 0 else (newVal.toIntOrNull() ?: component.riseTau.value.toInt())
                            onUpdate(component.copy(riseTau = Minutes(rise.toShort())))
                        }
                    },
                    label = { Text(stringResource(R.string.meal_type_rise_tau_label)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    )
                )
                OutlinedTextField(
                    value = if (component.decayTau.value == 0.toShort()) "" else component.decayTau.value.toString(),
                    onValueChange = { newVal ->
                        if (newVal.all { it.isDigit() }) {
                            val decay = if (newVal.isEmpty()) 0 else (newVal.toIntOrNull() ?: component.decayTau.value.toInt())
                            onUpdate(component.copy(decayTau = Minutes(decay.toShort())))
                        }
                    },
                    label = { Text(stringResource(R.string.meal_type_decay_tau_label)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    )
                )
                Spacer(modifier = Modifier.width(48.dp))
            }
        }
    }
}

@Preview(showBackground = true, name = "Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Mode")
@Composable
fun MealTypeEditorPreview() {
    AppPreview {
        MealTypeEditorContent(
            uiState = MealTypeEditorUiState(
                name = "Normale Mahlzeit",
                catInput = "180",
                components = listOf(
                    CarbCurveComponentData(60, Minutes(30)),
                    CarbCurveComponentData(40, Minutes(90))
                )
            ),
            onNameChange = {},
            onSymbolChange = {},
            onCatInputChange = {},
            onComponentsChange = {},
            onSave = {},
            onNavigateUp = {}
        )
    }
}

@Preview(showBackground = true, name = "Standard Meal Type Editor")
@Preview(showBackground = true, name = "Standard Meal Type Editor Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun StandardMealTypeEditorPreview() {
    AppPreview {
        MealTypeEditorContent(
            uiState = MealTypeEditorUiState(
                id = ID_MEAL_STANDARD,
                name = "Standard Mahlzeit",
                catInput = "240",
                components = listOf(
                    CarbCurveComponentData(70, Minutes(75)),
                    CarbCurveComponentData(30, Minutes(150))
                )
            ),
            onNameChange = {},
            onSymbolChange = {},
            onCatInputChange = {},
            onComponentsChange = {},
            onSave = {},
            onNavigateUp = {}
        )
    }
}