package de.basecore.klangkiste2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.KlangKisteViewModel
import de.basecore.klangkiste2.data.NfcPlaylistItemEntity
import de.basecore.klangkiste2.data.NfcPlaylistWithItems
import de.basecore.klangkiste2.data.TrackWithAudio

@Composable
fun NfcPlaylistsScreen(vm: KlangKisteViewModel, tracks: List<TrackWithAudio>) {
    val playlists by vm.nfcPlaylists.collectAsState()
    var createOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<NfcPlaylistWithItems?>(null) }
    var deleteTarget by remember { mutableStateOf<NfcPlaylistWithItems?>(null) }
    var addTarget by remember { mutableStateOf<NfcPlaylistWithItems?>(null) }
    var startTarget by remember { mutableStateOf<NfcPlaylistItemEntity?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "NFC-Playlists",
                style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFF74B9FF),
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { createOpen = true }) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Text("Neu")
            }
        }
        Text(
            "Eine Playlist fasst mehrere Hörbücher zusammen. Ein NFC-Tag startet die gespeicherte Reihenfolge.",
            style = MaterialTheme.typography.bodySmall
        )
        if (playlists.isEmpty()) {
            Text("Noch keine NFC-Playlist vorhanden.")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            lazyItems(playlists, key = { it.playlist.id }) { playlist ->
                NfcPlaylistCard(
                    playlist = playlist,
                    tracks = tracks,
                    onAssignNfc = { vm.beginNfcPlaylistPairing(playlist.playlist.id) },
                    onRename = { renameTarget = playlist },
                    onDelete = { deleteTarget = playlist },
                    onAdd = { addTarget = playlist },
                    onPlay = { vm.playNfcPlaylist(playlist) },
                    onMove = { item, up -> vm.moveNfcPlaylistItem(item, up) },
                    onRemove = { vm.removeNfcPlaylistItem(it) },
                    onStart = { startTarget = it }
                )
            }
        }
    }

    if (createOpen) {
        PlaylistNameDialog("NFC-Playlist erstellen", "", "") { name, description ->
            vm.createNfcPlaylist(name, description)
            createOpen = false
        }
    }
    renameTarget?.let { playlist ->
        PlaylistNameDialog("NFC-Playlist umbenennen", playlist.playlist.name, playlist.playlist.description) { name, description ->
            vm.renameNfcPlaylist(playlist.playlist.id, name, description)
            renameTarget = null
        }
    }
    deleteTarget?.let { playlist ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Playlist löschen?") },
            text = { Text("Die Playlist und ihre Titelzuordnung werden gelöscht. Die Hörbücher bleiben erhalten.") },
            confirmButton = {
                Button(onClick = {
                    vm.deleteNfcPlaylist(playlist.playlist.id)
                    deleteTarget = null
                }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Abbrechen") } }
        )
    }
    addTarget?.let { playlist ->
        var query by remember { mutableStateOf("") }
        val available = tracks
            .filter { it.audioParts.isNotEmpty() }
            .filter { track -> playlist.items.none { it.trackId == track.track.id } }
            .filter { it.track.title.contains(query, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { addTarget = null },
            title = { Text("Titel hinzufügen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text("Suchen") }
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        lazyItems(available, key = { it.track.id }) { track ->
                            TextButton(onClick = {
                                vm.addTrackToNfcPlaylist(playlist.playlist.id, track.track.id)
                                addTarget = null
                            }) {
                                Text(track.track.title)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { addTarget = null }) { Text("Schließen") } }
        )
    }
    startTarget?.let { item ->
        var minutes by remember { mutableStateOf((item.startPositionMs / 60000L).toString()) }
        AlertDialog(
            onDismissRequest = { startTarget = null },
            title = { Text("Startposition") },
            text = {
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit) },
                    singleLine = true,
                    label = { Text("Start bei Minute") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    val value = minutes.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    vm.setNfcPlaylistItemStart(item, value * 60000L)
                    startTarget = null
                }) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { startTarget = null }) { Text("Abbrechen") } }
        )
    }
}

@Composable
private fun NfcPlaylistCard(
    playlist: NfcPlaylistWithItems,
    tracks: List<TrackWithAudio>,
    onAssignNfc: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAdd: () -> Unit,
    onPlay: () -> Unit,
    onMove: (NfcPlaylistItemEntity, Boolean) -> Unit,
    onRemove: (NfcPlaylistItemEntity) -> Unit,
    onStart: (NfcPlaylistItemEntity) -> Unit
) {
    val playlistItems = playlist.items.sortedBy { it.position }
    val covers = playlistItems
        .mapNotNull { item -> tracks.firstOrNull { it.track.id == item.trackId }?.track?.coverUri }
        .take(4)
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF42494C), contentColor = Color.White)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaylistCover(covers)
                Column(modifier = Modifier.weight(1f)) {
                    Text(playlist.playlist.name, fontWeight = FontWeight.Bold)
                    if (playlist.playlist.description.isNotBlank()) {
                        Text(playlist.playlist.description, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${playlistItems.size} Titel", style = MaterialTheme.typography.bodySmall)
                }
                if (playlist.playlist.nfcUid != null) {
                    Icon(Icons.Outlined.Nfc, contentDescription = "NFC zugeordnet", tint = Color(0xFF74B9FF))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onPlay) { Text("Abspielen") }
                TextButton(onClick = onAdd) { Text("Titel") }
                TextButton(onClick = onAssignNfc) { Text("NFC") }
                TextButton(onClick = onRename) { Icon(Icons.Outlined.Edit, contentDescription = "Umbenennen") }
                TextButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Löschen") }
            }
            playlistItems.forEachIndexed { index, item ->
                val track = tracks.firstOrNull { it.track.id == item.trackId }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${index + 1}.", modifier = Modifier.size(width = 24.dp, height = 0.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track?.track?.title ?: "Nicht verfügbar")
                        if (item.startPositionMs > 0) {
                            Text("Start: ${item.startPositionMs / 60000L} min", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    TextButton(onClick = { onMove(item, true) }, enabled = index > 0) { Text("↑") }
                    TextButton(onClick = { onMove(item, false) }, enabled = index < playlistItems.lastIndex) { Text("↓") }
                    TextButton(onClick = { onStart(item) }) { Text("Start") }
                    TextButton(onClick = { onRemove(item) }) { Text("X") }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCover(covers: List<String?>) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(Color(0xFF74B9FF), RoundedCornerShape(10.dp))
    )
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }
    AlertDialog(
        onDismissRequest = { },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Name") }
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Beschreibung (optional)") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), description.trim()) },
                enabled = name.isNotBlank()
            ) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = { }) { Text("Abbrechen") } }
    )
}