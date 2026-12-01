package de.basecore.klangkiste2.core

import org.json.JSONObject

internal object KidPlayerStyleJson {
    private val fields = setOf("font", "textSizePercent", "defaultButtonShape", "buttonShapes", "positions", "snapToGrid")

    fun encode(style: KidPlayerStyle): JSONObject {
        val shapes = JSONObject()
        val positions = JSONObject()
        KidPlayerItem.entries.forEach { item ->
            style.buttonShapes[item]?.let { shapes.put(item.key, it.key) }
            style.positions[item]?.let { positions.put(item.key, JSONObject().put("x", it.x).put("y", it.y)) }
        }
        return JSONObject().put("font", style.font.key).put("textSizePercent", style.textSizePercent)
            .put("defaultButtonShape", style.defaultButtonShape.key).put("buttonShapes", shapes)
            .put("positions", positions).put("snapToGrid", style.snapToGrid)
    }

    fun decode(root: JSONObject): KidPlayerStyle {
        require(root.keys().asSequence().all { it in fields }) { "Unbekannte Kinderplayer-Einstellung." }
        val font = root.optional("font") { text ->
            KidPlayerFont.entries.firstOrNull { it.key == text } ?: error("Unbekannte Schriftart.")
        } ?: KidPlayerFont.SYSTEM
        val textSize = root.optional("textSizePercent", ::integer) ?: 100
        require(textSize in MIN_KID_TEXT_PERCENT..MAX_KID_TEXT_PERCENT) { "Ungültige Schriftgröße." }
        val defaultShape = root.optional("defaultButtonShape", ::shape) ?: KidButtonShape.CIRCLE
        val shapes = root.optional("buttonShapes") { value ->
            val objectValue = value as? JSONObject ?: error("Tastenformen fehlen.")
            objectValue.keys().asSequence().associate { key -> item(key) to shape(objectValue.get(key)) }
        }.orEmpty()
        require(shapes.keys.all(KidPlayerItem::isButton)) { "Tastenformen gelten nur für Tasten." }
        val positions = root.optional("positions") { value ->
            val objectValue = value as? JSONObject ?: error("Positionen fehlen.")
            objectValue.keys().asSequence().associate { key ->
                val point = objectValue.getJSONObject(key)
                require(point.length() == 2 && point.has("x") && point.has("y")) { "Ungültige Position." }
                val x = integer(point.get("x"))
                val y = integer(point.get("y"))
                require(x in 0..1000 && y in 0..1000) { "Position außerhalb der Vorschau." }
                item(key) to KidPlayerPosition(x, y)
            }
        }.orEmpty()
        val snap = root.optional("snapToGrid") { it as? Boolean ?: error("Ungültige Rastereinstellung.") } ?: true
        return KidPlayerStyle(font, textSize, defaultShape, shapes, positions, snap)
    }

    private fun item(key: String) = KidPlayerItem.entries.firstOrNull { it.key == key } ?: error("Unbekanntes Kinderplayer-Element: $key")
    private fun shape(value: Any) = KidButtonShape.entries.firstOrNull { it.key == value } ?: error("Unbekannte Tastenform.")
    private fun integer(value: Any) = value as? Int ?: error("Eine ganze Zahl ist erforderlich.")
    private fun <T> JSONObject.optional(key: String, read: (Any) -> T): T? = if (has(key)) read(get(key)) else null
}
