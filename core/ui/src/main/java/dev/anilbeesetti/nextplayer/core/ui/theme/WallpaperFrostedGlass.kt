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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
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
    val chromeGlass: Color = Color.Transparent,
    val topBarGlass: Color = Color.Transparent,
    val modalGlass: Color = Color.Transparent,
    val sheenTopLeft: Color = Color.Transparent,
    val sheenBottomRight: Color = Color.Transparent,
    val borderHighlight: Color = Color.Transparent,
    val borderSecondary: Color = Color.Transparent,
    val wallpaperAccent: Color = Color.Transparent,
    val frostGrainAlpha: Float = 0f,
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

private val cachedFrostGrainBitmap: ImageBitmap by lazy {
    val size = 64
    val pixels = IntArray(size * size)
    var seed = 0x5EED1234
    for (i in pixels.indices) {
        seed = seed * 1664525 + 1013904223
        val v = (seed ushr 24) and 0xFF
        val alpha = 255
        pixels[i] = (alpha shl 24) or (v shl 16) or (v shl 8) or v
    }
    android.graphics.Bitmap.createBitmap(
        pixels,
        size,
        size,
        android.graphics.Bitmap.Config.ARGB_8888,
    ).asImageBitmap()
}

private val cachedFrostGrainBrush: ShaderBrush by lazy {
    ShaderBrush(
        ImageShader(
            image = cachedFrostGrainBitmap,
            tileModeX = TileMode.Repeated,
            tileModeY = TileMode.Repeated,
        ),
    )
}

private fun rememberFrostGrainBrush(): ShaderBrush = cachedFrostGrainBrush

/**
 * Tracks the device's system wallpaper colors in real time via
 * [WallpaperManager.OnColorsChangedListener] (API 27+) and [Intent.ACTION_WALLPAPER_CHANGED]
 * broadcasts, automatically blending clear frosted glass surfaces with the live wallpaper and
 * active [MaterialTheme.colorScheme].
 *
 * - [transparency]: 0f (milky frosted) .. 1f (ultra-clear transparent glass)
 * - [blurIntensity]: 0f (crisp/unblurred) .. 1f (deep frost haze, grain & hardware window blur)
 * - [glassLook]: 0f (subtle flat tint) .. 1f (pronounced specular sheen & refractive glass rim)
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

    val tintMix = (0.08f + 0.22f * clampedLook).coerceIn(
        0.06f,
        0.34f,
    )
    val clearSurfaceBase = lerp(
        start = colorScheme.surface,
        stop = wallPrimary,
        fraction = if (darkTheme) tintMix else tintMix * 0.55f,
    )
    val cardBase = lerp(
        start = if (darkTheme) colorScheme.surfaceContainerLow else Color.White,
        stop = wallPrimary,
        fraction = if (darkTheme) tintMix * 0.65f else tintMix * 0.30f,
    )
    val strongBase = lerp(
        start = colorScheme.surfaceContainerHigh,
        stop = wallPrimary,
        fraction = if (darkTheme) tintMix * 0.55f else tintMix * 0.32f,
    )
    val chromeBase = lerp(
        start = colorScheme.surfaceContainer,
        stop = wallPrimary,
        fraction = if (darkTheme) tintMix * 0.50f else tintMix * 0.28f,
    )

    // Keep contrast floors safe for Light Theme over dark wallpapers and Dark over bright ones.
    val backdropFloor = if (darkTheme) {
        if (isWindowBlurActive) 0.14f else 0.26f
    } else {
        if (isWindowBlurActive) 0.44f else 0.58f
    }
    val backdropRange = if (isWindowBlurActive) 0.48f else 0.50f
    val baseBackdropAlpha = (
        backdropFloor + (backdropRange * opacityScale) + (0.14f * clampedIntensity)
        ).coerceIn(
        backdropFloor,
        0.88f,
    )

    // Whisper-thin container pane so cards float over the frosted backdrop across all screens.
    val containerAlpha = (0.03f + 0.20f * opacityScale + 0.06f * clampedIntensity).coerceIn(
        0.02f,
        0.36f,
    )

    val cardFloor = if (darkTheme) 0.22f else 0.48f
    val cardAlpha = (cardFloor + 0.44f * opacityScale + 0.10f * clampedIntensity).coerceIn(
        cardFloor,
        0.84f,
    )

    val strongFloor = if (darkTheme) 0.42f else 0.62f
    val strongAlpha = (strongFloor + 0.38f * opacityScale + 0.08f * clampedIntensity).coerceIn(
        strongFloor,
        0.92f,
    )

    // Chrome overlays (floating bottom nav, nav rail, selection actions) stay readable even at
    // 100% transparency so scrolling titles never collide visually with controls.
    val chromeAlpha = (0.64f + 0.24f * opacityScale + 0.06f * clampedIntensity).coerceIn(
        0.62f,
        0.92f,
    )
    val topBarAlpha = (
        (if (darkTheme) 0.52f else 0.72f) + 0.26f * opacityScale + 0.08f * clampedIntensity
        ).coerceIn(
        if (darkTheme) 0.50f else 0.70f,
        0.94f,
    )
    // Modal sheets & dialogs keep strong opacity so underlying titles never bleed harshly.
    val modalAlpha = (0.86f + 0.09f * opacityScale + 0.03f * clampedIntensity).coerceIn(
        0.84f,
        0.96f,
    )

    val frostGrainAlpha = (0.015f + 0.04f * clampedIntensity + 0.012f * clampedLook).coerceIn(
        0.012f,
        0.068f,
    )

    val targetBackdropOverlay = clearSurfaceBase.copy(alpha = baseBackdropAlpha)
    val targetGradientStart = lerp(
        start = Color.White,
        stop = wallSecondary,
        fraction = 0.52f,
    ).copy(
        alpha = (0.05f + 0.20f * clampedLook + 0.09f * clampedIntensity).coerceIn(
            0.03f,
            0.36f,
        ),
    )
    val targetGradientEnd = lerp(
        start = clearSurfaceBase,
        stop = wallTertiary,
        fraction = 0.60f,
    ).copy(
        alpha = (0.06f + 0.18f * clampedLook + 0.08f * clampedIntensity).coerceIn(
            0.03f,
            0.34f,
        ),
    )

    val targetContainerGlass = clearSurfaceBase.copy(alpha = containerAlpha)
    val targetCardGlass = cardBase.copy(alpha = cardAlpha)
    val targetStrongGlass = strongBase.copy(alpha = strongAlpha)
    val targetChromeGlass = chromeBase.copy(alpha = chromeAlpha)
    val targetTopBarGlass = chromeBase.copy(alpha = topBarAlpha)
    val targetModalGlass = strongBase.copy(alpha = modalAlpha)

    // Clear optical glass specular sheen & refractive edge highlight driven by glassLook.
    val targetSheenTopLeft = Color.White.copy(
        alpha = (if (darkTheme) 0.05f + 0.24f * clampedLook else 0.18f + 0.36f * clampedLook)
            .coerceIn(
                0f,
                0.56f,
            ),
    )
    val targetSheenBottomRight = wallPrimary.copy(
        alpha = (0.03f + 0.16f * clampedLook).coerceIn(
            0f,
            0.24f,
        ),
    )
    val targetBorderHighlight = lerp(
        start = Color.White,
        stop = wallPrimary,
        fraction = 0.15f,
    ).copy(
        alpha = (if (darkTheme) 0.16f + 0.44f * clampedLook else 0.34f + 0.52f * clampedLook)
            .coerceIn(
                0.10f,
                0.90f,
            ),
    )
    val targetBorderSecondary = lerp(
        start = if (darkTheme) Color.White else wallPrimary,
        stop = wallSecondary,
        fraction = 0.45f,
    ).copy(
        alpha = (if (darkTheme) 0.06f + 0.18f * clampedLook else 0.12f + 0.24f * clampedLook)
            .coerceIn(
                0.04f,
                0.42f,
            ),
    )

    val animSpec = tween<Color>(durationMillis = 220)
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
    val chromeGlass by animateColorAsState(
        targetChromeGlass,
        animSpec,
        label = "glass_chrome",
    )
    val topBarGlass by animateColorAsState(
        targetTopBarGlass,
        animSpec,
        label = "glass_topbar",
    )
    val modalGlass by animateColorAsState(
        targetModalGlass,
        animSpec,
        label = "glass_modal",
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
        chromeGlass = chromeGlass,
        topBarGlass = topBarGlass,
        modalGlass = modalGlass,
        sheenTopLeft = sheenTopLeft,
        sheenBottomRight = sheenBottomRight,
        borderHighlight = borderHighlight,
        borderSecondary = borderSecondary,
        wallpaperAccent = accent,
        frostGrainAlpha = frostGrainAlpha,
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
 * Lightweight single-pass frosted glass glaze + subtle micro-grain rendered over the live system
 * wallpaper window so frost remains tangible even when hardware cross-window blur is disabled.
 */
@Composable
fun FrostedWallpaperBackdrop(
    modifier: Modifier = Modifier,
    palette: FrostedGlassPalette = LocalFrostedGlass.current,
) {
    if (!palette.isEnabled) return
    val grainBrush = remember { rememberFrostGrainBrush() }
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
                if (palette.frostGrainAlpha > 0f) {
                    drawRect(
                        brush = grainBrush,
                        alpha = palette.frostGrainAlpha,
                    )
                }
            },
    )
}

/**
 * Renders a clear optical glass panel with translucent wallpaper-tinted fill, subtle top bevel
 * highlight, diagonal specular light sheen, optional frost micro-grain, and crisp rim border.
 */
fun Modifier.frostedGlassSurface(
    shape: Shape,
    palette: FrostedGlassPalette,
    strong: Boolean = false,
    chrome: Boolean = false,
    borderWidth: Dp = (0.75f + 0.65f * palette.glassLook).dp,
    fillOverride: Color? = null,
): Modifier = if (palette.isEnabled) {
    val fillColor = fillOverride ?: when {
        chrome -> palette.chromeGlass
        strong -> palette.strongGlass
        else -> palette.cardGlass
    }
    val grainBrush = cachedFrostGrainBrush
    this
        .clip(shape)
        .background(fillColor)
        .drawBehind {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.sheenTopLeft,
                        Color.Transparent,
                        palette.sheenBottomRight,
                    ),
                    start = Offset.Zero,
                    end = Offset(
                        size.width,
                        size.height,
                    ),
                ),
            )
            // Subtle top-edge optical bevel highlight.
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.sheenTopLeft.copy(alpha = palette.sheenTopLeft.alpha * 0.65f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = (size.height * 0.28f).coerceAtLeast(1f),
                ),
            )
            if (palette.frostGrainAlpha > 0f) {
                drawRect(
                    brush = grainBrush,
                    alpha = palette.frostGrainAlpha * 0.85f,
                )
            }
        }
        .then(
            if (borderWidth > 0.dp) {
                Modifier.border(
                    width = borderWidth,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.borderHighlight,
                            palette.borderSecondary,
                            palette.borderHighlight.copy(
                                alpha = palette.borderHighlight.alpha * 0.45f,
                            ),
                        ),
                    ),
                    shape = shape,
                )
            } else {
                Modifier
            },
        )
} else {
    this
}

/**
 * Renders the unified rounded frosted-glass page sheet used as the primary content container on
 * every screen, giving each page a crisp top refractive bevel, subtle optical sheen, micro-grain,
 * and fading rim border over the live wallpaper backdrop.
 */
@Composable
fun Modifier.frostedPageContainer(
    shape: Shape = RoundedCornerShape(
        topStart = 24.dp,
        topEnd = 24.dp,
    ),
    palette: FrostedGlassPalette = LocalFrostedGlass.current,
    fallbackColor: Color = MaterialTheme.colorScheme.background,
): Modifier = if (palette.isEnabled) {
    val grainBrush = cachedFrostGrainBrush
    val borderWidth = (0.75f + 0.55f * palette.glassLook).dp
    this
        .clip(shape)
        .background(palette.containerGlass)
        .drawBehind {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.sheenTopLeft.copy(alpha = palette.sheenTopLeft.alpha * 0.42f),
                        Color.Transparent,
                        palette.sheenBottomRight.copy(
                            alpha = palette.sheenBottomRight.alpha * 0.48f,
                        ),
                    ),
                    start = Offset.Zero,
                    end = Offset(
                        size.width,
                        size.height,
                    ),
                ),
            )
            // Soft top-edge optical bevel along the rounded top arch of the page pane.
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.sheenTopLeft.copy(alpha = palette.sheenTopLeft.alpha * 0.55f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = (size.height * 0.14f).coerceIn(
                        48f,
                        220f,
                    ),
                ),
            )
            if (palette.frostGrainAlpha > 0f) {
                drawRect(
                    brush = grainBrush,
                    alpha = palette.frostGrainAlpha * 0.6f,
                )
            }
        }
        .border(
            width = borderWidth,
            brush = Brush.verticalGradient(
                0f to palette.borderHighlight.copy(alpha = palette.borderHighlight.alpha * 0.85f),
                0.28f to palette.borderSecondary.copy(alpha = palette.borderSecondary.alpha * 0.6f),
                1f to Color.Transparent,
            ),
            shape = shape,
        )
} else {
    this
        .clip(shape)
        .background(fallbackColor)
}

/**
 * Blurs the underlying content behind an active modal sheet or action menu on Android 12+.
 */
fun Modifier.frostedModalBlur(active: Boolean, palette: FrostedGlassPalette): Modifier =
    if (active && palette.isEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.blur(radius = (8f + 14f * palette.blurIntensity).dp)
    } else {
        this
    }

@Composable
fun frostedScaffoldContainerColor(
    fallback: Color = MaterialTheme.colorScheme.surfaceContainer,
): Color = if (LocalFrostedGlass.current.isEnabled) Color.Transparent else fallback

@Composable
fun frostedModalContainerColor(
    fallback: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
): Color = if (LocalFrostedGlass.current.isEnabled) {
    LocalFrostedGlass.current.modalGlass
} else {
    fallback
}

@Composable
fun frostedMenuContainerColor(
    fallback: Color = MaterialTheme.colorScheme.surfaceContainer,
): Color = if (LocalFrostedGlass.current.isEnabled) {
    LocalFrostedGlass.current.modalGlass
} else {
    fallback
}

fun frostedModalBorder(palette: FrostedGlassPalette): BorderStroke? = if (palette.isEnabled) {
    BorderStroke(
        width = (0.75f + 0.55f * palette.glassLook).dp,
        brush = Brush.linearGradient(
            colors = listOf(
                palette.borderHighlight,
                palette.borderSecondary,
                palette.borderHighlight.copy(alpha = palette.borderHighlight.alpha * 0.45f),
            ),
        ),
    )
} else {
    null
}

fun TitleCardShape.toCardShape(isWide: Boolean = false): Shape = when (this) {
    TitleCardShape.ROUNDED -> RoundedCornerShape(18.dp)

    TitleCardShape.SQUIRCLE -> RoundedCornerShape(28.dp)

    TitleCardShape.ARCH -> if (isWide) {
        RoundedCornerShape(
            topStart = 28.dp,
            topEnd = 28.dp,
            bottomEnd = 10.dp,
            bottomStart = 10.dp,
        )
    } else {
        RoundedCornerShape(
            topStart = CornerSize(percent = 48),
            topEnd = CornerSize(percent = 48),
            bottomEnd = CornerSize(size = 14.dp),
            bottomStart = CornerSize(size = 14.dp),
        )
    }

    TitleCardShape.CUT_CORNER -> CutCornerShape(16.dp)

    TitleCardShape.SHARP -> RoundedCornerShape(4.dp)
}

fun TitleCardShape.toArtworkShape(isLandscape: Boolean = false): Shape = when (this) {
    TitleCardShape.ROUNDED -> RoundedCornerShape(14.dp)

    TitleCardShape.SQUIRCLE -> RoundedCornerShape(22.dp)

    TitleCardShape.ARCH -> if (isLandscape) {
        RoundedCornerShape(
            topStart = 22.dp,
            topEnd = 22.dp,
            bottomEnd = 8.dp,
            bottomStart = 8.dp,
        )
    } else {
        RoundedCornerShape(
            topStart = CornerSize(percent = 48),
            topEnd = CornerSize(percent = 48),
            bottomEnd = CornerSize(size = 10.dp),
            bottomStart = CornerSize(size = 10.dp),
        )
    }

    TitleCardShape.CUT_CORNER -> CutCornerShape(12.dp)

    TitleCardShape.SHARP -> RoundedCornerShape(2.dp)
}
