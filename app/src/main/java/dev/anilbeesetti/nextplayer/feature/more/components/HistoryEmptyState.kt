package dev.anilbeesetti.nextplayer.feature.more.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalFrostedGlass
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedGlassSurface

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HistoryEmptyState(isHistoryOff: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(
            horizontal = 24.dp,
            vertical = 40.dp,
        ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val glass = LocalFrostedGlass.current
        Box(
            modifier = Modifier
                .then(
                    if (glass.isEnabled) {
                        Modifier.frostedGlassSurface(
                            shape = MaterialTheme.shapes.large,
                            palette = glass,
                        )
                    } else {
                        Modifier
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    },
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NextIcons.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(
                id = if (isHistoryOff) {
                    R.string.watch_history_turned_off
                } else {
                    R.string.no_watch_history
                },
            ),
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
        )
    }
}
