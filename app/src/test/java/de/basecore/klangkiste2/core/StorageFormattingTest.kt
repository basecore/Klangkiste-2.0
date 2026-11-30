package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageFormattingTest {
    @Test
    fun formatsBytesInGermanUnits() {
        assertEquals("512 B", StorageFormatting.formatBytes(512L))
        assertEquals("1,50 KB", StorageFormatting.formatBytes(1536L))
        assertEquals("1,50 MB", StorageFormatting.formatBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2,00 GB", StorageFormatting.formatBytes((2.0 * 1024 * 1024 * 1024).toLong()))
    }
}
