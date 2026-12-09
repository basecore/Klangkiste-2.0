package de.basecore.klangkiste2.playback

import android.content.Context
import android.media.AudioFormat as PlatformAudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import de.basecore.klangkiste2.data.AudioPartEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val BOOK_AUDIO_PREFS = "book_audio"
internal const val BOOK_GAIN_ENABLED = "normalize_book_loudness"

internal class BookEnergy {
    private var duration = 0.0
    private var weightedPower = 0.0
    private var peak = 0.0

    fun observePeak(sample: Double) {
        peak = maxOf(peak, abs(sample))
    }

    fun add(sumSquares: Double, sampleCount: Long, samplesPerSecond: Int) {
        require(samplesPerSecond > 0)
        duration += sampleCount.toDouble() / samplesPerSecond
        weightedPower += sumSquares / samplesPerSecond
    }

    fun gain(): Float {
        if (duration <= 0.0 || weightedPower <= 0.0 || peak <= 0.0) return 1f
        val targetGain = 0.055 / sqrt(weightedPower / duration)
        return minOf(targetGain, 0.89 / peak, 8.0).toFloat()
    }
}

@UnstableApi
internal class BookGainProcessor : BaseAudioProcessor() {
    @Volatile var factor = 1f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) inputAudioFormat
        else AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val gain = factor
        val out = replaceOutputBuffer(inputBuffer.remaining()).order(inputBuffer.order())
        if (gain == 1f) {
            out.put(inputBuffer)
        } else {
            while (inputBuffer.remaining() >= 2) {
                val scaled = (inputBuffer.getShort() * gain).roundToInt()
                out.putShort(scaled.coerceIn(-32768, 32767).toShort())
            }
            out.put(inputBuffer)
        }
        out.flip()
    }
}

internal class BookGainCache(private val context: Context) {
    private val prefs = context.getSharedPreferences("book_gain_cache_v2", Context.MODE_PRIVATE)

    suspend fun getOrMeasure(parts: List<AudioPartEntity>): Float? {
        if (parts.isEmpty()) return null
        val ordered = parts.sortedBy { it.position }
        val uris = ordered.map { Uri.parse(it.uriString) }
        if (uris.any { it.scheme !in setOf("content", "file", "android.resource") }) return null
        val digest = MessageDigest.getInstance("SHA-256")
        ordered.forEach {
            digest.update(it.id.toByteArray(Charsets.UTF_8))
            digest.update(0.toByte())
            digest.update(it.uriString.toByteArray(Charsets.UTF_8))
            digest.update(0.toByte())
        }
        val key = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        prefs.getFloat(key, -1f).takeIf { it > 0f && it <= 8f }?.let { return it }

        return try {
            val book = BookEnergy()
            for (uri in uris) measure(uri, book)
            book.gain().also { prefs.edit().putFloat(key, it).apply() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun measure(uri: Uri, book: BookEnergy) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val index = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("No audio track")
            val format = extractor.getTrackFormat(index)
            val mime = requireNotNull(format.getString(MediaFormat.KEY_MIME))
            extractor.selectTrack(index)
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var sum = 0.0
            var count = 0L
            var inputEnded = false
            var outputEnded = false
            var idle = 0
            val info = MediaCodec.BufferInfo()
            while (!outputEnded) {
                currentCoroutineContext().ensureActive()
                if (!inputEnded) {
                    val slot = decoder.dequeueInputBuffer(5_000)
                    if (slot >= 0) {
                        val input = requireNotNull(decoder.getInputBuffer(slot))
                        input.clear()
                        val size = extractor.readSampleData(input, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(slot, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEnded = true
                        } else {
                            decoder.queueInputBuffer(slot, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                when (val slot = decoder.dequeueOutputBuffer(info, 5_000)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (count > 0) {
                            book.add(sum, count, rate * channels)
                            sum = 0.0
                            count = 0L
                        }
                        val output = decoder.outputFormat
                        rate = output.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        if (output.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            check(output.getInteger(MediaFormat.KEY_PCM_ENCODING) ==
                                PlatformAudioFormat.ENCODING_PCM_16BIT)
                        }
                        idle = 0
                    }
                    MediaCodec.INFO_TRY_AGAIN_LATER -> check(++idle < 600)
                    else -> if (slot >= 0) {
                        try {
                            if (info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                val pcm = requireNotNull(decoder.getOutputBuffer(slot))
                                    .duplicate().order(ByteOrder.nativeOrder())
                                pcm.limit(info.offset + info.size)
                                pcm.position(info.offset)
                                while (pcm.remaining() >= 2) {
                                    val sample = pcm.getShort() / 32768.0
                                    book.observePeak(sample)
                                    sum += sample * sample
                                    count++
                                }
                            }
                            outputEnded = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        } finally {
                            decoder.releaseOutputBuffer(slot, false)
                        }
                        idle = 0
                    }
                }
            }
            if (count > 0) book.add(sum, count, rate * channels)
        } finally {
            try { codec?.release() } finally { extractor.release() }
        }
    }
}
