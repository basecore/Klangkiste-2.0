package de.basecore.klangkiste2.core

/** Standardpositionen in Tausendstel des freien Verschiebewegs (siehe KidPlayerPosition). */
internal val DefaultKidPositions: Map<KidPlayerItem, KidPlayerPosition> = mapOf(
    KidPlayerItem.LIBRARY to KidPlayerPosition(0, 0),
    KidPlayerItem.RANDOM to KidPlayerPosition(206, 0),
    KidPlayerItem.BATTERY to KidPlayerPosition(564, 0),
    KidPlayerItem.WIFI to KidPlayerPosition(714, 0),
    KidPlayerItem.SLEEP_TIMER to KidPlayerPosition(0, 103),
    KidPlayerItem.LISTENING_TIMER to KidPlayerPosition(455, 103),
    KidPlayerItem.AUDIOBOOK_TEXT to KidPlayerPosition(500, 177),
    KidPlayerItem.COVER to KidPlayerPosition(500, 345),
    KidPlayerItem.VOLUME_DOWN to KidPlayerPosition(177, 612),
    KidPlayerItem.PLAYBACK to KidPlayerPosition(500, 619),
    KidPlayerItem.VOLUME_UP to KidPlayerPosition(823, 612),
    KidPlayerItem.VOLUME_LEVEL to KidPlayerPosition(500, 712),
    KidPlayerItem.PREVIOUS to KidPlayerPosition(122, 818),
    KidPlayerItem.REWIND to KidPlayerPosition(377, 818),
    KidPlayerItem.FORWARD to KidPlayerPosition(626, 818),
    KidPlayerItem.NEXT to KidPlayerPosition(878, 818),
    KidPlayerItem.TIMELINE to KidPlayerPosition(500, 1000)
)
