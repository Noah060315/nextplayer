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
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.TitleCardShape

@Immutable
data class FrostedGlassPalette(
    val isEnabled: Boolean = false,
    val isWindowBlurActive: Boolean = false,
    val transparency: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_TRANSPARENCY,
    val blurIntensity: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_BLUR_INTENSITY,
    val glassLook: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_LOOK,
    val backdropOverlay: Color = Color.Transparent,
    val backdropGradientStart: Color = Color.Transparent,
    val backdropGradientEnd: Color = Color.Transparent,
    val containerGlass: Color = Color.Transparent,
    val cardGlass: Color = Color.Transparent,
    val strongGlass: Color = Color.Transparent,
    val sheenTopLeft: Color = Color.Transparent,
    val sheenBottomRight: Color = Color.Transparent,
    val borderHighlight: Color = Color.Transparent,
    val borderSecondary: Color = Color.Transparent,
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
 * Tracks the device's system wallpaper colors in real time via
 * [WallpaperManager.OnColorsChangedListener] (API 27+) and [Intent.ACTION_WALLPAPER_CHANGED]
 * broadcasts, automatically blending clear frosted glass surfaces with the live wallpaper.
 *
 * - [transparency]: 0f (more frosted/opaque) .. 1f (ultra-clear transparent glass)
 * - [blurIntensity]: 0f (crisp/unblurred) .. 1f (deep frost haze & hardware window blur)
 * - [glassLook]: 0f (subtle flat tint) .. 1f (pronounced liquid/clear glass specular rim & sheen)
 */
@Composable
fun rememberWallpaperFrostedGlass(
    enabled: Boolean,
    darkTheme: Boolean,
    isWindowBlurActive: Boolean,
    transparency: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_TRANSPARENCY,
    blurIntensity: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_BLUR_INTENSITY,
    glassLook: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_LOOK,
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

    val clampedTransparency = transparency.coerceIn(
        0f,
        1f,
    )
    val clampedIntensity = blurIntensity.coerceIn(
        0f,
        1f,
    )
    val clampedLook = glassLook.coerceIn(
        0f,
        1f,
    )
    // Opacity factor inversely follows transparency (higher transparency -> clearer glass).
    val opacityScale = 1f - clampedTransparency

    val wallPrimary = extracted.primary ?: colorScheme.primary
    val wallSecondary = extracted.secondary ?: colorScheme.secondary
    val wallTertiary = extracted.tertiary ?: colorScheme.tertiary

    val tintMix = (0.10f + 0.24f * clampedLook).coerceIn(
        0.08f,
        0.36f,
    )
    val clearSurfaceBase = if (darkTheme) {
        lerp(
            start = Color(0xFF101418),
            stop = wallPrimary,
            fraction = tintMix,
        )
    } else {
        lerp(
            start = Color(0xFFFAFCFF),
            stop = wallPrimary,
            fraction = tintMix * 0.65f,
        )
    }

    val cardBase = if (darkTheme) {
        lerp(
            start = Color(0xFF1A2026),
            stop = wallPrimary,
            fraction = tintMix * 0.75f,
        )
    } else {
        lerp(
            start = Color.White,
            stop = wallPrimary,
            fraction = tintMix * 0.45f,
        )
    }

    val strongBase = lerp(
        start = colorScheme.surfaceContainerHigh,
        stop = wallPrimary,
        fraction = tintMix * 0.7f,
    )

    // Keep backdrop light & clear so the blurred live wallpaper shines directly through.
    val baseBackdropAlpha = if (isWindowBlurActive) {
        0.08f + (0.44f * opacityScale) + (0.12f * clampedIntensity)
    } else {
        0.18f + (0.48f * opacityScale) + (0.14f * clampedIntensity)
    }.coerceIn(
        0.06f,
        0.84f,
    )

    // Keep container pane whisper-thin so cards float cleanly over the clear frosted backdrop.
    val containerAlpha = (0.04f + 0.22f * opacityScale + 0.06f * clampedIntensity)
        .coerceIn(
            0.02f,
            0.40f,
        )

    val cardAlpha = (0.14f + 0.44f * opacityScale + 0.08f * clampedIntensity)
        .coerceIn(
            0.10f,
            0.78f,
        )

    val strongAlpha = (0.28f + 0.46f * opacityScale + 0.10f * clampedIntensity)
        .coerceIn(
            0.24f,
            0.88f,
        )

    val targetBackdropOverlay = clearSurfaceBase.copy(alpha = baseBackdropAlpha)
    val targetGradientStart = lerp(
        start = Color.White,
        stop = wallSecondary,
        fraction = 0.55f,
    ).copy(
        alpha = (0.05f + 0.18f * clampedLook + 0.08f * clampedIntensity).coerceIn(
            0.03f,
            0.34f,
        ),
    )
    val targetGradientEnd = lerp(
        start = clearSurfaceBase,
        stop = wallTertiary,
        fraction = 0.65f,
    ).copy(
        alpha = (0.06f + 0.16f * clampedLook + 0.08f * clampedIntensity).coerceIn(
            0.03f,
            0.32f,
        ),
    )

    val targetContainerGlass = clearSurfaceBase.copy(alpha = containerAlpha)
    val targetCardGlass = cardBase.copy(alpha = cardAlpha)
    val targetStrongGlass = strongBase.copy(alpha = strongAlpha)

    // Clear optical glass specular sheen & refractive edge highlight driven by glassLook.
    val targetSheenTopLeft = Color.White.copy(
        alpha = (if (darkTheme) 0.04f + 0.22f * clampedLook else 0.14f + 0.36f * clampedLook)
            .coerceIn(
                0f,
                0.55f,
            ),
    )
    val targetSheenBottomRight = wallPrimary.copy(
        alpha = (0.03f + 0.14f * clampedLook).coerceIn(
            0f,
            0.22f,
        ),
    )
    val targetBorderHighlight = lerp(
        start = Color.White,
        stop = wallPrimary,
        fraction = 0.15f,
    ).copy(
        alpha = (if (darkTheme) 0.12f + 0.38f * clampedLook else 0.30f + 0.55f * clampedLook)
            .coerceIn(
                0.08f,
                0.88f,
            ),
    )
    val targetBorderSecondary = lerp(
        start = if (darkTheme) Color.White else wallPrimary,
        stop = wallSecondary,
        fraction = 0.45f,
    ).copy(
        alpha = (if (darkTheme) 0.05f + 0.16f * clampedLook else 0.10f + 0.24f * clampedLook)
            .coerceIn(
                0.04f,
                0.38f,
            ),
    )

    val animSpec = tween<Color>(durationMillis = 280)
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
    val sheenTopLeft by animateColorAsState(
        targetSheenTopLeft,
        animSpec,
        label = "glass_sheen_tl",
    )
    val sheenBottomRight by animateColorAsState(
        targetSheenBottomRight,
        animSpec,
        label = "glass_sheen_br",
    )
    val borderHighlight by animateColorAsState(
        targetBorderHighlight,
        animSpec,
        label = "glass_border_hi",
    )
    val borderSecondary by animateColorAsState(
        targetBorderSecondary,
        animSpec,
        label = "glass_border_lo",
    )
    val accent by animateColorAsState(
        wallPrimary,
        animSpec,
        label = "glass_accent",
    )

    return FrostedGlassPalette(
        isEnabled = true,
        isWindowBlurActive = isWindowBlurActive,
        transparency = clampedTransparency,
        blurIntensity = clampedIntensity,
        glassLook = clampedLook,
        backdropOverlay = backdropOverlay,
        backdropGradientStart = gradientStart,
        backdropGradientEnd = gradientEnd,
        containerGlass = containerGlass,
        cardGlass = cardGlass,
        strongGlass = strongGlass,
        sheenTopLeft = sheenTopLeft,
        sheenBottomRight = sheenBottomRight,
        borderHighlight = borderHighlight,
        borderSecondary = borderSecondary,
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
 * Lightweight single-pass clear frosted glass glaze rendered over the live system wallpaper window.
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

/**
 * Renders a clear optical glass panel with translucent wallpaper-tinted fill, subtle diagonal
 * specular light sheen, and a crisp refractive rim border.
 */
fun Modifier.frostedGlassSurface(
    shape: Shape,
    palette: FrostedGlassPalette,
    strong: Boolean = false,
    borderWidth: Dp = 1.dp,
): Modifier = if (palette.isEnabled) {
    this
        .clip(shape)
        .background(if (strong) palette.strongGlass else palette.cardGlass)
        .background(
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.sheenTopLeft,
                    Color.Transparent,
                    palette.sheenBottomRight,
                ),
            ),
        )
        .border(
            width = borderWidth,
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.borderHighlight,
                    palette.borderSecondary,
                    palette.borderHighlight.copy(alpha = palette.borderHighlight.alpha * 0.45f),
                ),
            ),
            shape = shape,
        )
} else {
    this
}

@Composable
fun frostedScaffoldContainerColor(
    fallback: Color = MaterialTheme.colorScheme.surfaceContainer,
): Color = if (LocalFrostedGlass.current.isEnabled) Color.Transparent else fallback

fun TitleCardShape.toCardShape(): Shape = when (this) {
    TitleCardShape.ROUNDED -> RoundedCornerShape(18.dp)

    TitleCardShape.SQUIRCLE -> RoundedCornerShape(28.dp)

    TitleCardShape.ARCH -> RoundedCornerShape(
        topStart = CornerSize(percent = 48),
        topEnd = CornerSize(percent = 48),
        bottomEnd = CornerSize(size = 14.dp),
        bottomStart = CornerSize(size = 14.dp),
    )

    TitleCardShape.CUT_CORNER -> CutCornerShape(16.dp)

    TitleCardShape.SHARP -> RoundedCornerShape(4.dp)
}

fun TitleCardShape.toArtworkShape(): Shape = when (this) {
    TitleCardShape.ROUNDED -> RoundedCornerShape(14.dp)

    TitleCardShape.SQUIRCLE -> RoundedCornerShape(22.dp)

    TitleCardShape.ARCH -> RoundedCornerShape(
        topStart = CornerSize(percent = 48),
        topEnd = CornerSize(percent = 48),
        bottomEnd = CornerSize(size = 10.dp),
        bottomStart = CornerSize(size = 10.dp),
    )

    TitleCardShape.CUT_CORNER -> CutCornerShape(12.dp)

    TitleCardShape.SHARP -> RoundedCornerShape(2.dp)
}
