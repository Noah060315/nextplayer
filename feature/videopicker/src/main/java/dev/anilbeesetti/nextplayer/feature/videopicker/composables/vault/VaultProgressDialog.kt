package dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalFrostedGlass
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedGlassSurface

/**
 * A non-dismissible dialog showing a spinner next to [message], used while the vault is
 * moving files in or out (hide / unhide).
 */
@Composable
fun VaultProgressDialog(message: String) {
    val glass = LocalFrostedGlass.current
    val shape = RoundedCornerShape(28.dp)
    Dialog(onDismissRequest = {}) {
        Surface(
            modifier = Modifier.thenIf(condition = glass.isEnabled) {
                frostedGlassSurface(
                    shape = shape,
                    palette = glass,
                    fillOverride = glass.modalGlass,
                )
            },
            shape = shape,
            color = if (glass.isEnabled) {
                Color.Transparent
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = 24.dp,
                    vertical = 20.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 3.dp,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
