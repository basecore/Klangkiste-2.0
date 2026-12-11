package de.basecore.klangkiste2.playback

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import java.nio.ByteOrder

data class Loudness(val rmsDb: Float, val peak: Float)

object LoudnessPrefs {
    const val KEY_ENABLED = "enabled"
    private const val FILE = "audio_normalization"

    fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, true)
    fun setEnabled(context: Context, value: Boolean) { prefs(context).edit().putBoolean(KEY_ENABLED, value).apply() }

    fun cached(context: Context, trackId: String): Loudness? {
        val parts = prefs(context).getString("m_$trackId", null)?.split(';') ?: return null
        val rms = parts.getOrNull(0)?.toFloatOrNull() ?: return null
        val peak = parts.getOrNull(1)?.toFloatOrNull() ?: return null
        return Loudness(rms, peak)
    }

    fun store(context: Context, trackId: String, value: Loudness) {
        prefs(context).edit().putString("m_$trackId", "${value.rmsDb};${value.peak}").apply()
    }
}

object LoudnessAnalyzer {
    private const val WINDOW_US = 90_000_000L
    private const val TIMEOUT_MS = 25_000L
    private const val PCM_FLOAT = 4

    fun analyze(context: Context, uri: Uri, cancelled: () -> Boolean): Loudness? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val index = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            extractor.selectTrack(index)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            if (durationUs > 2 * WINDOW_US) extractor.seekTo(durationUs / 4, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            val startUs = extractor.sampleTime.coerceAtLeast(0L)
            val decoder = MediaCodec.createDecoderByType(mime).also { codec = it }
            decoder.configure(format, null, null, 0)
            decoder.start()
            var outFormat = decoder.outputFormat
            var meter: LoudnessMath.BlockMeter? = null
            val info = MediaCodec.BufferInfo()
            val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
            var inputDone = false
            var outputDone = false
            while (!outputDone && !cancelled() && SystemClock.elapsedRealtime() < deadline) {
                if (!inputDone) {
                    val inIndex = decoder.dequeueInputBuffer(5_000)
                    if (inIndex >= 0) {
                        val buffer = decoder.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(buffer, 0)
                        val time = extractor.sampleTime
                        if (size < 0 || time - startUs > WINDOW_US) {
                            decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIndex, 0, size, time, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIndex = decoder.dequeueOutputBuffer(info, 5_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { outFormat = decoder.outputFormat; meter = null }
                    outIndex >= 0 -> {
                        val buffer = decoder.getOutputBuffer(outIndex)
                        if (buffer != null && info.size > 0) {
                            val channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                            val rate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                            val m = meter ?: LoudnessMath.BlockMeter((rate * channels * 0.4).toInt()).also { meter = it }
                            buffer.position(info.offset).limit(info.offset + info.size)
                            buffer.order(ByteOrder.nativeOrder())
                            val float = outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                                outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) == PCM_FLOAT
                            if (float) { val f = buffer.asFloatBuffer(); while (f.hasRemaining()) m.add(f.get()) }
                            else { val s = buffer.asShortBuffer(); while (s.hasRemaining()) m.add(s.get() / 32768f) }
                        }
                        decoder.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
            val finished = meter ?: return null
            val rms = finished.rmsDb() ?: return null
            return Loudness(rms, finished.peak)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
