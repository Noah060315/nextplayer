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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.TitleCardShape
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
    val blurState: OneUiBlurState? = null,
    val cardBlurStyle: OneUiBlurStyle? = null,
    val strongBlurStyle: OneUiBlurStyle? = null,
    val chromeBlurStyle: OneUiBlurStyle? = null,
    val modalBlurStyle: OneUiBlurStyle? = null,
) {
    companion object {
        val Disabled = FrostedGlassPalette()
    }
}

val LocalFrostedGlass = compositionLocalOf { FrostedGlassPalette.Disabled }

private val DefaultAuroraTeal = Color(0xFF22A6B3)
private val DefaultAuroraViolet = Color(0xFF6C5CE7)
private val DefaultAuroraCoral = Color(0xFFE17055)

/**
 * Builds the frosted glass palette and One UI GPU blur styles driven by either the user's
 * selected background picture or the built-in glowing atmospheric backdrop.
 *
 * - [transparency]: 0f (milky frosted) .. 1f (ultra-clear acrylic glass)
 * - [blurIntensity]: 0f (crisp/unblurred) .. 1f (deep One UI GPU blur)
 * - [glassLook]: 0f (subtle flat tint) .. 1f (pronounced One UI saturation, sheen & rim bevel)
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

    val blurState = if (enableBackdropCapture) rememberOneUiBlurState() else null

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
    val wallSecondary = extracted.secondary ?: lerp(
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

    // Keep the chosen background picture crisp behind cards so One UI blur pops inside glass panes.
    val backdropBlurDp = 0.dp
    val backdropAlpha = if (darkTheme) {
        (0.14f + 0.22f * opacityScale).coerceIn(
            0.10f,
            0.38f,
        )
    } else {
        (0.18f + 0.24f * opacityScale).coerceIn(
            0.14f,
            0.44f,
        )
    }
    val cardAlpha = if (darkTheme) {
        (0.10f + 0.36f * opacityScale).coerceIn(
            0.08f,
            0.48f,
        )
    } else {
        (0.22f + 0.38f * opacityScale).coerceIn(
            0.18f,
            0.64f,
        )
    }
    val strongAlpha = if (darkTheme) {
        (0.16f + 0.36f * opacityScale).coerceIn(
            0.12f,
            0.56f,
        )
    } else {
        (0.30f + 0.36f * opacityScale).coerceIn(
            0.24f,
            0.70f,
        )
    }
    val chromeAlpha = if (darkTheme) {
        (0.20f + 0.34f * opacityScale).coerceIn(
            0.16f,
            0.58f,
        )
    } else {
        (0.34f + 0.34f * opacityScale).coerceIn(
            0.28f,
            0.72f,
        )
    }
    val topBarAlpha = if (darkTheme) {
        (0.30f + 0.28f * opacityScale).coerceIn(
            0.26f,
            0.64f,
        )
    } else {
        (0.46f + 0.26f * opacityScale).coerceIn(
            0.40f,
            0.76f,
        )
    }
    val modalAlpha = if (darkTheme) {
        (0.42f + 0.28f * opacityScale).coerceIn(
            0.36f,
            0.74f,
        )
    } else {
        (0.56f + 0.24f * opacityScale).coerceIn(
            0.48f,
            0.82f,
        )
    }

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

    val cardBlurStyle = remember(
        cardBase,
        cardAlpha,
        darkTheme,
        clampedTransparency,
        clampedIntensity,
        clampedLook,
    ) {
        OneUiBlurSpec.resolveStyle(
            tier = OneUiSurfaceTier.CARD,
            darkTheme = darkTheme,
            transparency = clampedTransparency,
            blurIntensity = clampedIntensity,
            glassLook = clampedLook,
            baseTint = cardBase,
            tintAlpha = cardAlpha,
            fallbackAlpha = if (darkTheme) 0.72f else 0.78f,
        )
    }
    val strongBlurStyle = remember(
        strongBase,
        strongAlpha,
        darkTheme,
        clampedTransparency,
        clampedIntensity,
        clampedLook,
    ) {
        OneUiBlurSpec.resolveStyle(
            tier = OneUiSurfaceTier.STRONG,
            darkTheme = darkTheme,
            transparency = clampedTransparency,
            blurIntensity = clampedIntensity,
            glassLook = clampedLook,
            baseTint = strongBase,
            tintAlpha = strongAlpha,
            fallbackAlpha = if (darkTheme) 0.78f else 0.84f,
        )
    }
    val chromeBlurStyle = remember(
        chromeBase,
        chromeAlpha,
        darkTheme,
        clampedTransparency,
        clampedIntensity,
        clampedLook,
    ) {
        OneUiBlurSpec.resolveStyle(
            tier = OneUiSurfaceTier.CHROME,
            darkTheme = darkTheme,
            transparency = clampedTransparency,
            blurIntensity = clampedIntensity,
            glassLook = clampedLook,
            baseTint = chromeBase,
            tintAlpha = chromeAlpha,
            fallbackAlpha = if (darkTheme) 0.82f else 0.86f,
        )
    }
    val modalBlurStyle = remember(
        modalBase,
        modalAlpha,
        darkTheme,
        clampedTransparency,
        clampedIntensity,
        clampedLook,
    ) {
        OneUiBlurSpec.resolveStyle(
            tier = OneUiSurfaceTier.MODAL,
            darkTheme = darkTheme,
            transparency = clampedTransparency,
            blurIntensity = clampedIntensity,
            glassLook = clampedLook,
            baseTint = modalBase,
            tintAlpha = modalAlpha,
            fallbackAlpha = if (darkTheme) 0.88f else 0.90f,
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
        frostGrainAlpha = 0f,
        blurState = blurState,
        cardBlurStyle = cardBlurStyle,
        strongBlurStyle = strongBlurStyle,
        chromeBlurStyle = chromeBlurStyle,
        modalBlurStyle = modalBlurStyle,
    )
}

/**
 * Registers the backdrop layer as the One UI GPU blur source for cards and chrome overlays.
 */
fun Modifier.frostedBackdropSource(palette: FrostedGlassPalette): Modifier {
    if (!palette.isEnabled) return this
    val state = palette.blurState ?: return this
    return this.oneUiBlurSource(
        state = state,
        slot = OneUiBlurSourceSlot.BACKDROP,
    )
}

/**
 * Registers foreground scrolling content as a higher-layer One UI GPU blur source so floating
 * navigation bars and rails blur both the backdrop and content behind them.
 */
fun Modifier.frostedChromeContentSource(palette: FrostedGlassPalette): Modifier {
    if (!palette.isEnabled) return this
    val state = palette.blurState ?: return this
    return this
        .nestedScroll(state.chromeNestedScrollConnection)
        .oneUiBlurSource(
            state = state,
            slot = OneUiBlurSourceSlot.CHROME,
        )
}

/**
 * Renders either the user's chosen background picture (kept crisp so One UI blur pops inside
 * glass surfaces) or the built-in glowing multi-orb atmospheric backdrop.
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

    LaunchedEffect(
        palette.backgroundImagePath,
        isDark,
    ) {
        palette.blurState?.notifyBackdropChanged()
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
                onSuccess = { palette.blurState?.notifyBackdropChanged() },
                onError = { palette.blurState?.notifyBackdropChanged() },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val baseColor = if (isDark) OneUiDarkBackdropBase else OneUiLightBackdropBase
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
 * Renders an optical One UI frosted glass panel backed by GPU RenderEffect/AGSL blur when a
 * [OneUiBlurState] is active, with a crisp diagonal specular rim border.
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
    val targetStyle = when {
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

    val blurState = palette.blurState
    if (blurState != null && targetStyle != null) {
        this
            .clip(shape)
            .oneUiBlurSurface(
                state = blurState,
                style = targetStyle,
                useChrome = useChrome,
                extraTintOverlay = if (fillOverride != null && !isModalOverride) {
                    fillOverride.copy(alpha = fillOverride.alpha * 0.45f)
                } else {
                    null
                },
            )
            .then(specularBorder)
    } else {
        val fillColor = fillOverride ?: when {
            chrome -> palette.chromeGlass
            strong -> palette.strongGlass
            else -> palette.cardGlass
        }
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
                        endY = (size.height * 0.34f).coerceAtLeast(1f),
                    ),
                )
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
