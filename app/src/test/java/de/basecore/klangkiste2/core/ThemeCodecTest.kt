package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCodecTest {

    @Test
    fun `parses and serializes theme with player style`() {
        val json = """
            {
              "format": "klangkiste-theme",
              "version": 1,
              "name": "Test",
              "background": "#123456",
              "sleepBackground": "#654321",
              "backgroundMode": "color",
              "sleepBackgroundMode": "color",
              "buttons": {
                "play": "#111111",
                "pause": "#222222",
                "volumeUp": "#333333",
                "volumeDown": "#444444",
                "previous": "#555555",
                "rewind": "#666666",
                "forward": "#777777",
                "next": "#888888"
              },
              "playerStyle": {
                "font": "system",
                "textSizePercent": 100,
                "defaultButtonShape": "circle",
                "snapToGrid": true,
                "positions": {
                  "NAVIGATION": {"x": 10, "y": 20},
                  "STATUS": {"x": 30, "y": 40}
                }
              }
            }
        """.trimIndent()

        val theme = ThemeCodec.parse(json).getOrThrow()
        assertEquals("Test", theme.name)
        assertEquals(100, theme.playerStyle.textSizePercent)
        assertEquals(KidPlayerFont.SYSTEM, theme.playerStyle.font)
        assertEquals(KidButtonShape.CIRCLE, theme.playerStyle.defaultButtonShape)
        assertTrue(theme.playerStyle.snapToGrid)
        assertEquals(10, theme.playerStyle.positions.getValue(KidPlayerItem.NAVIGATION).x)
        assertEquals(20, theme.playerStyle.positions.getValue(KidPlayerItem.NAVIGATION).y)
        assertEquals(30, theme.playerStyle.positions.getValue(KidPlayerItem.STATUS).x)
        assertEquals(40, theme.playerStyle.positions.getValue(KidPlayerItem.STATUS).y)

        val serialized = ThemeCodec.serialize(theme)
        val reparsed = ThemeCodec.parse(serialized).getOrThrow()
        assertEquals(theme, reparsed)
    }

    @Test
    fun `rejects invalid theme json`() {
        val result = ThemeCodec.parse("{}")
        assertTrue(result.isFailure)
    }
}
