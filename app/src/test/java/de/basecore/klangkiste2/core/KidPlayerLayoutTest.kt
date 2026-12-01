package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KidPlayerLayoutTest {
    @Test
    fun `positions follow available travel on different displays`() {
        val pos = KidPlayerPosition.fromOffsetPx(30f, 60f, 120, 240, false)
        assertEquals(30 to 60, pos.offsetPx(120, 240))
        assertEquals(15 to 90, pos.offsetPx(60, 360))
    }

    @Test
    fun `snap rounds to five percent and clamps to the available area`() {
        assertEquals(KidPlayerPosition(250, 1000), KidPlayerPosition.fromOffsetPx(26f, 105f, 100, 100, true))
        assertEquals(KidPlayerPosition(260, 0), KidPlayerPosition.fromOffsetPx(26f, -5f, 100, 100, false))
        assertEquals(0 to 0, KidPlayerPosition(500, 500).offsetPx(-10, 0))
    }

    @Test
    fun `resetting positions preserves text and shape customizations`() {
        val style = KidPlayerStyle(
            font = KidPlayerFont.COMIC_NEUE, textSizePercent = 140,
            defaultButtonShape = KidButtonShape.ROUNDED,
            buttonShapes = mapOf(KidPlayerItem.PLAYBACK to KidButtonShape.SQUARE),
            positions = mapOf(KidPlayerItem.COVER to KidPlayerPosition(200, 300)),
            snapToGrid = false
        )
        val reset = style.resetPositions()
        assertEquals(style.copy(positions = emptyMap()), reset)
        assertEquals(KidButtonShape.SQUARE, reset.shapeFor(KidPlayerItem.PLAYBACK))
        assertEquals(KidButtonShape.ROUNDED, reset.shapeFor(KidPlayerItem.NAVIGATION))
    }

    @Test
    fun `style rejects text sizes and shape assignments outside the supported range`() {
        assertTrue(runCatching { KidPlayerStyle(textSizePercent = 151) }.isFailure)
        assertTrue(runCatching { KidPlayerStyle(buttonShapes = mapOf(KidPlayerItem.COVER to KidButtonShape.SQUARE)) }.isFailure)
    }
}
