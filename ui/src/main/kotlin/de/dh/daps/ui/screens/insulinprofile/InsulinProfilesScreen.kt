package de.dh.daps.ui.screens.insulinprofile

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.dh.daps.common.domain.model.data.Block
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.InsulinProfile
import de.dh.daps.common.domain.model.therapy.InsulinType
import de.dh.daps.common.domain.model.therapy.ProfileInsulinSetting
import de.dh.daps.ui.R
import de.dh.daps.ui.common.composables.AppAlertDialog
import de.dh.daps.ui.common.composables.contentScrollIndicator
import de.dh.daps.ui.common.composables.screenTitle
import de.dh.daps.ui.common.theme.AppPreview
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import de.dh.daps.common.R as CommonR

@Composable
fun InsulinProfilesScreen(
    viewModel: InsulinProfilesViewModel,
    onNavigateUp: () -> Unit,
    onNavigateToEditor: (Long?) -> Unit,
    onNavigateToCopy: (Long, String) -> Unit,
    title: String = stringResource(id = R.string.insulin_profiles_screen_title)
) {
    val uiState by viewModel.uiState.collectAsState()

    InsulinProfilesContent(
        uiState = uiState,
        title = title,
        onNavigateUp = onNavigateUp,
        onAddProfile = { onNavigateToEditor(null) },
        onEditProfile = { profile -> onNavigateToEditor(profile.id) },
        onDeleteProfile = { profile -> viewModel.deleteInsulinProfile(profile) },
        onCopyProfile = { profile, copyName ->
            onNavigateToCopy(profile.id, copyName) }
    )
}

@Composable
fun InsulinProfilesContent(
    uiState: InsulinProfilesUiState,
    onNavigateUp: () -> Unit,
    onAddProfile: () -> Unit,
    onEditProfile: (InsulinProfile) -> Unit,
    onDeleteProfile: (InsulinProfile) -> Unit,
    onCopyProfile: (InsulinProfile, String) -> Unit,
    title: String = stringResource(id = R.string.insulin_profiles_screen_title)
) {
    var profileToDelete by remember { mutableStateOf<InsulinProfile?>(null) }

    InsulinProfileList(
        uiState = uiState,
        title = title,
        onNavigateUp = onNavigateUp,
        onAddProfile = onAddProfile,
        onEditProfile = onEditProfile,
        onDeleteProfile = { profileToDelete = it },
        onCopyProfile = onCopyProfile
    )

    val targetProfile = profileToDelete
    if (targetProfile != null) {
        AppAlertDialog(
            titleText = stringResource(id = R.string.delete_insulin_profile_title),
            confirmButtonText = stringResource(id = CommonR.string.action_delete),
            onConfirm = {
                val profile = profileToDelete
                profileToDelete = null
                if (profile != null) {
                    onDeleteProfile(profile)
                }
            },
            dismissButtonText = stringResource(id = android.R.string.cancel),
            onDismissRequest = { profileToDelete = null },
        ) {
            Text(stringResource(id = R.string.delete_insulin_profile_message, targetProfile.name))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsulinProfileList(
    uiState: InsulinProfilesUiState,
    onNavigateUp: () -> Unit,
    onAddProfile: () -> Unit,
    onEditProfile: (InsulinProfile) -> Unit,
    onDeleteProfile: (InsulinProfile) -> Unit,
    onCopyProfile: (InsulinProfile, String) -> Unit,
    title: String = stringResource(id = R.string.insulin_profiles_screen_title)
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = screenTitle(title),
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
            FloatingActionButton(onClick = onAddProfile) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(id = R.string.cd_add_insulin_profile)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                val listState = rememberLazyListState()

                var previousSize by remember { mutableIntStateOf(uiState.profiles.size) }

                LaunchedEffect(uiState.profiles.size) {
                    if (uiState.profiles.size > previousSize) {
                        delay(100.milliseconds)
                        val targetIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                        listState.animateScrollToItem(targetIndex)
                    }
                    previousSize = uiState.profiles.size
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .contentScrollIndicator(listState),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(uiState.profiles.size) { index ->
                        val profile = uiState.profiles[index]
                        val isActive = uiState.isProfileActive(profile)
                        val canDelete = uiState.canDeleteProfile(profile)
                        ListItem(
                            headlineContent = { Text(profile.name) },
                            supportingContent = if (isActive) {
                                {
                                    Text(
                                        text = stringResource(id = R.string.current_therapy_active_badge),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else null,
                            modifier = Modifier
                                .padding(8.dp)
                                .clickable { onEditProfile(profile) },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val copyName = stringResource(R.string.insulin_profile_copy_template, profile.name)
                                    IconButton(onClick = { onCopyProfile(profile, copyName) }) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = stringResource(id = R.string.cd_copy_insulin_profile)
                                        )
                                    }
                                    IconButton(onClick = { onDeleteProfile(profile) }, enabled = canDelete) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = stringResource(id = R.string.cd_delete_insulin_profile)
                                        )
                                    }
                                }
                            },
                            tonalElevation = 2.dp
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Light Mode")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Mode")
@Composable
private fun InsulinProfilesPreview() {
    val sampleInsulinType = InsulinType(name = "Humalog", activeSubstance = "Insulin lispro", dia = Minutes.ofHours(5), peak = Minutes.ofHours(1))
    val sampleProfiles = listOf(
        InsulinProfile(
            id = 1,
            name = "Normal",
            basalBlocks = listOf(Block(Minutes.ofHours(24), 0.8)),
            isfBlocks = listOf(Block(Minutes.ofHours(24), 50.0)),
            crBlocks = listOf(Block(Minutes.ofHours(24), 10.0)),
            insulinSettings = listOf(
                ProfileInsulinSetting(
                    insulinType = sampleInsulinType,
                    dia = sampleInsulinType.dia,
                    peak = sampleInsulinType.peak
                )
            )
        ),
        InsulinProfile(
            id = 2,
            name = "Sport",
            basalBlocks = listOf(Block(Minutes.ofHours(24), 0.5)),
            isfBlocks = listOf(Block(Minutes.ofHours(24), 80.0)),
            crBlocks = listOf(Block(Minutes.ofHours(24), 15.0)),
            insulinSettings = listOf(
                ProfileInsulinSetting(
                    insulinType = sampleInsulinType,
                    dia = sampleInsulinType.dia,
                    peak = sampleInsulinType.peak
                )
            )
        )
    )

    AppPreview {
        InsulinProfilesContent(
            uiState = InsulinProfilesUiState(profiles = sampleProfiles),
            onNavigateUp = {},
            onAddProfile = {},
            onEditProfile = {},
            onDeleteProfile = {},
            onCopyProfile = { _, _ -> }
        )
    }
}