package de.basecore.klangkiste2.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KidPlayerStyleJsonTest {
    @Test fun legacyThemeUsesDefaultStyle() {
        val legacy = ThemeCodec.parse(ThemeCodec.PRINCESS_JSON).getOrThrow()
        assertEquals(KidPlayerStyle(), legacy.playerStyle)
        assertFalse(JSONObject(ThemeCodec.serialize(legacy)).has("playerStyle"))
    }

    @Test fun customStyleRoundTripsWithBackgroundModes() {
        val style = KidPlayerStyle(KidPlayerFont.COMIC_NEUE, 125, KidButtonShape.ROUNDED,
            mapOf(KidPlayerItem.NAVIGATION to KidButtonShape.SQUARE),
            mapOf(KidPlayerItem.COVER to KidPlayerPosition(100, 550)), false)
        val theme = ThemeCodec.parse(ThemeCodec.OCEAN_JSON).getOrThrow()
            .copy(backgroundMode = "original", sleepBackgroundMode = "color").withPlayerStyle(style)
        val restored = ThemeCodec.parse(ThemeCodec.serialize(theme)).getOrThrow()
        assertEquals(style, restored.playerStyle)
        assertEquals(theme, restored)
    }

    @Test fun malformedCustomizationIsRejected() {
        val invalid = listOf(
            JSONObject().put("font", "not-a-font"),
            JSONObject().put("textSizePercent", 151),
            JSONObject().put("snapToGrid", "false"),
            JSONObject().put("positions", JSONObject().put("cover", JSONObject().put("x", -1).put("y", 0))),
            JSONObject().put("buttonShapes", JSONObject().put("cover", "square"))
        )
        invalid.forEach { style ->
            val root = JSONObject(ThemeCodec.OCEAN_JSON).put("playerStyle", style)
            assertTrue(ThemeCodec.parse(root.toString()).isFailure)
        }
    }
}
