package de.basecore.klangkiste2.core

import org.json.JSONObject
import java.util.Base64
import kotlin.math.pow

data class KidTheme(
    val name: String,
    val background: String,
    val backgroundImageBase64: String?,
    val sleepBackground: String,
    val sleepBackgroundImageBase64: String?,
    val play: String,
    val pause: String,
    val volumeUp: String,
    val volumeDown: String,
    val previous: String,
    val rewind: String,
    val forward: String,
    val next: String,
    val backgroundMode: String = "color",
    val sleepBackgroundMode: String = "color"
)

object ThemeCodec {
    const val FORMAT = "klangkiste-theme"
    const val VERSION = 1
    private const val MAX_JSON_CHARS = 512 * 1024
    private const val MAX_IMAGE_CHARS = 384 * 1024
    private val colorPattern = Regex("^#[0-9A-Fa-f]{6}$")

    val PRINCESS_JSON = """
        {
          "format": "klangkiste-theme",
          "version": 1,
          "name": "Prinzessin",
          "background": "#FFF0F7",
          "sleepBackground": "#FFE3F1",
          "buttons": {
            "play": "#EC4899",
            "pause": "#DB2777",
            "volumeUp": "#F472B6",
            "volumeDown": "#C084FC",
            "previous": "#A855F7",
            "rewind": "#F472B6",
            "forward": "#C084FC",
            "next": "#9333EA"
          }
        }
    """.trimIndent()

    val OCEAN_JSON = """
        {
          "format": "klangkiste-theme",
          "version": 1,
          "name": "Ozean",
          "background": "#EAF6FF",
          "sleepBackground": "#DFF3FF",
          "buttons": {
            "play": "#0EA5E9",
            "pause": "#0284C7",
            "volumeUp": "#38BDF8",
            "volumeDown": "#60A5FA",
            "previous": "#2563EB",
            "rewind": "#38BDF8",
            "forward": "#60A5FA",
            "next": "#1D4ED8"
          }
        }
    """.trimIndent()

    fun parse(json: String): Result<KidTheme> = runCatching {
        require(json.length <= MAX_JSON_CHARS) { "Die Theme-Datei ist zu groß." }
        val root = JSONObject(json)
        require(root.optString("format") == FORMAT) { "Unbekanntes Theme-Format." }
        require(root.optInt("version") == VERSION) { "Nicht unterstützte Theme-Version." }
        val name = root.optString("name").trim()
        require(name.isNotEmpty() && name.length <= 40) { "Der Theme-Name fehlt oder ist zu lang." }
        val background = validColor(root.optString("background"), "Hintergrund")
        val sleepBackground = validColor(root.optString("sleepBackground"), "Schlaf-Hintergrund")
        val backgroundMode = validMode(root.optString("backgroundMode", "color"), "Hintergrund")
        val sleepBackgroundMode = validMode(root.optString("sleepBackgroundMode", "color"), "Schlaf-Hintergrund")
        val buttons = root.optJSONObject("buttons") ?: error("Tastenfarben fehlen.")
        val image = root.optString("backgroundImageBase64").takeIf { it.isNotBlank() }
        image?.let {
            require(it.length <= MAX_IMAGE_CHARS) { "Das Hintergrundbild ist zu groß." }
            require(isSupportedImage(it)) { "Das Hintergrundbild wird nicht unterstützt." }
        }
        val sleepImage = root.optString("sleepBackgroundImageBase64").takeIf { it.isNotBlank() }
        sleepImage?.let {
            require(it.length <= MAX_IMAGE_CHARS) { "Das Schlaf-Hintergrundbild ist zu groß." }
            require(isSupportedImage(it)) { "Das Schlaf-Hintergrundbild wird nicht unterstützt." }
        }
        KidTheme(
            name = name,
            background = background,
            backgroundImageBase64 = image,
            sleepBackground = sleepBackground,
            sleepBackgroundImageBase64 = sleepImage,
            backgroundMode = backgroundMode,
            sleepBackgroundMode = sleepBackgroundMode,
            play = validColor(buttons.optString("play"), "Wiedergabe"),
            pause = validColor(buttons.optString("pause"), "Pause"),
            volumeUp = validColor(buttons.optString("volumeUp"), "Lauter"),
            volumeDown = validColor(buttons.optString("volumeDown"), "Leiser"),
            previous = validColor(buttons.optString("previous"), "Zum Anfang"),
            rewind = validColor(buttons.optString("rewind"), "Zurück"),
            forward = validColor(buttons.optString("forward"), "Vor"),
            next = validColor(buttons.optString("next"), "Weiter")
        )
    }

    fun serialize(theme: KidTheme): String {
        val buttons = JSONObject()
            .put("play", theme.play)
            .put("pause", theme.pause)
            .put("volumeUp", theme.volumeUp)
            .put("volumeDown", theme.volumeDown)
            .put("previous", theme.previous)
            .put("rewind", theme.rewind)
            .put("forward", theme.forward)
            .put("next", theme.next)
        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("name", theme.name)
            .put("background", theme.background)
            .put("sleepBackground", theme.sleepBackground)
            .put("backgroundMode", theme.backgroundMode)
            .put("sleepBackgroundMode", theme.sleepBackgroundMode)
        theme.backgroundImageBase64?.takeIf { it.isNotBlank() }?.let { root.put("backgroundImageBase64", it) }
        theme.sleepBackgroundImageBase64?.takeIf { it.isNotBlank() }?.let { root.put("sleepBackgroundImageBase64", it) }
        root.put("buttons", buttons)
        return root.toString(2)
    }

    fun foregroundFor(hex: String): String {
        val rgb = parseRgb(hex)
        val luminance = 0.2126 * linear(rgb[0]) + 0.7152 * linear(rgb[1]) + 0.0722 * linear(rgb[2])
        return if (luminance > 0.34) "#111111" else "#FFFFFF"
    }

    private fun validMode(value: String, label: String): String {
        val mode = value.ifBlank { "color" }
        require(mode in setOf("original", "color", "image")) { "Ungültiger $label-Modus." }
        return mode
    }

    private fun validColor(value: String, label: String): String {
        require(colorPattern.matches(value)) { "Ungültige $label-Farbe. Erwartet wird #RRGGBB." }
        return value.uppercase()
    }

    private fun isSupportedImage(base64: String): Boolean {
        val clean = base64.replace(Regex("\\s"), "")
        return clean.startsWith("iVBORw0KGgo") || clean.startsWith("/9j/") || clean.startsWith("UklGR")
    }

    private fun parseRgb(hex: String): IntArray {
        val clean = hex.removePrefix("#")
        return intArrayOf(
            clean.substring(0, 2).toInt(16),
            clean.substring(2, 4).toInt(16),
            clean.substring(4, 6).toInt(16)
        )
    }

    private fun linear(channel: Int): Double {
        val value = channel / 255.0
        return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }
}
