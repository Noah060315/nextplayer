package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.runtime.Stable
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class AppearancePreferencesViewModel(
    private val preferencesRepository: PreferencesRepository,
    @InjectedParam internal var output: Output,
) : MviViewModel<AppearancePreferencesUiState, AppearancePreferencesEvent>() {

    data class Output(val navigateUp: () -> Unit)

    private val stateInternal = MutableStateFlow(
        value = AppearancePreferencesUiState(
            preferences = preferencesRepository.applicationPreferences.value,
        ),
    )
    override val state: StateFlow<AppearancePreferencesUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect { preferences ->
                stateInternal.update { it.copy(preferences = preferences) }
            }
        }
    }

    override fun onAction(action: AppearancePreferencesEvent) {
        when (action) {
            is AppearancePreferencesEvent.NavigateUp -> output.navigateUp()

            is AppearancePreferencesEvent.ShowDialog -> showDialog(action.value)

            is AppearancePreferencesEvent.ToggleDarkTheme -> toggleDarkTheme()

            is AppearancePreferencesEvent.UpdateThemeConfig -> updateThemeConfig(action.themeConfig)

            is AppearancePreferencesEvent.ToggleUseDynamicColors -> toggleUseDynamicColors()

            is AppearancePreferencesEvent.ToggleUseHighContrastDarkTheme ->
                toggleUseHighContrastDarkTheme()

            is AppearancePreferencesEvent.ToggleUseFrostedGlass -> toggleUseFrostedGlass()

            is AppearancePreferencesEvent.UpdateFrostedGlassTransparency ->
                updateFrostedGlassTransparency(action.value)

            is AppearancePreferencesEvent.UpdateFrostedGlassBlurIntensity ->
                updateFrostedGlassBlurIntensity(action.value)

            is AppearancePreferencesEvent.UpdateFrostedGlassLook ->
                updateFrostedGlassLook(action.value)

            is AppearancePreferencesEvent.UpdateFrostedGlassBackgroundPath ->
                updateFrostedGlassBackgroundPath(action.path)

            is AppearancePreferencesEvent.UpdateTitleCardShape ->
                updateTitleCardShape(action.shape)
        }
    }

    private fun showDialog(value: AppearancePreferenceDialog?) {
        stateInternal.update { it.copy(showDialog = value) }
    }

    private fun toggleDarkTheme() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    themeConfig = if (it.themeConfig == ThemeConfig.ON) {
                        ThemeConfig.OFF
                    } else {
                        ThemeConfig.ON
                    },
                )
            }
        }
    }

    private fun updateThemeConfig(themeConfig: ThemeConfig) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(themeConfig = themeConfig)
            }
        }
    }

    private fun toggleUseDynamicColors() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(useDynamicColors = !it.useDynamicColors)
            }
        }
    }

    private fun toggleUseHighContrastDarkTheme() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(useHighContrastDarkTheme = !it.useHighContrastDarkTheme)
            }
        }
    }

    private fun toggleUseFrostedGlass() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(useFrostedGlass = !it.useFrostedGlass)
            }
        }
    }

    private fun updateFrostedGlassTransparency(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    frostedGlassTransparency = value.coerceIn(
                        0f,
                        1f,
                    ),
                )
            }
        }
    }

    private fun updateFrostedGlassBlurIntensity(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    frostedGlassBlurIntensity = value.coerceIn(
                        0f,
                        1f,
                    ),
                )
            }
        }
    }

    private fun updateFrostedGlassLook(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    frostedGlassLook = value.coerceIn(
                        0f,
                        1f,
                    ),
                )
            }
        }
    }

    private fun updateFrostedGlassBackgroundPath(path: String) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(frostedGlassBackgroundPath = path)
            }
        }
    }

    private fun updateTitleCardShape(shape: dev.anilbeesetti.nextplayer.core.model.TitleCardShape) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(titleCardShape = shape)
            }
        }
    }
}

@Stable
data class AppearancePreferencesUiState(
    val showDialog: AppearancePreferenceDialog? = null,
    val preferences: ApplicationPreferences = ApplicationPreferences(),
)

sealed interface AppearancePreferencesEvent {
    data object NavigateUp : AppearancePreferencesEvent

    data class ShowDialog(val value: AppearancePreferenceDialog?) : AppearancePreferencesEvent
    data object ToggleDarkTheme : AppearancePreferencesEvent
    data class UpdateThemeConfig(val themeConfig: ThemeConfig) : AppearancePreferencesEvent
    data object ToggleUseDynamicColors : AppearancePreferencesEvent
    data object ToggleUseHighContrastDarkTheme : AppearancePreferencesEvent
    data object ToggleUseFrostedGlass : AppearancePreferencesEvent
    data class UpdateFrostedGlassTransparency(val value: Float) : AppearancePreferencesEvent
    data class UpdateFrostedGlassBlurIntensity(val value: Float) : AppearancePreferencesEvent
    data class UpdateFrostedGlassLook(val value: Float) : AppearancePreferencesEvent
    data class UpdateFrostedGlassBackgroundPath(val path: String) : AppearancePreferencesEvent
    data class UpdateTitleCardShape(
        val shape: dev.anilbeesetti.nextplayer.core.model.TitleCardShape,
    ) : AppearancePreferencesEvent
}

sealed interface AppearancePreferenceDialog {
    data object Theme : AppearancePreferenceDialog
    data object TitleShape : AppearancePreferenceDialog
}
