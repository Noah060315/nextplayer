package dev.anilbeesetti.nextplayer.settings.screens.medialibrary

import android.widget.Toast
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.service.system.SystemService
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.data.tmdb.TmdbMetadataRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class MediaLibraryPreferencesViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
    private val tmdbMetadataRepository: TmdbMetadataRepository,
    private val systemService: SystemService,
    @InjectedParam internal var output: Output,
) : MviViewModel<MediaLibraryPreferencesUiState, MediaLibraryPreferencesUiEvent>() {

    data class Output(
        val navigateUp: () -> Unit,
        val openFolders: () -> Unit,
        val openThumbnails: () -> Unit,
    )

    private val stateInternal = MutableStateFlow(
        value = MediaLibraryPreferencesUiState(
            preferences = preferencesRepository.applicationPreferences.value,
            hasEffectiveTmdbKey = tmdbMetadataRepository.effectiveApiKey(
                preferencesRepository.applicationPreferences.value.tmdbApiKey,
            ).isNotEmpty(),
        ),
    )
    override val state: StateFlow<MediaLibraryPreferencesUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect { preferences ->
                stateInternal.update { currentState ->
                    currentState.copy(
                        preferences = preferences,
                        hasEffectiveTmdbKey = tmdbMetadataRepository.effectiveApiKey(
                            preferences.tmdbApiKey,
                        ).isNotEmpty(),
                    )
                }
            }
        }
    }

    override fun onAction(action: MediaLibraryPreferencesUiEvent) {
        when (action) {
            is MediaLibraryPreferencesUiEvent.NavigateUp -> output.navigateUp()

            is MediaLibraryPreferencesUiEvent.OpenFolders -> output.openFolders()

            is MediaLibraryPreferencesUiEvent.OpenThumbnails -> output.openThumbnails()

            is MediaLibraryPreferencesUiEvent.ToggleMarkLastPlayedMedia ->
                toggleMarkLastPlayedMedia()

            is MediaLibraryPreferencesUiEvent.SetWatchHistoryEnabled -> setWatchHistoryEnabled(
                action.enabled,
            )

            is MediaLibraryPreferencesUiEvent.ToggleIncludeNetworkWatchHistory ->
                toggleIncludeNetworkWatchHistory()

            is MediaLibraryPreferencesUiEvent.UpdateNewVideoThreshold -> updateNewVideoThreshold(
                action.days,
            )

            is MediaLibraryPreferencesUiEvent.UpdateTmdbApiKey -> updateTmdbApiKey(action.apiKey)

            is MediaLibraryPreferencesUiEvent.ClearTmdbCache -> clearTmdbCache()
        }
    }

    private fun toggleMarkLastPlayedMedia() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(markLastPlayedMedia = !it.markLastPlayedMedia)
            }
        }
    }

    private fun setWatchHistoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(isHistoryPaused = !enabled)
            }
            if (!enabled) mediaRepository.clearPlaybackHistory()
        }
    }

    private fun toggleIncludeNetworkWatchHistory() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(includeNetworkWatchHistory = !it.includeNetworkWatchHistory)
            }
        }
    }

    private fun updateNewVideoThreshold(days: Int) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    newVideoThresholdDays = days.coerceIn(
                        minimumValue = 0,
                        maximumValue = 30,
                    ),
                )
            }
        }
    }

    private fun updateTmdbApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(tmdbApiKey = apiKey.trim())
            }
        }
    }

    private fun clearTmdbCache() {
        viewModelScope.launch {
            tmdbMetadataRepository.clearCache()
            systemService.showToast(
                text = systemService.getString(R.string.tmdb_cache_cleared),
                duration = Toast.LENGTH_SHORT,
            )
        }
    }
}

data class MediaLibraryPreferencesUiState(
    val preferences: ApplicationPreferences = ApplicationPreferences(),
    val hasEffectiveTmdbKey: Boolean = false,
)

sealed interface MediaLibraryPreferencesUiEvent {
    data object NavigateUp : MediaLibraryPreferencesUiEvent
    data object OpenFolders : MediaLibraryPreferencesUiEvent
    data object OpenThumbnails : MediaLibraryPreferencesUiEvent

    data object ToggleMarkLastPlayedMedia : MediaLibraryPreferencesUiEvent
    data class SetWatchHistoryEnabled(val enabled: Boolean) : MediaLibraryPreferencesUiEvent
    data object ToggleIncludeNetworkWatchHistory : MediaLibraryPreferencesUiEvent
    data class UpdateNewVideoThreshold(val days: Int) : MediaLibraryPreferencesUiEvent
    data class UpdateTmdbApiKey(val apiKey: String) : MediaLibraryPreferencesUiEvent
    data object ClearTmdbCache : MediaLibraryPreferencesUiEvent
}
