package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.model.TitleCardShape
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ClickablePreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSlider
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitchWithDivider
import dev.anilbeesetti.nextplayer.core.ui.components.RadioTextButton
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.FrostedBackgroundStorage
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedPageContainer
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedScaffoldContainerColor
import dev.anilbeesetti.nextplayer.core.ui.theme.supportsDynamicTheming
import dev.anilbeesetti.nextplayer.settings.composables.OptionsDialog
import dev.anilbeesetti.nextplayer.settings.extensions.name
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun AppearancePreferencesScreen(viewModel: AppearancePreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    AppearancePreferencesScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun AppearancePreferencesScreenContent(
    state: AppearancePreferencesUiState,
    onAction: (AppearancePreferencesEvent) -> Unit,
) {
    val listFocusRequester = rememberTvListFocusRequester()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                FrostedBackgroundStorage.importBackgroundImage(
                    context,
                    uri,
                )?.let { path ->
                    onAction(AppearancePreferencesEvent.UpdateFrostedGlassBackgroundPath(path))
                }
            }
        }
    }
    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            NextTopAppBar(
                title = stringResource(id = R.string.appearance_name),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            onAction(AppearancePreferencesEvent.NavigateUp)
                        },
                        modifier = Modifier.tvFocusDown(target = listFocusRequester),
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
                    .tvListFocus(focusRequester = listFocusRequester)
                    .padding(bottom = innerPadding.calculateBottomPadding() + 16.dp)
                    .padding(horizontal = 16.dp),
            ) {
                ListSectionTitle(text = stringResource(id = R.string.appearance_name))
                Column(
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    PreferenceSwitchWithDivider(
                        title = stringResource(id = R.string.dark_theme),
                        description = state.preferences.themeConfig.name(),
                        isChecked = state.preferences.themeConfig == ThemeConfig.ON,
                        onChecked = { onAction(AppearancePreferencesEvent.ToggleDarkTheme) },
                        icon = NextIcons.DarkMode,
                        onClick = {
                            onAction(
                                AppearancePreferencesEvent.ShowDialog(
                                    value = AppearancePreferenceDialog.Theme,
                                ),
                            )
                        },
                        isFirstItem = true,
                    )
                    PreferenceSwitch(
                        title = stringResource(R.string.high_contrast_dark_theme),
                        description = stringResource(R.string.high_contrast_dark_theme_desc),
                        icon = NextIcons.Contrast,
                        isChecked = state.preferences.useHighContrastDarkTheme,
                        onClick = {
                            onAction(AppearancePreferencesEvent.ToggleUseHighContrastDarkTheme)
                        },
                        isLastItem = false,
                    )
                    if (supportsDynamicTheming()) {
                        PreferenceSwitch(
                            title = stringResource(id = R.string.dynamic_theme),
                            description = stringResource(id = R.string.dynamic_theme_description),
                            icon = NextIcons.Appearance,
                            isChecked = state.preferences.useDynamicColors,
                            onClick = {
                                onAction(AppearancePreferencesEvent.ToggleUseDynamicColors)
                            },
                            isLastItem = false,
                        )
                    }
                    ClickablePreferenceItem(
                        title = stringResource(id = R.string.title_shape),
                        description = state.preferences.titleCardShape.displayName(),
                        icon = NextIcons.Style,
                        onClick = {
                            onAction(
                                AppearancePreferencesEvent.ShowDialog(
                                    value = AppearancePreferenceDialog.TitleShape,
                                ),
                            )
                        },
                        isLastItem = true,
                    )
                }

                ListSectionTitle(text = stringResource(id = R.string.frosted_glass_controls))
                Column(
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    PreferenceSwitch(
                        title = stringResource(id = R.string.frosted_glass),
                        description = stringResource(id = R.string.frosted_glass_desc),
                        icon = NextIcons.Blur,
                        isChecked = state.preferences.useFrostedGlass,
                        onClick = { onAction(AppearancePreferencesEvent.ToggleUseFrostedGlass) },
                        isFirstItem = true,
                        isLastItem = !state.preferences.useFrostedGlass,
                    )
                    if (state.preferences.useFrostedGlass) {
                        val hasCustomBackground =
                            state.preferences.frostedGlassBackgroundPath.isNotBlank()
                        ClickablePreferenceItem(
                            title = stringResource(id = R.string.frosted_glass_background_picture),
                            description = stringResource(
                                id = if (hasCustomBackground) {
                                    R.string.frosted_glass_background_custom
                                } else {
                                    R.string.frosted_glass_background_default
                                },
                            ),
                            icon = NextIcons.Image,
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly,
                                    ),
                                )
                            },
                            isFirstItem = false,
                            isLastItem = false,
                        )
                        if (hasCustomBackground) {
                            ClickablePreferenceItem(
                                title = stringResource(id = R.string.frosted_glass_reset_picture),
                                description = stringResource(
                                    id = R.string.frosted_glass_reset_picture_desc,
                                ),
                                icon = NextIcons.Close,
                                onClick = {
                                    scope.launch {
                                        FrostedBackgroundStorage.clearBackgroundImages(context)
                                        onAction(
                                            AppearancePreferencesEvent
                                                .UpdateFrostedGlassBackgroundPath(""),
                                        )
                                    }
                                },
                                isFirstItem = false,
                                isLastItem = false,
                            )
                        }
                        PreferenceSlider(
                            title = stringResource(id = R.string.frosted_glass_transparency),
                            description = "${
                                (state.preferences.frostedGlassTransparency * 100f).roundToInt()
                            }%",
                            icon = NextIcons.Brightness,
                            value = state.preferences.frostedGlassTransparency,
                            valueRange = 0f..1f,
                            onValueChange = {
                                onAction(
                                    AppearancePreferencesEvent.UpdateFrostedGlassTransparency(it),
                                )
                            },
                            isFirstItem = false,
                            isLastItem = false,
                        )
                        PreferenceSlider(
                            title = stringResource(id = R.string.frosted_glass_intensity),
                            description = "${
                                (state.preferences.frostedGlassBlurIntensity * 100f).roundToInt()
                            }%",
                            icon = NextIcons.Blur,
                            value = state.preferences.frostedGlassBlurIntensity,
                            valueRange = 0f..1f,
                            onValueChange = {
                                onAction(
                                    AppearancePreferencesEvent.UpdateFrostedGlassBlurIntensity(it),
                                )
                            },
                            isFirstItem = false,
                            isLastItem = false,
                        )
                        PreferenceSlider(
                            title = stringResource(id = R.string.frosted_glass_look),
                            description = "${
                                (state.preferences.frostedGlassLook * 100f).roundToInt()
                            }%",
                            icon = NextIcons.Appearance,
                            value = state.preferences.frostedGlassLook,
                            valueRange = 0f..1f,
                            onValueChange = {
                                onAction(AppearancePreferencesEvent.UpdateFrostedGlassLook(it))
                            },
                            isFirstItem = false,
                            isLastItem = true,
                        )
                    }
                }
            }
        }

        state.showDialog?.let { showDialog ->
            when (showDialog) {
                AppearancePreferenceDialog.Theme -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.dark_theme),
                        onDismissClick = {
                            onAction(AppearancePreferencesEvent.ShowDialog(value = null))
                        },
                    ) {
                        items(ThemeConfig.entries.toTypedArray()) {
                            RadioTextButton(
                                text = it.name(),
                                selected = (it == state.preferences.themeConfig),
                                onClick = {
                                    onAction(
                                        AppearancePreferencesEvent.UpdateThemeConfig(
                                            themeConfig = it,
                                        ),
                                    )
                                    onAction(AppearancePreferencesEvent.ShowDialog(value = null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.TitleShape -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.title_shape),
                        onDismissClick = {
                            onAction(AppearancePreferencesEvent.ShowDialog(value = null))
                        },
                    ) {
                        items(TitleCardShape.entries.toTypedArray()) { shapeOption ->
                            RadioTextButton(
                                text = shapeOption.displayName(),
                                selected = (shapeOption == state.preferences.titleCardShape),
                                onClick = {
                                    onAction(
                                        AppearancePreferencesEvent.UpdateTitleCardShape(
                                            shape = shapeOption,
                                        ),
                                    )
                                    onAction(AppearancePreferencesEvent.ShowDialog(value = null))
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TitleCardShape.displayName(): String = when (this) {
    TitleCardShape.ROUNDED -> stringResource(id = R.string.title_shape_rounded)
    TitleCardShape.SQUIRCLE -> stringResource(id = R.string.title_shape_squircle)
    TitleCardShape.ARCH -> stringResource(id = R.string.title_shape_arch)
    TitleCardShape.CUT_CORNER -> stringResource(id = R.string.title_shape_cut)
    TitleCardShape.SHARP -> stringResource(id = R.string.title_shape_sharp)
}

@PreviewLightDark
@Composable
private fun AppearancePreferencesScreenPreview() {
    NextPlayerTheme {
        AppearancePreferencesScreenContent(
            state = AppearancePreferencesUiState(),
            onAction = {},
        )
    }
}
