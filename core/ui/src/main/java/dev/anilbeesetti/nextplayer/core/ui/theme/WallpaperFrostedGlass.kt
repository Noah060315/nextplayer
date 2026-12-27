package dev.anilbeesetti.nextplayer.core.ui.theme

import android.os.Build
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.TitleCardShape
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File
import kotlin.math.max

@Stable
data class FrostedGlassPalette(
    val isEnabled: Boolean = false,
    val isWindowBlurActive: Boolean = false,
    val transparency: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_TRANSPARENCY,
    val blurIntensity: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_BLUR_INTENSITY,
    val glassLook: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_LOOK,
    val backgroundImagePath: String = "",
    val backdropBlurDp: Dp = 0.dp,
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
    val backdropHazeState: HazeState? = null,
    val chromeHazeState: HazeState? = null,
    val cardBlurStyle: HazeBlurStyle? = null,
    val strongBlurStyle: HazeBlurStyle? = null,
    val chromeBlurStyle: HazeBlurStyle? = null,
    val modalBlurStyle: HazeBlurStyle? = null,
) {
    companion object {
        val Disabled = FrostedGlassPalette()
    }
}

val LocalFrostedGlass = compositionLocalOf { FrostedGlassPalette.Disabled }

private val DefaultAuroraTeal = Color(0xFF22A6B3)
private val DefaultAuroraViolet = Color(0xFF6C5CE7)
private val DefaultAuroraCoral = Color(0xFFE17055)
private val DarkBackdropBase = Color(0xFF091124)
private val LightBackdropBase = Color(0xFFEAF0FA)
private val DarkBlurBackground = Color(0xFF0A1020)
private val LightBlurBackground = Color(0xFFF2F6FC)

private val cachedFrostGrainBitmap: ImageBitmap by lazy {
    val size = 64
    val pixels = IntArray(size * size)
    var seed = 0x5EED1234
    for (i in pixels.indices) {
        seed = seed * 1664525 + 1013904223
        val v = (seed ushr 24) and 0xFF
        pixels[i] = (255 shl 24) or (v shl 16) or (v shl 8) or v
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

/**
 * Builds the frosted glass palette and shared Haze 2.2 GPU blur styles driven by either the user's
 * selected background picture or the built-in glowing atmospheric backdrop.
 *
 * - [transparency]: 0f (milky frosted) .. 1f (ultra-clear acrylic glass)
 * - [blurIntensity]: 0f (crisp/unblurred) .. 1f (deep GPU blur & soft backdrop haze)
 * - [glassLook]: 0f (subtle flat tint) .. 1f (pronounced specular sheen, grain & rim bevel)
 */
@Composable
fun rememberWallpaperFrostedGlass(
    enabled: Boolean,
    darkTheme: Boolean,
    isWindowBlurActive: Boolean = false,
    transparency: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_TRANSPARENCY,
    blurIntensity: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_BLUR_INTENSITY,
    glassLook: Float = ApplicationPreferences.DEFAULT_FROSTED_GLASS_LOOK,
    backgroundImagePath: String = "",
    enableBackdropCapture: Boolean = false,
): FrostedGlassPalette {
    val colorScheme = MaterialTheme.colorScheme
    var extracted by remember { mutableStateOf(ExtractedBackdropColors()) }

    LaunchedEffect(
        enabled,
        backgroundImagePath,
    ) {
        extracted = if (enabled && backgroundImagePath.isNotBlank()) {
            FrostedBackgroundStorage.extractDominantColors(backgroundImagePath)
        } else {
            ExtractedBackdropColors()
        }
    }

    if (!enabled) return FrostedGlassPalette.Disabled

    val backdropHazeState = if (enableBackdropCapture) rememberHazeState() else null
    val chromeHazeState = if (enableBackdropCapture) rememberHazeState() else null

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
    val opacityScale = 1f - clampedTransparency

    val wallPrimary = extracted.primary ?: lerp(
        DefaultAuroraTeal,
        colorScheme.primary,
        0.35f,
    )
    val wallSecondary =
        extracted.secondary ?: lerp(
            DefaultAuroraViolet,
            colorScheme.secondary,
            0.35f,
        )
    val wallTertiary = extracted.tertiary ?: lerp(
        DefaultAuroraCoral,
        colorScheme.tertiary,
        0.3f,
    )

    val tintMix = (0.08f + 0.18f * clampedLook).coerceIn(
        0.06f,
        0.28f,
    )
    val cardBase = lerp(
        start = if (darkTheme) Color(0xFF1A253A) else Color.White,
        stop = wallPrimary,
        fraction = if (darkTheme) tintMix * 0.58f else tintMix * 0.28f,
    )
    val strongBase = lerp(
        start = if (darkTheme) Color(0xFF1E2B44) else Color.White,
        stop = wallPrimary,
        fraction = if (darkTheme) tintMix * 0.52f else tintMix * 0.26f,
    )
    val chromeBase = lerp(
        start = if (darkTheme) Color(0xFF162238) else Color(0xFFF6F8FD),
        stop = wallSecondary,
        fraction = if (darkTheme) tintMix * 0.45f else tintMix * 0.24f,
    )
    val modalBase = lerp(
        start = if (darkTheme) Color(0xFF141D30) else Color(0xFFF7F9FE),
        stop = wallPrimary,
        fraction = if (darkTheme) tintMix * 0.35f else tintMix * 0.18f,
    )

    val backdropBlurDp = (clampedIntensity * 14f).dp
    val backdropAlpha = if (darkTheme) {
        (0.18f + 0.26f * opacityScale).coerceIn(
            0.14f,
            0.48f,
        )
    } else {
        (0.26f + 0.28f * opacityScale).coerceIn(
            0.20f,
            0.58f,
        )
    }
    val cardAlpha = if (darkTheme) {
        (0.12f + 0.34f * opacityScale).coerceIn(
            0.08f,
            0.56f,
        )
    } else {
        (0.26f + 0.38f * opacityScale).coerceIn(
            0.20f,
            0.70f,
        )
    }
    val strongAlpha = if (darkTheme) {
        (0.18f + 0.36f * opacityScale).coerceIn(
            0.14f,
            0.64f,
        )
    } else {
        (0.38f + 0.36f * opacityScale).coerceIn(
            0.30f,
            0.78f,
        )
    }
    val chromeAlpha = if (darkTheme) {
        (0.22f + 0.34f * opacityScale).coerceIn(
            0.18f,
            0.66f,
        )
    } else {
        (0.42f + 0.34f * opacityScale).coerceIn(
            0.34f,
            0.80f,
        )
    }
    val topBarAlpha = if (darkTheme) {
        (0.36f + 0.28f * opacityScale).coerceIn(
            0.32f,
            0.72f,
        )
    } else {
        (0.54f + 0.26f * opacityScale).coerceIn(
            0.48f,
            0.84f,
        )
    }
    val modalAlpha = if (darkTheme) {
        (0.50f + 0.28f * opacityScale).coerceIn(
            0.42f,
            0.84f,
        )
    } else {
        (0.64f + 0.22f * opacityScale).coerceIn(
            0.56f,
            0.88f,
        )
    }

    val frostGrainAlpha = (0.014f + 0.032f * clampedIntensity + 0.014f * clampedLook)
        .coerceIn(
            0.012f,
            0.06f,
        )

    val scrimBase = if (darkTheme) Color(0xFF070C18) else Color(0xFFF3F6FC)
    val targetBackdropOverlay = scrimBase.copy(alpha = backdropAlpha)
    val targetGradientStart = wallSecondary.copy(alpha = if (darkTheme) 0.16f else 0.14f)
    val targetGradientEnd = wallTertiary.copy(alpha = if (darkTheme) 0.14f else 0.12f)
    val targetContainerGlass = Color.Transparent
    val targetCardGlass = cardBase.copy(alpha = cardAlpha)
    val targetStrongGlass = strongBase.copy(alpha = strongAlpha)
    val targetChromeGlass = chromeBase.copy(alpha = chromeAlpha)
    val targetTopBarGlass = chromeBase.copy(alpha = topBarAlpha)
    val targetModalGlass = modalBase.copy(alpha = modalAlpha)

    val targetSheenTopLeft = Color.White.copy(
        alpha = (if (darkTheme) 0.09f + 0.24f * clampedLook else 0.22f + 0.34f * clampedLook)
            .coerceIn(
                0.06f,
                0.56f,
            ),
    )
    val targetSheenBottomRight = wallPrimary.copy(
        alpha = (0.02f + 0.10f * clampedLook).coerceIn(
            0f,
            0.14f,
        ),
    )
    val targetBorderHighlight = lerp(
        start = Color.White,
        stop = wallPrimary,
        fraction = 0.12f,
    ).copy(
        alpha = (if (darkTheme) 0.26f + 0.42f * clampedLook else 0.42f + 0.44f * clampedLook)
            .coerceIn(
                0.18f,
                0.90f,
            ),
    )
    val targetBorderSecondary = lerp(
        start = if (darkTheme) Color.White else wallPrimary,
        stop = wallSecondary,
        fraction = 0.38f,
    ).copy(
        alpha = (if (darkTheme) 0.09f + 0.16f * clampedLook else 0.16f + 0.22f * clampedLook)
            .coerceIn(
                0.06f,
                0.40f,
            ),
    )

    val animSpec = tween<Color>(durationMillis = 220)
    val backdropOverlay by animateColorAsState(
        targetBackdropOverlay,
        animSpec,
        label = "glass_bg",
    )
    val gradientStart by animateColorAsState(
        targetGradientStart,
        animSpec,
        label = "glass_gs",
    )
    val gradientEnd by animateColorAsState(
        targetGradientEnd,
        animSpec,
        label = "glass_ge",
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
        label = "glass_stl",
    )
    val sheenBottomRight by animateColorAsState(
        targetSheenBottomRight,
        animSpec,
        label = "glass_sbr",
    )
    val borderHighlight by animateColorAsState(
        targetBorderHighlight,
        animSpec,
        label = "glass_bh",
    )
    val borderSecondary by animateColorAsState(
        targetBorderSecondary,
        animSpec,
        label = "glass_bs",
    )
    val accent by animateColorAsState(
        wallPrimary,
        animSpec,
        label = "glass_accent",
    )

    val hazeNoise = (0.03f + clampedLook * 0.12f + clampedIntensity * 0.04f).coerceIn(
        0f,
        0.22f,
    )
    val hazeBackgroundColor = if (darkTheme) DarkBlurBackground else LightBlurBackground
    val cardBlurRadius = (8f + clampedIntensity * 26f).dp
    val strongBlurRadius = (12f + clampedIntensity * 28f).dp
    val chromeBlurRadius = (14f + clampedIntensity * 30f).dp
    val modalBlurRadius = (18f + clampedIntensity * 30f).dp

    val cardBlurStyle = remember(
        cardBase,
        cardAlpha,
        darkTheme,
        cardBlurRadius,
        hazeNoise,
        hazeBackgroundColor,
    ) {
        buildBlurStyle(
            radius = cardBlurRadius,
            noise = hazeNoise,
            backgroundColor = hazeBackgroundColor,
            tintColor = cardBase.copy(alpha = cardAlpha),
            fallbackColor = cardBase.copy(alpha = 0.72f),
        )
    }
    val strongBlurStyle = remember(
        strongBase,
        strongAlpha,
        darkTheme,
        strongBlurRadius,
        hazeNoise,
        hazeBackgroundColor,
    ) {
        buildBlurStyle(
            radius = strongBlurRadius,
            noise = hazeNoise,
            backgroundColor = hazeBackgroundColor,
            tintColor = strongBase.copy(alpha = strongAlpha),
            fallbackColor = strongBase.copy(alpha = 0.78f),
        )
    }
    val chromeBlurStyle = remember(
        chromeBase,
        chromeAlpha,
        darkTheme,
        chromeBlurRadius,
        hazeNoise,
        hazeBackgroundColor,
    ) {
        buildBlurStyle(
            radius = chromeBlurRadius,
            noise = hazeNoise,
            backgroundColor = hazeBackgroundColor,
            tintColor = chromeBase.copy(alpha = chromeAlpha),
            fallbackColor = chromeBase.copy(alpha = 0.82f),
        )
    }
    val modalBlurStyle = remember(
        modalBase,
        modalAlpha,
        darkTheme,
        modalBlurRadius,
        hazeNoise,
        hazeBackgroundColor,
    ) {
        buildBlurStyle(
            radius = modalBlurRadius,
            noise = hazeNoise,
            backgroundColor = hazeBackgroundColor,
            tintColor = modalBase.copy(alpha = modalAlpha),
            fallbackColor = modalBase.copy(alpha = 0.88f),
        )
    }

    return FrostedGlassPalette(
        isEnabled = true,
        isWindowBlurActive = isWindowBlurActive || enableBackdropCapture,
        transparency = clampedTransparency,
        blurIntensity = clampedIntensity,
        glassLook = clampedLook,
        backgroundImagePath = backgroundImagePath,
        backdropBlurDp = backdropBlurDp,
        backdropOverlay = backdropOverlay,
        backdropGradientStart = gradientStart,
        backdropGradientEnd = gradientEnd,
        containerGlass = targetContainerGlass,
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
        backdropHazeState = backdropHazeState,
        chromeHazeState = chromeHazeState,
        cardBlurStyle = cardBlurStyle,
        strongBlurStyle = strongBlurStyle,
        chromeBlurStyle = chromeBlurStyle,
        modalBlurStyle = modalBlurStyle,
    )
}

private fun buildBlurStyle(
    radius: Dp,
    noise: Float,
    backgroundColor: Color,
    tintColor: Color,
    fallbackColor: Color,
): HazeBlurStyle = HazeBlurStyle {
    blurRadius(radius)
    noiseFactor(noise)
    backgroundColor(backgroundColor)
    colorEffects(listOf(HazeColorEffect.tint(tintColor)))
    fallbackColorEffect(HazeColorEffect.tint(fallbackColor))
}

/**
 * Registers the backdrop layer as a Haze GPU blur source for both normal cards and chrome overlays.
 */
fun Modifier.frostedBackdropSource(palette: FrostedGlassPalette): Modifier {
    if (!palette.isEnabled) return this
    var result = this
    palette.backdropHazeState?.let { state ->
        result = result.hazeSource(
            state = state,
            zIndex = 0f,
        )
    }
    palette.chromeHazeState?.let { state ->
        result = result.hazeSource(
            state = state,
            zIndex = 0f,
        )
    }
    return result
}

/**
 * Registers foreground scrolling content as a higher z-index Haze GPU blur source so floating
 * navigation bars, rails, and dialogs blur both the backdrop and content behind them.
 */
fun Modifier.frostedChromeContentSource(palette: FrostedGlassPalette): Modifier {
    if (!palette.isEnabled) return this
    val chromeState = palette.chromeHazeState ?: return this
    return this.hazeSource(
        state = chromeState,
        zIndex = 1f,
    )
}

/**
 * Renders either the user's chosen background picture (softly GPU-blurred on Android 12+) or the
 * built-in glowing multi-orb atmospheric backdrop, registered as the Haze GPU blur source.
 */
@Composable
fun FrostedWallpaperBackdrop(
    modifier: Modifier = Modifier,
    palette: FrostedGlassPalette = LocalFrostedGlass.current,
) {
    if (!palette.isEnabled) return
    val context = LocalContext.current
    val backgroundFile = remember(palette.backgroundImagePath) {
        palette.backgroundImagePath
            .takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.takeIf { it.isFile }
    }
    val isDark = MaterialTheme.colorScheme.background.let {
        (0.299f * it.red + 0.587f * it.green + 0.114f * it.blue) < 0.5f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .frostedBackdropSource(palette),
    ) {
        if (backgroundFile != null) {
            val imageRequest = remember(
                context,
                backgroundFile,
            ) {
                ImageRequest.Builder(context)
                    .data(backgroundFile)
                    .size(FrostedBackgroundStorage.MAX_DIMENSION_PX)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            palette.backdropBlurDp > 0.dp
                        ) {
                            Modifier.blur(
                                radius = palette.backdropBlurDp,
                                edgeTreatment = BlurredEdgeTreatment.Rectangle,
                            )
                        } else {
                            Modifier
                        },
                    ),
            )
        } else {
            val baseColor = if (isDark) DarkBackdropBase else LightBackdropBase
            val orbAlpha = if (isDark) 0.56f else 0.34f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(baseColor)
                    .drawBehind {
                        val longest = max(
                            size.width,
                            size.height,
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    DefaultAuroraTeal.copy(alpha = orbAlpha),
                                    Color.Transparent,
                                ),
                                center = Offset(
                                    size.width * 0.88f,
                                    size.height * 0.14f,
                                ),
                                radius = longest * 0.62f,
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    DefaultAuroraViolet.copy(alpha = orbAlpha * 0.92f),
                                    Color.Transparent,
                                ),
                                center = Offset(
                                    size.width * 0.72f,
                                    size.height * 0.52f,
                                ),
                                radius = longest * 0.58f,
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    DefaultAuroraCoral.copy(alpha = orbAlpha * 0.76f),
                                    Color.Transparent,
                                ),
                                center = Offset(
                                    size.width * 0.12f,
                                    size.height * 0.58f,
                                ),
                                radius = longest * 0.52f,
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    palette.wallpaperAccent.copy(alpha = orbAlpha * 0.82f),
                                    Color.Transparent,
                                ),
                                center = Offset(
                                    size.width * 0.25f,
                                    size.height * 0.94f,
                                ),
                                radius = longest * 0.60f,
                            ),
                        )
                    },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(color = palette.backdropOverlay)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = if (isDark) 0.18f else 0.03f),
                                Color.Transparent,
                                Color.Black.copy(alpha = if (isDark) 0.24f else 0.06f),
                            ),
                        ),
                    )
                },
        )
    }
}

/**
 * Renders an optical frosted glass panel backed by real Haze GPU backdrop blur when a [HazeState]
 * is active, with a crisp top bevel highlight and specular rim border.
 */
fun Modifier.frostedGlassSurface(
    shape: Shape,
    palette: FrostedGlassPalette,
    strong: Boolean = false,
    chrome: Boolean = false,
    borderWidth: Dp = (0.9f + 0.5f * palette.glassLook).dp,
    fillOverride: Color? = null,
): Modifier = if (palette.isEnabled) {
    val isModalOverride = fillOverride != null && fillOverride == palette.modalGlass
    val useChrome = chrome || isModalOverride
    val targetHazeState = if (useChrome) {
        palette.chromeHazeState ?: palette.backdropHazeState
    } else {
        palette.backdropHazeState
    }
    val targetBlurStyle = when {
        isModalOverride -> palette.modalBlurStyle
        chrome -> palette.chromeBlurStyle
        strong -> palette.strongBlurStyle
        else -> palette.cardBlurStyle
    }

    val specularBorder = if (borderWidth > 0.dp) {
        Modifier.border(
            width = borderWidth,
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.borderHighlight,
                    palette.borderSecondary,
                    palette.borderHighlight.copy(alpha = palette.borderHighlight.alpha * 0.42f),
                ),
            ),
            shape = shape,
        )
    } else {
        Modifier
    }

    if (targetHazeState != null && targetBlurStyle != null) {
        this
            .clip(shape)
            .hazeBlur(
                input = HazeInput.Sources(targetHazeState),
                style = targetBlurStyle,
                performanceMode = HazePerformanceMode.Default,
            )
            .then(
                if (fillOverride != null && !isModalOverride) {
                    Modifier.background(fillOverride.copy(alpha = fillOverride.alpha * 0.45f))
                } else {
                    Modifier
                },
            )
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.sheenTopLeft.copy(alpha = palette.sheenTopLeft.alpha * 0.55f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = (size.height * 0.22f).coerceAtLeast(1f),
                    ),
                )
            }
            .then(specularBorder)
    } else {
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
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.sheenTopLeft.copy(alpha = palette.sheenTopLeft.alpha * 0.65f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = (size.height * 0.26f).coerceAtLeast(1f),
                    ),
                )
                if (palette.frostGrainAlpha > 0f) {
                    drawRect(
                        brush = grainBrush,
                        alpha = palette.frostGrainAlpha * 0.85f,
                    )
                }
            }
            .then(specularBorder)
    }
} else {
    this
}

/**
 * Clips page content cleanly when frosted glass is enabled without adding an opaque or tinted box
 * layer behind floating glass cards.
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
    this.clip(shape)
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
        width = (0.9f + 0.5f * palette.glassLook).dp,
        brush = Brush.linearGradient(
            colors = listOf(
                palette.borderHighlight,
                palette.borderSecondary,
                palette.borderHighlight.copy(alpha = palette.borderHighlight.alpha * 0.42f),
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
