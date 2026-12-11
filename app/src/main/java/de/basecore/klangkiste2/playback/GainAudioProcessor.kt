package de.basecore.klangkiste2.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

@UnstableApi
class GainAudioProcessor : BaseAudioProcessor() {
    @Volatile var targetGain = 1f
    private var current = 1f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) inputAudioFormat
        else AudioProcessor.AudioFormat.NOT_SET

    override fun onFlush() { current = targetGain }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val channels = inputAudioFormat.channelCount
        val float = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val bytes = if (float) 4 else 2
        val target = targetGain
        while (inputBuffer.remaining() >= channels * bytes) {
            val diff = target - current
            current = if (diff > -1e-4f && diff < 1e-4f) target else current + diff * SMOOTHING
            for (c in 0 until channels) {
                if (float) out.putFloat((inputBuffer.getFloat() * current).coerceIn(-1f, 1f))
                else out.putShort((inputBuffer.getShort() * current).toInt().coerceIn(-32768, 32767).toShort())
            }
        }
        while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        out.flip()
    }

    private companion object { const val SMOOTHING = 0.0004f }
}
