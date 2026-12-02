package de.basecore.klangkiste2.data

object NfcPlaylistQueue {
    fun orderedTracks(
        items: List<NfcPlaylistItemEntity>,
        tracks: List<TrackWithAudio>
    ): List<TrackWithAudio> {
        val byId = tracks.associateBy { it.track.id }
        return items.sortedBy { it.position }
            .mapNotNull { byId[it.trackId] }
            .filter { it.audioParts.isNotEmpty() }
    }
}