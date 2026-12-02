package de.basecore.klangkiste2.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NfcPlaylistQueueTest {
    private fun track(id: String, title: String): TrackWithAudio {
        return TrackWithAudio(
            track = TrackEntity(id = id, title = title),
            audioParts = listOf(
                AudioPartEntity(
                    trackId = id,
                    position = 0,
                    uriString = "file:///audio/$id.mp3",
                    displayName = "$id.mp3"
                )
            )
        )
    }

    @Test
    fun ordersPlaylistItemsByPositionAndSkipsUnavailableTracks() {
        val playlist = NfcPlaylistWithItems(
            playlist = NfcPlaylistEntity(id = "playlist", name = "Nacht"),
            items = listOf(
                NfcPlaylistItemEntity(playlistId = "playlist", trackId = "c", position = 2),
                NfcPlaylistItemEntity(playlistId = "playlist", trackId = "a", position = 0),
                NfcPlaylistItemEntity(playlistId = "playlist", trackId = "missing", position = 1)
            )
        )
        val tracks = listOf(track("c", "C"), track("a", "A"))

        val result = NfcPlaylistQueue.orderedTracks(playlist.items, tracks)

        assertEquals(listOf("a", "c"), result.map { it.track.id })
    }

    @Test
    fun emptyPlaylistHasNoPlayableTracks() {
        val result = NfcPlaylistQueue.orderedTracks(emptyList(), listOf(track("a", "A")))

        assertEquals(emptyList<TrackWithAudio>(), result)
    }
}