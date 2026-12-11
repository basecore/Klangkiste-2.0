package de.basecore.klangkiste2.data

data class NfcConflict(
    val uid: String,
    val ownerLabel: String,
    val targetLabel: String,
    val forTrackId: String?,
    val forPlaylistId: String?
)
