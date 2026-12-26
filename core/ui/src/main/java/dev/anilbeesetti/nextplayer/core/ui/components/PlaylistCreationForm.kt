package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.anilbeesetti.nextplayer.core.ui.theme.FrostedWallpaperBackdrop
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalFrostedGlass
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedGlassSurface

@Composable
fun PlaylistCreationForm(
    title: @Composable () -> Unit,
    content: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    onDismissRequest: () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    val glass = LocalFrostedGlass.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }
        // Covers navigation and the still-mounted playback overlay with a frosted glass surface.
        Surface(
            Modifier.fillMaxSize(),
            color = if (glass.isEnabled) Color.Transparent else MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Box(Modifier.fillMaxSize()) {
                if (glass.isEnabled) {
                    FrostedWallpaperBackdrop()
                }
                AnimatedVisibility(
                    visible,
                    enter = slideInVertically { it } + fadeIn(),
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (glass.isEnabled) {
                                    Modifier.frostedGlassSurface(
                                        shape = RoundedCornerShape(0.dp),
                                        palette = glass,
                                        fillOverride = glass.modalGlass,
                                        borderWidth = 0.dp,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .testTag("playlist_creation_form")
                            .safeDrawingPadding()
                            .imePadding()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        androidx.compose.material3.ProvideTextStyle(
                            MaterialTheme.typography.headlineSmall,
                        ) {
                            title()
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            content()
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            dismissButton()
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}
