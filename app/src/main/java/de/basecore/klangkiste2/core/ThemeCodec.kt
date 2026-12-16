package de.basecore.klangkiste2.core

import org.json.JSONObject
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
    val sleepBackgroundMode: String = "color",
    val playerStyleJson: String? = null
) {
    internal val playerStyle: KidPlayerStyle
        get() = playerStyleJson?.let { KidPlayerStyleJson.decode(JSONObject(it)) } ?: KidPlayerStyle()

    internal fun withPlayerStyle(style: KidPlayerStyle): KidTheme =
        copy(playerStyleJson = style.takeUnless { it == KidPlayerStyle() }?.let { KidPlayerStyleJson.encode(it).toString() })
}

object ThemeCodec {
    const val FORMAT = "klangkiste-theme"
    const val VERSION = 1
    private const val MAX_JSON_CHARS = 512 * 1024
    private const val MAX_IMAGE_CHARS = 384 * 1024
    private val colorPattern = Regex("^#[0-9A-Fa-f]{6}$")

    val PRINCESS_JSON = preset("Prinzessin", "#FFF0F7", "#FFE3F1",
        "#EC4899", "#DB2777", "#F472B6", "#C084FC", "#A855F7", "#F472B6", "#C084FC", "#9333EA")
    val OCEAN_JSON = preset("Ozean", "#EAF6FF", "#DFF3FF",
        "#0EA5E9", "#0284C7", "#38BDF8", "#60A5FA", "#2563EB", "#38BDF8", "#60A5FA", "#1D4ED8")

    val STANDARD_JSON = preset("Standard", "#2C3E50", "#000000",
        "#FF4757", "#FF4757", "#FF4757", "#F1C40F", "#1D719F", "#B74E3A", "#834BA4", "#007E83")
        .replace("\"backgroundMode\": \"original\",",
            "\"backgroundMode\": \"original\",\n  \"sleepBackgroundMode\": \"original\",")

    fun isStandard(theme: KidTheme): Boolean =
        serialize(theme) == serialize(parse(STANDARD_JSON).getOrThrow())

    private fun preset(name: String, background: String, sleep: String, vararg colors: String): String = """
        {
          "format": "$FORMAT",
          "version": $VERSION,
          "name": "$name",
          "background": "$background",
          "sleepBackground": "$sleep",
          "backgroundMode": "original",
          "buttons": {
            "play": "${colors[0]}", "pause": "${colors[1]}",
            "volumeUp": "${colors[2]}", "volumeDown": "${colors[3]}",
            "previous": "${colors[4]}", "rewind": "${colors[5]}",
            "forward": "${colors[6]}", "next": "${colors[7]}"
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
        val buttons = root.optJSONObject("buttons") ?: error("Tastenfarben fehlen.")
        val image = validImage(root, "backgroundImageBase64", "Hintergrundbild")
        val sleepImage = validImage(root, "sleepBackgroundImageBase64", "Schlaf-Hintergrundbild")
        val style = if (root.has("playerStyle")) KidPlayerStyleJson.decode(root.getJSONObject("playerStyle")) else KidPlayerStyle()
        KidTheme(
            name, background, image, sleepBackground, sleepImage,
            validColor(buttons.optString("play"), "Wiedergabe"),
            validColor(buttons.optString("pause"), "Pause"),
            validColor(buttons.optString("volumeUp"), "Lauter"),
            validColor(buttons.optString("volumeDown"), "Leiser"),
            validColor(buttons.optString("previous"), "Zum Anfang"),
            validColor(buttons.optString("rewind"), "Zurück"),
            validColor(buttons.optString("forward"), "Vor"),
            validColor(buttons.optString("next"), "Weiter"),
            validMode(root.optString("backgroundMode", "color"), "Hintergrund"),
            validMode(root.optString("sleepBackgroundMode", "color"), "Schlaf-Hintergrund")
        ).withPlayerStyle(style)
    }

    fun serialize(theme: KidTheme): String {
        val buttons = JSONObject().put("play", theme.play).put("pause", theme.pause)
            .put("volumeUp", theme.volumeUp).put("volumeDown", theme.volumeDown)
            .put("previous", theme.previous).put("rewind", theme.rewind)
            .put("forward", theme.forward).put("next", theme.next)
        val root = JSONObject().put("format", FORMAT).put("version", VERSION).put("name", theme.name)
            .put("background", theme.background).put("sleepBackground", theme.sleepBackground)
            .put("backgroundMode", theme.backgroundMode).put("sleepBackgroundMode", theme.sleepBackgroundMode)
            .put("buttons", buttons)
        theme.backgroundImageBase64?.takeIf { it.isNotBlank() }?.let { root.put("backgroundImageBase64", it) }
        theme.sleepBackgroundImageBase64?.takeIf { it.isNotBlank() }?.let { root.put("sleepBackgroundImageBase64", it) }
        theme.playerStyle.takeUnless { it == KidPlayerStyle() }?.let { root.put("playerStyle", KidPlayerStyleJson.encode(it)) }
        return root.toString(2)
    }

    fun foregroundFor(hex: String): String {
        val rgb = hex.removePrefix("#").chunked(2).map { it.toInt(16) }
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

    private fun validImage(root: JSONObject, field: String, label: String): String? {
        val image = root.optString(field).takeIf { it.isNotBlank() } ?: return null
        require(image.length <= MAX_IMAGE_CHARS) { "Das $label ist zu groß." }
        val clean = image.replace(Regex("\\s"), "")
        require(clean.startsWith("iVBORw0KGgo") || clean.startsWith("/9j/") || clean.startsWith("UklGR")) {
            "Das $label wird nicht unterstützt."
        }
        return image
    }

    private fun linear(channel: Int): Double {
        val value = channel / 255.0
        return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }
}
