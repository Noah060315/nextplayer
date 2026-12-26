package dev.anilbeesetti.nextplayer.core.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class FrostedGlassPalette(
    val isEnabled: Boolean = false,
    val isWindowBlurActive: Boolean = false,
    val backdropOverlay: Color = Color.Transparent,
    val backdropGradientStart: Color = Color.Transparent,
    val backdropGradientEnd: Color = Color.Transparent,
    val containerGlass: Color = Color.Transparent,
    val cardGlass: Color = Color.Transparent,
    val strongGlass: Color = Color.Transparent,
    val borderHighlight: Color = Color.Transparent,
    val wallpaperAccent: Color = Color.Transparent,
) {
    companion object {
        val Disabled = FrostedGlassPalette()
    }
}

val LocalFrostedGlass = compositionLocalOf { FrostedGlassPalette.Disabled }

@Immutable
private data class ExtractedWallpaperPalette(
    val primary: Color? = null,
    val secondary: Color? = null,
    val tertiary: Color? = null,
)

/**
 * Tracks the device's system wallpaper colors in real time via [WallpaperManager.OnColorsChangedListener]
 * (API 27+) and [Intent.ACTION_WALLPAPER_CHANGED] broadcasts, automatically animating the frosted
 * glass palette whenever the user changes their wallpaper. Requires no runtime permissions.
 */
@Composable
fun rememberWallpaperFrostedGlass(
    enabled: Boolean,
    darkTheme: Boolean,
    isWindowBlurActive: Boolean,
): FrostedGlassPalette {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    var extracted by remember { mutableStateOf(ExtractedWallpaperPalette()) }

    DisposableEffect(
        context,
        enabled,
    ) {
        if (!enabled) {
            extracted = ExtractedWallpaperPalette()
            return@DisposableEffect onDispose {}
        }

        val wallpaperManager = runCatching { WallpaperManager.getInstance(context) }.getOrNull()

        fun refreshFromWallpaperManager() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
                val colors = runCatching {
                    wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                }.getOrNull()
                extracted = colors.toExtractedPalette()
            }
        }

        refreshFromWallpaperManager()

        var colorsListener: WallpaperManager.OnColorsChangedListener? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0) {
                    extracted = colors.toExtractedPalette()
                }
            }
            colorsListener = listener
            runCatching {
                wallpaperManager.addOnColorsChangedListener(
                    listener,
                    Handler(Looper.getMainLooper()),
                )
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshFromWallpaperManager()
            }
        }

        @Suppress("DEPRECATION")
        val filter = IntentFilter(Intent.ACTION_WALLPAPER_CHANGED)
        val registered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(
                    receiver,
                    filter,
                    Context.RECEIVER_EXPORTED,
                )
            } else {
                context.registerReceiver(
                    receiver,
                    filter,
                )
            }
            true
        }.getOrDefault(false)

        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 &&
                wallpaperManager != null &&
                colorsListener != null
            ) {
                runCatching { wallpaperManager.removeOnColorsChangedListener(colorsListener) }
            }
            if (registered) {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }

    if (!enabled) return FrostedGlassPalette.Disabled

    val wallPrimary = extracted.primary ?: colorScheme.primary
    val wallSecondary = extracted.secondary ?: colorScheme.secondary
    val wallTertiary = extracted.tertiary ?: colorScheme.tertiary

    val tintedBase = lerp(
        start = colorScheme.surfaceContainer,
        stop = wallPrimary,
        fraction = if (darkTheme) 0.18f else 0.12f,
    )
    val tintedCard = lerp(
        start = colorScheme.surfaceContainerLow,
        stop = wallPrimary,
        fraction = if (darkTheme) 0.14f else 0.08f,
    )
    val tintedStrong = lerp(
        start = colorScheme.surfaceContainerHigh,
        stop = wallPrimary,
        fraction = if (darkTheme) 0.16f else 0.10f,
    )

    val targetBackdropOverlay = tintedBase.copy(
        alpha = when {
            isWindowBlurActive && darkTheme -> 0.56f
            isWindowBlurActive -> 0.62f
            darkTheme -> 0.78f
            else -> 0.80f
        },
    )
    val targetGradientStart = lerp(
        start = tintedBase,
        stop = wallSecondary,
        fraction = 0.25f,
    ).copy(alpha = if (isWindowBlurActive) 0.22f else 0.45f)
    val targetGradientEnd = lerp(
        start = tintedBase,
        stop = wallTertiary,
        fraction = 0.25f,
    ).copy(alpha = if (isWindowBlurActive) 0.18f else 0.38f)

    val targetContainerGlass = tintedBase.copy(
        alpha = if (isWindowBlurActive) {
            if (darkTheme) 0.48f else 0.56f
        } else {
            if (darkTheme) 0.70f else 0.74f
        },
    )
    val targetCardGlass = tintedCard.copy(
        alpha = if (isWindowBlurActive) {
            if (darkTheme) 0.64f else 0.74f
        } else {
            if (darkTheme) 0.80f else 0.84f
        },
    )
    val targetStrongGlass = tintedStrong.copy(
        alpha = if (isWindowBlurActive) {
            if (darkTheme) 0.80f else 0.86f
        } else {
            if (darkTheme) 0.90f else 0.92f
        },
    )
    val targetBorder = lerp(
        start = if (darkTheme) Color.White else Color.White,
        stop = wallPrimary,
        fraction = 0.20f,
    ).copy(alpha = if (darkTheme) 0.16f else 0.55f)

    val animSpec = tween<Color>(durationMillis = 450)
    val backdropOverlay by animateColorAsState(
        targetBackdropOverlay,
        animSpec,
        label = "glass_backdrop",
    )
    val gradientStart by animateColorAsState(
        targetGradientStart,
        animSpec,
        label = "glass_grad_start",
    )
    val gradientEnd by animateColorAsState(
        targetGradientEnd,
        animSpec,
        label = "glass_grad_end",
    )
    val containerGlass by animateColorAsState(
        targetContainerGlass,
        animSpec,
        label = "glass_container",
    )
    val cardGlass by animateColorAsState(
        targetCardGlass,
        animSpec,
        label = "glass_card",
    )
    val strongGlass by animateColorAsState(
        targetStrongGlass,
        animSpec,
        label = "glass_strong",
    )
    val borderHighlight by animateColorAsState(
        targetBorder,
        animSpec,
        label = "glass_border",
    )
    val accent by animateColorAsState(
        wallPrimary,
        animSpec,
        label = "glass_accent",
    )

    return FrostedGlassPalette(
        isEnabled = true,
        isWindowBlurActive = isWindowBlurActive,
        backdropOverlay = backdropOverlay,
        backdropGradientStart = gradientStart,
        backdropGradientEnd = gradientEnd,
        containerGlass = containerGlass,
        cardGlass = cardGlass,
        strongGlass = strongGlass,
        borderHighlight = borderHighlight,
        wallpaperAccent = accent,
    )
}

private fun WallpaperColors?.toExtractedPalette(): ExtractedWallpaperPalette {
    if (this == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
        return ExtractedWallpaperPalette()
    }
    return ExtractedWallpaperPalette(
        primary = Color(primaryColor.toArgb()),
        secondary = secondaryColor?.let { Color(it.toArgb()) },
        tertiary = tertiaryColor?.let { Color(it.toArgb()) },
    )
}

/**
 * Lightweight single-pass frosted glaze rendered over the live system wallpaper window.
 * Adds zero extra bitmap allocations and automatically blends with live wallpaper color shifts.
 */
@Composable
fun FrostedWallpaperBackdrop(
    modifier: Modifier = Modifier,
    palette: FrostedGlassPalette = LocalFrostedGlass.current,
) {
    if (!palette.isEnabled) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = palette.backdropOverlay)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.backdropGradientStart,
                            Color.Transparent,
                            palette.backdropGradientEnd,
                        ),
                        start = Offset.Zero,
                        end = Offset(
                            size.width,
                            size.height,
                        ),
                    ),
                )
            },
    )
}

fun Modifier.frostedGlassSurface(
    shape: Shape,
    palette: FrostedGlassPalette,
    strong: Boolean = false,
    borderWidth: Dp = 1.dp,
): Modifier = if (palette.isEnabled) {
    this
        .clip(shape)
        .background(if (strong) palette.strongGlass else palette.cardGlass)
        .border(
            width = borderWidth,
            color = palette.borderHighlight,
            shape = shape,
        )
} else {
    this
}

@Composable
fun frostedScaffoldContainerColor(
    fallback: Color = MaterialTheme.colorScheme.surfaceContainer,
): Color = if (LocalFrostedGlass.current.isEnabled) Color.Transparent else fallback
