package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.TitleCardShape
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.CancelButton
import dev.anilbeesetti.nextplayer.core.ui.components.DoneButton
import dev.anilbeesetti.nextplayer.core.ui.components.MediaLayoutAndSortSettings
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.FrostedBackgroundStorage
import dev.anilbeesetti.nextplayer.feature.videopicker.extensions.name
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
)
@Composable
fun QuickSettingsDialog(
    applicationPreferences: ApplicationPreferences,
    onDismiss: () -> Unit,
    updatePreferences: (ApplicationPreferences) -> Unit,
) {
    val initialPreferences = remember { applicationPreferences }
    var preferences by remember { mutableStateOf(value = applicationPreferences) }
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
                    val updated = preferences.copy(frostedGlassBackgroundPath = path)
                    preferences = updated
                    updatePreferences(updated)
                }
            }
        }
    }
    val cancelChanges = {
        if (preferences != initialPreferences) {
            updatePreferences(initialPreferences)
        }
        onDismiss()
    }

    NextDialog(
        onDismissRequest = cancelChanges,
        title = { Text(text = stringResource(R.string.quick_settings)) },
        content = {
            HorizontalDivider()
            Column(
                modifier = Modifier.verticalScroll(state = rememberScrollState()),
            ) {
                DialogSectionTitle(text = stringResource(R.string.media_view_mode))
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MediaViewMode.entries.forEachIndexed { index, viewMode ->
                        SegmentedButton(
                            selected = preferences.mediaViewMode == viewMode,
                            onClick = { preferences = preferences.copy(mediaViewMode = viewMode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = MediaViewMode.entries.size,
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContentColor = MaterialTheme.colorScheme.primary,
                                activeBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Text(
                                text = viewMode.name(),
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                MediaLayoutAndSortSettings(
                    layoutMode = preferences.mediaLayoutMode,
                    sort = Sort(
                        preferences.sortBy,
                        preferences.sortOrder,
                    ),
                    onLayoutModeChange = { preferences = preferences.copy(mediaLayoutMode = it) },
                    onSortChange = {
                        preferences = preferences.copy(
                            sortBy = it.by,
                            sortOrder = it.order,
                        )
                    },
                )
                HorizontalDivider(modifier = Modifier.padding(top = 16.dp))
                DialogSectionTitle(text = stringResource(R.string.title_shape))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(align = Alignment.Top),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TitleCardShape.entries.forEach { shapeOption ->
                        FilterChip(
                            selected = preferences.titleCardShape == shapeOption,
                            onClick = {
                                val updated = preferences.copy(titleCardShape = shapeOption)
                                preferences = updated
                                updatePreferences(updated)
                            },
                            label = { Text(text = shapeOption.label()) },
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(top = 12.dp))
                DialogSectionTitle(text = stringResource(R.string.frosted_glass_controls))
                FieldChip(
                    label = stringResource(id = R.string.frosted_glass),
                    selected = preferences.useFrostedGlass,
                    onClick = {
                        val updated = preferences.copy(
                            useFrostedGlass = !preferences.useFrostedGlass,
                        )
                        preferences = updated
                        updatePreferences(updated)
                    },
                )
                if (preferences.useFrostedGlass) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = preferences.frostedGlassBackgroundPath.isNotBlank(),
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly,
                                    ),
                                )
                            },
                            label = {
                                Text(text = stringResource(R.string.frosted_glass_choose_picture))
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = NextIcons.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                                )
                            },
                        )
                        if (preferences.frostedGlassBackgroundPath.isNotBlank()) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    scope.launch {
                                        FrostedBackgroundStorage.clearBackgroundImages(context)
                                        val updated = preferences.copy(
                                            frostedGlassBackgroundPath = "",
                                        )
                                        preferences = updated
                                        updatePreferences(updated)
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(R.string.frosted_glass_reset_picture),
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = NextIcons.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                },
                            )
                        }
                    }
                    GlassAdjustmentBar(
                        label = stringResource(id = R.string.frosted_glass_transparency),
                        value = preferences.frostedGlassTransparency,
                        onValueChange = { value ->
                            val updated = preferences.copy(frostedGlassTransparency = value)
                            preferences = updated
                            updatePreferences(updated)
                        },
                    )
                    GlassAdjustmentBar(
                        label = stringResource(id = R.string.frosted_glass_intensity),
                        value = preferences.frostedGlassBlurIntensity,
                        onValueChange = { value ->
                            val updated = preferences.copy(frostedGlassBlurIntensity = value)
                            preferences = updated
                            updatePreferences(updated)
                        },
                    )
                    GlassAdjustmentBar(
                        label = stringResource(id = R.string.frosted_glass_look),
                        value = preferences.frostedGlassLook,
                        onValueChange = { value ->
                            val updated = preferences.copy(frostedGlassLook = value)
                            preferences = updated
                            updatePreferences(updated)
                        },
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(top = 12.dp))
                DialogSectionTitle(text = stringResource(R.string.fields))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(align = Alignment.Top),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FieldChip(
                        label = stringResource(id = R.string.duration),
                        selected = preferences.showDurationField,
                        onClick = {
                            preferences =
                                preferences.copy(showDurationField = !preferences.showDurationField)
                        },
                    )
                    FieldChip(
                        label = stringResource(id = R.string.folder_duration),
                        selected = preferences.showFolderDurationField,
                        onClick = {
                            preferences = preferences.copy(
                                showFolderDurationField = !preferences.showFolderDurationField,
                            )
                        },
                    )
                    FieldChip(
                        label = stringResource(id = R.string.extension),
                        selected = preferences.showExtensionField,
                        onClick = {
                            preferences = preferences.copy(
                                showExtensionField = !preferences.showExtensionField,
                            )
                        },
                    )
                    FieldChip(
                        label = stringResource(id = R.string.path),
                        selected = preferences.showPathField,
                        onClick = {
                            preferences =
                                preferences.copy(showPathField = !preferences.showPathField)
                        },
                    )
                    FieldChip(
                        label = stringResource(id = R.string.played_progress),
                        selected = preferences.showPlayedProgress,
                        onClick = {
                            preferences = preferences.copy(
                                showPlayedProgress = !preferences.showPlayedProgress,
                            )
                        },
                    )
                    FieldChip(
                        label = stringResource(id = R.string.resolution),
                        selected = preferences.showResolutionField,
                        onClick = {
                            preferences = preferences.copy(
                                showResolutionField = !preferences.showResolutionField,
                            )
                        },
                    )
                    FieldChip(
                        label = stringResource(id = R.string.size),
                        selected = preferences.showSizeField,
                        onClick = {
                            preferences =
                                preferences.copy(showSizeField = !preferences.showSizeField)
                        },
                    )
                    FieldChip(
                        label = stringResource(id = R.string.thumbnail),
                        selected = preferences.showThumbnailField,
                        onClick = {
                            preferences = preferences.copy(
                                showThumbnailField = !preferences.showThumbnailField,
                            )
                        },
                    )
                }
            }
        },
        confirmButton = {
            DoneButton(
                onClick = {
                    updatePreferences(preferences)
                    onDismiss()
                },
            )
        },
        dismissButton = { CancelButton(onClick = cancelChanges) },
    )
}

@Composable
private fun GlassAdjustmentBar(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${(value * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(
                0f,
                1f,
            ),
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TitleCardShape.label(): String = when (this) {
    TitleCardShape.ROUNDED -> stringResource(id = R.string.title_shape_rounded)
    TitleCardShape.SQUIRCLE -> stringResource(id = R.string.title_shape_squircle)
    TitleCardShape.ARCH -> stringResource(id = R.string.title_shape_arch)
    TitleCardShape.CUT_CORNER -> stringResource(id = R.string.title_shape_cut)
    TitleCardShape.SHARP -> stringResource(id = R.string.title_shape_sharp)
}

@Composable
fun FieldChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedIcon: ImageVector = NextIcons.CheckBox,
    unselectedIcon: ImageVector = NextIcons.CheckBoxOutline,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        leadingIcon = {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = "",
                modifier = Modifier.size(FilterChipDefaults.IconSize),
                tint = MaterialTheme.colorScheme.secondary,
            )
        },
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderWidth = 1.dp,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = modifier,
    )
}

@Composable
private fun DialogSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(
            top = 16.dp,
            bottom = 8.dp,
        ),
    )
}

@Preview
@Composable
fun QuickSettingsPreview() {
    Surface {
        QuickSettingsDialog(
            applicationPreferences = ApplicationPreferences(),
            onDismiss = {},
            updatePreferences = {},
        )
    }
}
