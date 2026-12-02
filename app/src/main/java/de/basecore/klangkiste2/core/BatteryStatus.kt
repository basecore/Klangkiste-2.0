package de.basecore.klangkiste2.core

internal fun batteryPercent(level: Int, scale: Int): Int? =
    if (scale > 0 && level in 0..scale) ((level.toLong() * 100) / scale).toInt() else null

internal fun batteryFillStep(percent: Int): Int {
    require(percent in 0..100)
    return when (percent) {
        0 -> 0
        100 -> 7
        else -> (percent / 17 + 1).coerceAtMost(6)
    }
}
