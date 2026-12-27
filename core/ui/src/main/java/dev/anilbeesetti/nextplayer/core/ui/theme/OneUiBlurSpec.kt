package dev.anilbeesetti.nextplayer.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Color curve parameters matching Samsung One UI's saturated glass tone-mapping.
 */
@Immutable
data class OneUiColorCurve(
    val saturation: Float,
    val curveBias: Float,
    val minX: Float = 0f,
    val maxX: Float = 255f,
    val minY: Float,
    val maxY: Float,
)

enum class OneUiSurfaceTier {
    CARD,
    STRONG,
    CHROME,
    MODAL,
}

@Immutable
data class OneUiBlurStyle(
    val blurRadiusDp: Dp,
    val colorCurve: OneUiColorCurve,
    val tintColor: Color,
    val sheenTopColor: Color,
    val fallbackTintColor: Color,
    val darkTheme: Boolean,
    val downsampleScale: Float = 0.5f,
)

internal val OneUiDarkBackdropBase = Color(0xFF091124)
internal val OneUiLightBackdropBase = Color(0xFFEAF0FA)

/**
 * Pure-Kotlin specification mapping app glass preferences to One UI blur radii,
 * vivid color-curve parameters, and surface sheen tokens.
 */
object OneUiBlurSpec {
    const val WINDOW_BLUR_MIN_RADIUS_PX = 16
    const val WINDOW_BLUR_MAX_RADIUS_PX = 100
    const val BASE_SATURATION_BOOST = 0.38f

    fun resolveWindowBlurRadiusPx(blurIntensity: Float): Int {
        val clamped = blurIntensity.coerceIn(
            0f,
            1f,
        )
        if (clamped <= 0.01f) return 0
        return (
            WINDOW_BLUR_MIN_RADIUS_PX +
                clamped * (WINDOW_BLUR_MAX_RADIUS_PX - WINDOW_BLUR_MIN_RADIUS_PX)
            ).roundToInt()
    }

    fun resolveColorCurve(
        darkTheme: Boolean,
        transparency: Float,
        glassLook: Float,
    ): OneUiColorCurve {
        val t = transparency.coerceIn(
            0f,
            1f,
        )
        val look = glassLook.coerceIn(
            0f,
            1f,
        )
        val frost = 1f - t
        val saturation = (1f + 0.20f + 0.28f * look).coerceIn(
            1.15f,
            1.48f,
        )
        val curveBias = if (darkTheme) {
            0.05f + 0.05f * look
        } else {
            -(0.03f + 0.04f * look)
        }
        val minY = if (darkTheme) {
            12f + 10f * frost
        } else {
            20f + 16f * frost
        }
        val maxY = if (darkTheme) {
            222f - 14f * frost
        } else {
            242f - 8f * frost
        }
        return OneUiColorCurve(
            saturation = saturation,
            curveBias = curveBias,
            minX = 0f,
            maxX = 255f,
            minY = minY,
            maxY = maxY,
        )
    }

    fun resolveBlurRadiusDp(tier: OneUiSurfaceTier, blurIntensity: Float): Dp {
        val clamped = blurIntensity.coerceIn(
            0f,
            1f,
        )
        if (clamped <= 0.01f) return 0.dp
        return when (tier) {
            OneUiSurfaceTier.CARD -> (10f + clamped * 18f).dp
            OneUiSurfaceTier.STRONG -> (12f + clamped * 20f).dp
            OneUiSurfaceTier.CHROME -> (14f + clamped * 22f).dp
            OneUiSurfaceTier.MODAL -> (16f + clamped * 24f).dp
        }
    }

    fun resolveStyle(
        tier: OneUiSurfaceTier,
        darkTheme: Boolean,
        transparency: Float,
        blurIntensity: Float,
        glassLook: Float,
        baseTint: Color,
        tintAlpha: Float,
        fallbackAlpha: Float,
    ): OneUiBlurStyle {
        val clampedLook = glassLook.coerceIn(
            0f,
            1f,
        )
        val sheenAlpha = (
            if (darkTheme) {
                0.08f + 0.16f * clampedLook
            } else {
                0.18f + 0.22f * clampedLook
            }
            ).coerceIn(
            0.05f,
            0.42f,
        )
        return OneUiBlurStyle(
            blurRadiusDp = resolveBlurRadiusDp(
                tier = tier,
                blurIntensity = blurIntensity,
            ),
            colorCurve = resolveColorCurve(
                darkTheme = darkTheme,
                transparency = transparency,
                glassLook = clampedLook,
            ),
            tintColor = baseTint.copy(
                alpha = tintAlpha.coerceIn(
                    0f,
                    1f,
                ),
            ),
            sheenTopColor = Color.White.copy(alpha = sheenAlpha),
            fallbackTintColor = baseTint.copy(
                alpha = fallbackAlpha.coerceIn(
                    0f,
                    1f,
                ),
            ),
            darkTheme = darkTheme,
            downsampleScale = 0.5f,
        )
    }
}
