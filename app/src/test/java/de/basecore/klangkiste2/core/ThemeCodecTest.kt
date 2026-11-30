package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCodecTest {
    @Test
    fun `princess and ocean themes are valid`() {
        val princess = ThemeCodec.parse(ThemeCodec.PRINCESS_JSON).getOrThrow()
        val ocean = ThemeCodec.parse(ThemeCodec.OCEAN_JSON).getOrThrow()
        assertEquals("Prinzessin", princess.name)
        assertEquals("Ozean", ocean.name)
        assertEquals("#EC4899", princess.play)
        assertEquals("#0EA5E9", ocean.play)
    }

    @Test
    fun `unsupported version is rejected`() {
        val json = ThemeCodec.PRINCESS_JSON.replace("\"version\": 1", "\"version\": 2")
        assertTrue(ThemeCodec.parse(json).isFailure)
    }

    @Test
    fun `invalid color is rejected`() {
        val json = ThemeCodec.PRINCESS_JSON.replace("#EC4899", "pink")
        assertTrue(ThemeCodec.parse(json).isFailure)
    }

    @Test
    fun `oversized theme is rejected`() {
        val json = "{".repeat(600 * 1024)
        assertTrue(ThemeCodec.parse(json).isFailure)
    }

    @Test
    fun `unsupported image is rejected`() {
        val json = ThemeCodec.PRINCESS_JSON.replace(
            "\"buttons\":",
            "\"backgroundImageBase64\": \"aGVsbG8=\",\n  \"buttons\":"
        )
        assertTrue(ThemeCodec.parse(json).isFailure)
    }

    @Test
    fun `serialization round trip preserves theme`() {
        val original = ThemeCodec.parse(ThemeCodec.OCEAN_JSON).getOrThrow()
        val restored = ThemeCodec.parse(ThemeCodec.serialize(original)).getOrThrow()
        assertEquals(original, restored)
    }

    @Test
    fun `foreground ensures readable contrast`() {
        assertEquals("#FFFFFF", ThemeCodec.foregroundFor("#0EA5E9"))
        assertEquals("#111111", ThemeCodec.foregroundFor("#F472B6"))
    }
}