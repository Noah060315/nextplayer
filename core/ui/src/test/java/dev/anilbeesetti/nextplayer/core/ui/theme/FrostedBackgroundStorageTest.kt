package dev.anilbeesetti.nextplayer.core.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrostedBackgroundStorageTest {

    @Test
    fun extractDominantColorsFromPixels_emptyArrayReturnsEmptyColors() {
        val result = extractDominantColorsFromPixels(intArrayOf())
        assertNull(result.primary)
        assertNull(result.secondary)
        assertNull(result.tertiary)
    }

    @Test
    fun extractDominantColorsFromPixels_monochromeImageReturnsAveragePrimaryOnly() {
        val gray = 0xFF808080.toInt()
        val result = extractDominantColorsFromPixels(IntArray(16) { gray })
        assertNotNull(result.primary)
        assertNull(result.secondary)
        assertNull(result.tertiary)
        val primary = result.primary!!
        assertEquals(
            0.5f,
            primary.red,
            0.02f,
        )
        assertEquals(
            0.5f,
            primary.green,
            0.02f,
        )
        assertEquals(
            0.5f,
            primary.blue,
            0.02f,
        )
    }

    @Test
    fun extractDominantColorsFromPixels_returnsDistinctVibrantColors() {
        val teal = 0xFF22A6B3.toInt()
        val violet = 0xFF6C5CE7.toInt()
        val coral = 0xFFE17055.toInt()
        val pixels = buildList {
            repeat(120) { add(teal) }
            repeat(80) { add(violet) }
            repeat(40) { add(coral) }
        }.toIntArray()

        val result = extractDominantColorsFromPixels(pixels)
        assertNotNull(result.primary)
        assertNotNull(result.secondary)
        assertNotNull(result.tertiary)

        // Most frequent vibrant color (teal) should dominate primary: higher blue/green than red.
        val primary = result.primary!!
        assertTrue(primary.blue > primary.red && primary.green > primary.red)
    }

    @Test
    fun extractDominantColorsFromPixels_ignoresFullyTransparentPixels() {
        val transparentRed = 0x00FF0000
        val solidBlue = 0xFF2266DD.toInt()
        val pixels = IntArray(40) { if (it < 30) transparentRed else solidBlue }

        val result = extractDominantColorsFromPixels(pixels)
        assertNotNull(result.primary)
        assertTrue(result.primary!!.blue > result.primary!!.red)
    }
}
