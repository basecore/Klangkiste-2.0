package de.basecore.klangkiste2.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import de.basecore.klangkiste2.R
import java.io.File

enum class CustomVoicePrompt(
    val id: String,
    val title: String,
    val fileName: String,
    val defaultText: String,
    val hasBundledFallback: Boolean
) {
    GOODNIGHT(
        "goodnight",
        "Gute Nacht",
        "gutenacht.m4a",
        "Das war die letzte Geschichte für heute. Jetzt ist Schlafenszeit. Gute Nacht.",
        true
    ),
    QUIET_TIME(
        "quiet_time",
        "Ruhezeit",
        "ruhezeit.m4a",
        "Jetzt ist Ruhezeit.",
        true
    ),
    LISTENING_TIME_USED_UP(
        "listening_time_used_up",
        "Hörzeit aufgebraucht",
        "hoerzeit_aufgebraucht.m4a",
        "Deine Hörzeit für heute ist aufgebraucht.",
        true
    ),
    ERROR(
        "error",
        "Fehler",
        "fehler.m4a",
        "Oh, ein Fehler ist passiert. Bitte hole einen Erwachsenen.",
        true
    );

    companion object {
        fun byId(value: String): CustomVoicePrompt? =
            entries.firstOrNull { it.id == value }
    }
}

sealed class VoicePromptSource {
    data class Saved(val file: File) : VoicePromptSource()
    data class Bundled(val resourceId: Int) : VoicePromptSource()
    data object Unavailable : VoicePromptSource()
}

class CustomVoicePromptManager(private val context: Context) {

    private val directory = File(context.filesDir, "custom-voice-prompts").apply { mkdirs() }
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var recorder: MediaRecorder? = null
    private var activePrompt: CustomVoicePrompt? = null
    private var focusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change != AudioManager.AUDIOFOCUS_GAIN) {
            stopRecording()
        }
    }

    fun file(prompt: CustomVoicePrompt): File = File(directory, prompt.fileName)

    fun tempFile(prompt: CustomVoicePrompt): File =
        File(directory, "${prompt.fileName}.recording")

    fun hasSaved(prompt: CustomVoicePrompt): Boolean {
        val file = file(prompt)
        return file.isFile && file.length() > 0L
    }

    fun isRecording(): Boolean = recorder != null

    fun activePrompt(): CustomVoicePrompt? = activePrompt

    fun source(prompt: CustomVoicePrompt): VoicePromptSource {
        val saved = file(prompt)
        if (saved.isFile && saved.length() > 0L) {
            return VoicePromptSource.Saved(saved)
        }
        return when (prompt) {
            CustomVoicePrompt.GOODNIGHT -> VoicePromptSource.Bundled(R.raw.gutenacht)
            CustomVoicePrompt.QUIET_TIME -> VoicePromptSource.Bundled(R.raw.ruhezeit)
            CustomVoicePrompt.LISTENING_TIME_USED_UP -> VoicePromptSource.Bundled(R.raw.hoerzeit_aufgebraucht)
            CustomVoicePrompt.ERROR -> VoicePromptSource.Bundled(R.raw.erwachsenen)
            else -> VoicePromptSource.Unavailable
        }
    }

    fun startRecording(prompt: CustomVoicePrompt): Boolean {
        if (recorder != null) return false

        val target = tempFile(prompt)
        runCatching { target.delete() }

        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        return try {
            newRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            newRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            newRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            newRecorder.setAudioEncodingBitRate(96_000)
            newRecorder.setAudioSamplingRate(44_100)
            newRecorder.setOutputFile(target.absolutePath)
            newRecorder.prepare()
            requestAudioFocus()
            newRecorder.start()
            recorder = newRecorder
            activePrompt = prompt
            true
        } catch (error: Throwable) {
            runCatching { newRecorder.release() }
            runCatching { target.delete() }
            false
        }
    }

    fun stopRecording(): Boolean {
        val current = recorder ?: return false
        recorder = null
        abandonAudioFocus()

        return try {
            current.stop()
            true
        } catch (error: Throwable) {
            false
        } finally {
            runCatching { current.release() }
        }
    }

    fun discardRecording(prompt: CustomVoicePrompt) {
        if (activePrompt == prompt) {
            activePrompt = null
            val current = recorder
            recorder = null
            abandonAudioFocus()
            runCatching { current?.stop() }
            runCatching { current?.release() }
        }
        runCatching { tempFile(prompt).delete() }
    }

    fun commitRecording(prompt: CustomVoicePrompt): Boolean {
        if (recorder != null) return false

        val temporary = tempFile(prompt)
        val target = file(prompt)

        if (!temporary.isFile || temporary.length() <= 0L) {
            runCatching { temporary.delete() }
            return false
        }

        val committed = temporary.renameTo(target)
        if (committed) {
            if (activePrompt == prompt) {
                activePrompt = null
            }
        } else {
            runCatching { temporary.delete() }
        }
        return committed
    }

    fun reset(prompt: CustomVoicePrompt) {
        if (activePrompt == prompt) {
            activePrompt = null
        }
        runCatching { file(prompt).delete() }
    }

    fun release() {
        val current = recorder
        recorder = null
        activePrompt = null
        abandonAudioFocus()
        runCatching { current?.stop() }
        runCatching { current?.release() }
    }

    private fun requestAudioFocus() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            focusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }
}
