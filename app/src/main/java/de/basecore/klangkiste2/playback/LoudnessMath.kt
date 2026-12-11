package de.basecore.klangkiste2.playback

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

object LoudnessMath {
    const val TARGET_DB = -18f
    const val MAX_BOOST_DB = 9f
    const val MAX_CUT_DB = 12f
    private const val GATE_DB = -50f
    private const val PEAK_MARGIN_DB = 0.3f

    fun gainDb(rmsDb: Float, peak: Float, targetDb: Float = TARGET_DB): Float {
        val wanted = (targetDb - rmsDb).coerceIn(-MAX_CUT_DB, MAX_BOOST_DB)
        if (wanted <= 0f || peak <= 0f) return wanted
        val headroom = -20f * log10(peak) - PEAK_MARGIN_DB
        return minOf(wanted, maxOf(headroom, 0f))
    }

    fun linearGain(rmsDb: Float, peak: Float): Float = 10f.pow(gainDb(rmsDb, peak) / 20f)

    class BlockMeter(private val blockSamples: Int) {
        private var sumSq = 0.0
        private var count = 0
        private var gatedSum = 0.0
        private var gatedBlocks = 0
        var peak = 0f
            private set

        fun add(sample: Float) {
            val a = abs(sample)
            if (a > peak) peak = a
            sumSq += sample.toDouble() * sample
            if (++count >= blockSamples) closeBlock()
        }

        private fun closeBlock() {
            val meanSquare = sumSq / count
            if (meanSquare > 10.0.pow(GATE_DB / 10.0)) {
                gatedSum += meanSquare
                gatedBlocks++
            }
            sumSq = 0.0
            count = 0
        }

        fun rmsDb(): Float? =
            if (gatedBlocks == 0) null else (10.0 * log10(gatedSum / gatedBlocks)).toFloat()
    }
}
