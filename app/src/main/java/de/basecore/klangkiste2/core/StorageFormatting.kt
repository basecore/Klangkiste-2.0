package de.basecore.klangkiste2.core

import java.util.Locale

object StorageFormatting {
    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "–"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        val pattern = when {
            index == 0 || value >= 100.0 -> "%.0f %s"
            value >= 10.0 -> "%.1f %s"
            else -> "%.2f %s"
        }
        return String.format(Locale.GERMANY, pattern, value, units[index])
    }
}
