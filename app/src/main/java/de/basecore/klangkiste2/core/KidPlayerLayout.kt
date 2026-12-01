package de.basecore.klangkiste2.core

import kotlin.math.roundToInt

internal enum class KidPlayerItem(val key: String, val isButton: Boolean = false) {
    PLAYBACK("playback", true),
    VOLUME_DOWN("volumeDown", true),
    VOLUME_UP("volumeUp", true),
    PREVIOUS("previous", true),
    REWIND("rewind", true),
    FORWARD("forward", true),
    NEXT("next", true),
    COVER("cover"),
    VOLUME_LEVEL("volumeLevel"),
    TIMELINE("timeline"),
    AUDIOBOOK_TEXT("audiobookText"),
    LIBRARY("library", true),
    RANDOM("random", true),
    SLEEP_TIMER("sleepTimer"),
    LISTENING_TIMER("listeningTimer"),
    BATTERY("battery"),
    WIFI("wifi")
}

internal enum class KidPlayerFont(val key: String, val label: String) {
    SYSTEM("system", "Systemstandard"),
    COMIC_NEUE("comicNeue", "Comic Neue"),
    NUNITO("nunito", "Nunito"),
    ATKINSON("atkinson", "Atkinson Hyperlegible")
}

internal enum class KidButtonShape(val key: String, val label: String) {
    CIRCLE("circle", "Rund"),
    ROUNDED("rounded", "Abgerundet"),
    SQUARE("square", "Eckig")
}

internal const val MIN_KID_TEXT_PERCENT = 75
internal const val MAX_KID_TEXT_PERCENT = 150
private const val POSITION_RANGE = 1000
private const val GRID_STEP = 50

/** Top-left position relative to the available travel after measuring the item. */
internal data class KidPlayerPosition(val x: Int, val y: Int) {
    init {
        require(x in 0..POSITION_RANGE && y in 0..POSITION_RANGE)
    }

    fun offsetPx(travelX: Int, travelY: Int): Pair<Int, Int> =
        toPixels(x, travelX) to toPixels(y, travelY)

    companion object {
        fun fromOffsetPx(
            x: Float, y: Float, travelX: Int, travelY: Int, snapToGrid: Boolean
        ): KidPlayerPosition = KidPlayerPosition(
            fromPixels(x, travelX, snapToGrid), fromPixels(y, travelY, snapToGrid)
        )

        private fun fromPixels(offset: Float, travel: Int, snap: Boolean): Int {
            if (travel <= 0 || !offset.isFinite()) return 0
            val scaled = (offset / travel).coerceIn(0f, 1f) * POSITION_RANGE
            return if (snap) (scaled / GRID_STEP).roundToInt() * GRID_STEP else scaled.roundToInt()
        }

        private fun toPixels(value: Int, travel: Int): Int =
            (travel.coerceAtLeast(0) * (value.toDouble() / POSITION_RANGE)).roundToInt()
    }
}

internal data class KidPlayerStyle(
    val font: KidPlayerFont = KidPlayerFont.SYSTEM,
    val textSizePercent: Int = 100,
    val defaultButtonShape: KidButtonShape = KidButtonShape.CIRCLE,
    val buttonShapes: Map<KidPlayerItem, KidButtonShape> = emptyMap(),
    val positions: Map<KidPlayerItem, KidPlayerPosition> = emptyMap(),
    val snapToGrid: Boolean = true
) {
    init {
        require(textSizePercent in MIN_KID_TEXT_PERCENT..MAX_KID_TEXT_PERCENT)
        require(buttonShapes.keys.all(KidPlayerItem::isButton))
    }

    fun shapeFor(item: KidPlayerItem): KidButtonShape = buttonShapes[item] ?: defaultButtonShape

    fun resetPositions(): KidPlayerStyle = copy(positions = emptyMap())
}
