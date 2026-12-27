package dev.anilbeesetti.nextplayer.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OneUiBlurSpecTest {

    @Test
    fun resolveWindowBlurRadiusPx_clampsAndMapsExpectedRange() {
        assertEquals(
            0,
            OneUiBlurSpec.resolveWindowBlurRadiusPx(0f),
        )
        assertEquals(
            0,
            OneUiBlurSpec.resolveWindowBlurRadiusPx(-1f),
        )
        assertEquals(
            0,
            OneUiBlurSpec.resolveWindowBlurRadiusPx(0.01f),
        )
        assertEquals(
            OneUiBlurSpec.WINDOW_BLUR_MAX_RADIUS_PX,
            OneUiBlurSpec.resolveWindowBlurRadiusPx(1f),
        )
        assertEquals(
            OneUiBlurSpec.WINDOW_BLUR_MAX_RADIUS_PX,
            OneUiBlurSpec.resolveWindowBlurRadiusPx(2f),
        )
        val mid = OneUiBlurSpec.resolveWindowBlurRadiusPx(0.5f)
        assertTrue(
            mid in OneUiBlurSpec.WINDOW_BLUR_MIN_RADIUS_PX..OneUiBlurSpec.WINDOW_BLUR_MAX_RADIUS_PX,
        )
    }

    @Test
    fun resolveBlurRadiusDp_isMonotonicAndOrderedByTier() {
        assertEquals(
            0.dp,
            OneUiBlurSpec.resolveBlurRadiusDp(
                OneUiSurfaceTier.CARD,
                0f,
            ),
        )
        assertEquals(
            0.dp,
            OneUiBlurSpec.resolveBlurRadiusDp(
                OneUiSurfaceTier.MODAL,
                -0.5f,
            ),
        )

        val cardLow = OneUiBlurSpec.resolveBlurRadiusDp(
            OneUiSurfaceTier.CARD,
            0.2f,
        )
        val cardHigh = OneUiBlurSpec.resolveBlurRadiusDp(
            OneUiSurfaceTier.CARD,
            0.9f,
        )
        assertTrue(cardHigh > cardLow)

        val card = OneUiBlurSpec.resolveBlurRadiusDp(
            OneUiSurfaceTier.CARD,
            0.6f,
        )
        val strong = OneUiBlurSpec.resolveBlurRadiusDp(
            OneUiSurfaceTier.STRONG,
            0.6f,
        )
        val chrome = OneUiBlurSpec.resolveBlurRadiusDp(
            OneUiSurfaceTier.CHROME,
            0.6f,
        )
        val modal = OneUiBlurSpec.resolveBlurRadiusDp(
            OneUiSurfaceTier.MODAL,
            0.6f,
        )
        assertTrue(card < strong)
        assertTrue(strong < chrome)
        assertTrue(chrome < modal)
    }

    @Test
    fun resolveColorCurve_boostsSaturationAndBoundsLuminanceRange() {
        val darkLow = OneUiBlurSpec.resolveColorCurve(
            darkTheme = true,
            transparency = 0.5f,
            glassLook = 0.1f,
        )
        val darkHigh = OneUiBlurSpec.resolveColorCurve(
            darkTheme = true,
            transparency = 0.5f,
            glassLook = 0.9f,
        )
        val lightMid = OneUiBlurSpec.resolveColorCurve(
            darkTheme = false,
            transparency = 0.5f,
            glassLook = 0.65f,
        )

        assertTrue(darkLow.saturation > 1.1f)
        assertTrue(darkHigh.saturation > darkLow.saturation)
        assertTrue(darkHigh.minY in 0f..darkHigh.maxY && darkHigh.maxY <= 255f)
        assertTrue(lightMid.minY in 0f..lightMid.maxY && lightMid.maxY <= 255f)
        assertTrue(darkHigh.curveBias > 0f)
        assertTrue(lightMid.curveBias < 0f)
    }

    @Test
    fun resolveStyle_mapsTintFallbackAndSheenAlphas() {
        val style = OneUiBlurSpec.resolveStyle(
            tier = OneUiSurfaceTier.CHROME,
            darkTheme = false,
            transparency = 0.4f,
            blurIntensity = 0.7f,
            glassLook = 0.8f,
            baseTint = Color.White,
            tintAlpha = 0.35f,
            fallbackAlpha = 0.85f,
        )

        assertEquals(
            0.35f,
            style.tintColor.alpha,
            0.001f,
        )
        assertEquals(
            0.85f,
            style.fallbackTintColor.alpha,
            0.001f,
        )
        assertTrue(style.sheenTopColor.alpha in 0.05f..0.42f)
        assertEquals(
            0.5f,
            style.downsampleScale,
            0.001f,
        )
        assertFalse(style.darkTheme)
    }

    @Test
    fun samsungWindowBlurHelpers_handleIdentitiesAndCornerSanitization() {
        assertTrue(
            SamsungOneUiWindowBlur.isSamsungIdentity(
                "samsung",
                "generic",
            ),
        )
        assertTrue(
            SamsungOneUiWindowBlur.isSamsungIdentity(
                "Other",
                "Samsung",
            ),
        )
        assertFalse(
            SamsungOneUiWindowBlur.isSamsungIdentity(
                "Google",
                "google",
            ),
        )
        assertFalse(
            SamsungOneUiWindowBlur.isSamsungIdentity(
                null,
                null,
            ),
        )

        assertEquals(
            0f,
            SamsungOneUiWindowBlur.sanitizeCornerRadius(Float.NaN),
            0.001f,
        )
        assertEquals(
            0f,
            SamsungOneUiWindowBlur.sanitizeCornerRadius(Float.POSITIVE_INFINITY),
            0.001f,
        )
        assertEquals(
            0f,
            SamsungOneUiWindowBlur.sanitizeCornerRadius(-12f),
            0.001f,
        )
        assertEquals(
            24f,
            SamsungOneUiWindowBlur.sanitizeCornerRadius(24f),
            0.001f,
        )
        assertFalse(SamsungOneUiWindowBlur.shouldSuppressBlur(null))
    }
}
