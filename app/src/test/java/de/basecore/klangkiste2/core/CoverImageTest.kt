package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CoverImageTest {
    @Test
    fun `detects JPEG embedded cover`() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00)
        assertEquals("jpg", CoverImage.embeddedCoverExtension(bytes))
    }

    @Test
    fun `detects PNG embedded cover`() {
        val bytes = byteArrayOf(
            0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte(),
            0x0D, 0x0A, 0x1A, 0x0A
        )
        assertEquals("png", CoverImage.embeddedCoverExtension(bytes))
    }

    @Test
    fun `uses generic extension for unknown image data`() {
        assertEquals("img", CoverImage.embeddedCoverExtension(byteArrayOf(0x00, 0x01, 0x02)))
    }
}
