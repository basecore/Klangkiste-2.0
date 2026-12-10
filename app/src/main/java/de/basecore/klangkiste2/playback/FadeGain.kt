package de.basecore.klangkiste2.playback

internal fun fadeGain(remainingMs: Long, fadeMs: Long): Float =
    (remainingMs.toFloat() / fadeMs).coerceIn(0f, 1f)
