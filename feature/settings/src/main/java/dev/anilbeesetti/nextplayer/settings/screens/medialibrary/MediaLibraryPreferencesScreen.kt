package dev.anilbeesetti.nextplayer.settings.screens.medialibrary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.ThumbnailGenerationStrategy
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.CancelButton
import dev.anilbeesetti.nextplayer.core.ui.components.ClickablePreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.DoneButton
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSlider
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.WatchHistoryConfirmationDialog
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusGroup
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusItem
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedPageContainer
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedScaffoldContainerColor
import kotlin.math.roundToInt

@Composable
fun MediaLibraryPreferencesScreen(viewModel: MediaLibraryPreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    MediaLibraryPreferencesScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun MediaLibraryPreferencesScreenContent(
    state: MediaLibraryPreferencesUiState,
    onAction: (MediaLibraryPreferencesUiEvent) -> Unit,
) {
    val preferences = state.preferences
    var enableHistoryConfirmation by rememberSaveable { mutableStateOf<Boolean?>(value = null) }
    var showTmdbKeyDialog by rememberSaveable { mutableStateOf(false) }

    val focusState = rememberRestorableFocusState()

    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            NextTopAppBar(
                title = stringResource(id = R.string.media_library),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            onAction(MediaLibraryPreferencesUiEvent.NavigateUp)
                        },
                        modifier = Modifier.tvFocusDown(focusState.requester),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                        )
                    }
                },
            )
        },
        containerColor = frostedScaffoldContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.copy(bottom = 0.dp))
                .frostedPageContainer(fallbackColor = Color.Transparent),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(state = rememberScrollState())
                    .restorableFocusGroup(state = focusState)
                    .padding(bottom = innerPadding.calculateBottomPadding() + 16.dp)
                    .padding(horizontal = 16.dp),
            ) {
                ListSectionTitle(text = stringResource(id = R.string.media_library))
                Column(
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    PreferenceSwitch(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "mark_last_played",
                        ),
                        title = stringResource(id = R.string.mark_last_played_media),
                        description = stringResource(
                            id = R.string.mark_last_played_media_desc,
                        ),
                        icon = NextIcons.Check,
                        isChecked = preferences.markLastPlayedMedia,
                        onClick = {
                            onAction(MediaLibraryPreferencesUiEvent.ToggleMarkLastPlayedMedia)
                        },
                        isFirstItem = true,
                        isLastItem = false,
                    )
                    PreferenceSlider(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "mark_new_media",
                        ),
                        title = stringResource(id = R.string.mark_new_media),
                        description = if (preferences.newVideoThresholdDays == 0) {
                            stringResource(id = R.string.off)
                        } else {
                            pluralStringResource(
                                id = R.plurals.days_count,
                                preferences.newVideoThresholdDays,
                                preferences.newVideoThresholdDays,
                            )
                        },
                        icon = NextIcons.Update,
                        value = preferences.newVideoThresholdDays.toFloat(),
                        valueRange = 0f..30f,
                        steps = 29,
                        onValueChange = {
                            onAction(
                                MediaLibraryPreferencesUiEvent.UpdateNewVideoThreshold(
                                    it.roundToInt(),
                                ),
                            )
                        },
                        isLastItem = true,
                    )
                }

                ListSectionTitle(text = stringResource(id = R.string.tmdb_metadata))
                Column(
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    ClickablePreferenceItem(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "tmdb_api_key",
                        ),
                        title = stringResource(id = R.string.tmdb_api_key),
                        description = if (state.hasEffectiveTmdbKey) {
                            stringResource(id = R.string.tmdb_api_key_configured)
                        } else {
                            stringResource(id = R.string.tmdb_api_key_not_set)
                        },
                        icon = NextIcons.Key,
                        onClick = { showTmdbKeyDialog = true },
                        isFirstItem = true,
                        isLastItem = false,
                    )
                    ClickablePreferenceItem(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "tmdb_clear_cache",
                        ),
                        title = stringResource(id = R.string.tmdb_clear_cache),
                        description = stringResource(id = R.string.tmdb_clear_cache_desc),
                        icon = NextIcons.DeleteSweep,
                        onClick = { onAction(MediaLibraryPreferencesUiEvent.ClearTmdbCache) },
                        isFirstItem = false,
                        isLastItem = true,
                    )
                }

                ListSectionTitle(text = stringResource(id = R.string.scan))
                Column(
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    ClickablePreferenceItem(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "manage_folders",
                        ),
                        title = stringResource(id = R.string.manage_folders),
                        description = stringResource(id = R.string.manage_folders_desc),
                        icon = NextIcons.FolderOff,
                        onClick = { onAction(MediaLibraryPreferencesUiEvent.OpenFolders) },
                        isFirstItem = true,
                        isLastItem = true,
                    )
                }

                ListSectionTitle(text = stringResource(id = R.string.history))
                Column(
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    PreferenceSwitch(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "watch_history",
                        ),
                        title = stringResource(id = R.string.watch_history),
                        description = stringResource(id = R.string.watch_history_desc),
                        icon = NextIcons.History,
                        isChecked = !preferences.isHistoryPaused,
                        onClick = { enableHistoryConfirmation = preferences.isHistoryPaused },
                        isFirstItem = true,
                    )
                    PreferenceSwitch(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "network_watch_history",
                        ),
                        title = stringResource(id = R.string.network_watch_history),
                        description = stringResource(id = R.string.network_watch_history_desc),
                        icon = NextIcons.Network,
                        enabled = !preferences.isHistoryPaused,
                        isChecked = preferences.includeNetworkWatchHistory,
                        onClick = {
                            onAction(
                                MediaLibraryPreferencesUiEvent.ToggleIncludeNetworkWatchHistory,
                            )
                        },
                        isLastItem = true,
                    )
                }

                ListSectionTitle(text = stringResource(id = R.string.thumbnail))
                Column(
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    ClickablePreferenceItem(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "thumbnail",
                        ),
                        title = stringResource(id = R.string.thumbnail_generation),
                        description = when (preferences.thumbnailGenerationStrategy) {
                            ThumbnailGenerationStrategy.FIRST_FRAME -> stringResource(
                                id = R.string.first_frame,
                            )

                            ThumbnailGenerationStrategy.FRAME_AT_PERCENTAGE -> stringResource(
                                R.string.frame_at_position,
                            )

                            ThumbnailGenerationStrategy.HYBRID -> stringResource(
                                id = R.string.hybrid,
                            )
                        },
                        icon = NextIcons.Image,
                        onClick = { onAction(MediaLibraryPreferencesUiEvent.OpenThumbnails) },
                        isFirstItem = true,
                        isLastItem = true,
                    )
                }
            }
        }
    }

    if (showTmdbKeyDialog) {
        var apiKeyInput by rememberSaveable(preferences.tmdbApiKey) {
            mutableStateOf(preferences.tmdbApiKey)
        }
        NextDialog(
            onDismissRequest = { showTmdbKeyDialog = false },
            title = { Text(text = stringResource(id = R.string.tmdb_api_key)) },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NextOutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text(text = stringResource(id = R.string.tmdb_api_key_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(id = R.string.tmdb_api_key_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                DoneButton(
                    onClick = {
                        onAction(MediaLibraryPreferencesUiEvent.UpdateTmdbApiKey(apiKeyInput))
                        showTmdbKeyDialog = false
                    },
                )
            },
            dismissButton = {
                CancelButton(onClick = { showTmdbKeyDialog = false })
            },
        )
    }

    enableHistoryConfirmation?.let { enableHistory ->
        WatchHistoryConfirmationDialog(
            enableHistory = enableHistory,
            onConfirm = {
                onAction(
                    MediaLibraryPreferencesUiEvent.SetWatchHistoryEnabled(enabled = enableHistory),
                )
                enableHistoryConfirmation = null
            },
            onDismiss = { enableHistoryConfirmation = null },
        )
    }
}

@PreviewLightDark
@Composable
private fun MediaLibraryPreferencesScreenPreview() {
    NextPlayerTheme {
        MediaLibraryPreferencesScreenContent(
            state = MediaLibraryPreferencesUiState(),
            onAction = {},
        )
    }
}
