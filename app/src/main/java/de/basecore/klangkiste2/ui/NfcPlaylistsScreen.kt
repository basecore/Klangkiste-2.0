package de.basecore.klangkiste2.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.KlangKisteViewModel
import de.basecore.klangkiste2.data.KlangKisteDatabase
import de.basecore.klangkiste2.data.NfcPlaylistItemEntity
import de.basecore.klangkiste2.data.NfcPlaylistWithItems
import de.basecore.klangkiste2.data.TrackWithAudio
import kotlinx.coroutines.delay

private data class PendingImport(
    val playlistId: String,
    val baseIds: Set<String>,
    val sawPreview: Boolean = false
)

private suspend fun addTracksInOrder(context: Context, playlistId: String, trackIds: List<String>) {
    val dao = KlangKisteDatabase.get(context.applicationContext).nfcPlaylistDao()
    val current = dao.get(playlistId) ?: return
    val existing = current.items.map { it.trackId }.toSet()
    var next = (current.items.maxOfOrNull { it.position } ?: -1) + 1
    val newItems = trackIds.distinct().filter { it !in existing }.map { id ->
        val item = NfcPlaylistItemEntity(playlistId = playlistId, trackId = id, position = next)
        next += 1
        item
    }
    if (newItems.isNotEmpty()) {
        dao.insertItems(newItems)
        dao.upsert(current.playlist.copy(updatedAt = System.currentTimeMillis()))
    }
}

@Composable
fun NfcPlaylistsScreen(vm: KlangKisteViewModel, tracks: List<TrackWithAudio>, compact: Boolean = false) {
    val context = LocalContext.current
    val playlists by vm.nfcPlaylists.collectAsState()
    val candidates by vm.candidates.collectAsState()
    var createOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<NfcPlaylistWithItems?>(null) }
    var deleteTarget by remember { mutableStateOf<NfcPlaylistWithItems?>(null) }
    var addTarget by remember { mutableStateOf<NfcPlaylistWithItems?>(null) }
    var startTarget by remember { mutableStateOf<NfcPlaylistItemEntity?>(null) }
    var pending by remember { mutableStateOf<PendingImport?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val target = addTarget
        if (uris.isNotEmpty() && target != null) {
            pending = PendingImport(target.playlist.id, vm.tracks.value.map { it.track.id }.toSet())
            addTarget = null
            vm.scanSelectedFiles(uris)
        }
    }

    LaunchedEffect(pending?.playlistId, candidates.isNotEmpty()) {
        val current = pending ?: return@LaunchedEffect
        if (candidates.isNotEmpty()) {
            if (!current.sawPreview) pending = current.copy(sawPreview = true)
            return@LaunchedEffect
        }
        if (!current.sawPreview) return@LaunchedEffect
        var last = -1
        var stable = 0
        var waited = 0
        while (waited < 90) {
            delay(1500)
            waited += 2
            val newIds = vm.tracks.value.map { it.track.id }.filter { it !in current.baseIds }
            if (newIds.isNotEmpty() && newIds.size == last) stable += 1 else stable = 0
            last = newIds.size
            if (newIds.isNotEmpty() && stable >= 1) {
                addTracksInOrder(context, current.playlistId, newIds)
                vm.showMessage("${newIds.size} Titel importiert und zur Playlist hinzugefügt.")
                pending = null
                return@LaunchedEffect
            }
        }
        pending = null
    }

    Column(
        modifier = Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.fillMaxSize()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Eine Playlist spielt mehrere Hörbücher in fester Reihenfolge. Ein NFC-Tag kann sie starten.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { createOpen = true }) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Text("Neu")
            }
        }
        if (pending != null) {
            Text("Import läuft: neue Titel werden nach der Auswahl zur Playlist hinzugefügt.", style = MaterialTheme.typography.bodySmall)
        }
        if (playlists.isEmpty()) {
            Text("Noch keine Playlist vorhanden.")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = if (compact) Modifier.heightIn(max = 420.dp) else Modifier.fillMaxSize()) {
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
        PlaylistNameDialog(
            title = "Playlist erstellen",
            initialName = "",
            initialDescription = "",
            onDismiss = { createOpen = false }
        ) { name, description ->
            vm.createNfcPlaylist(name, description)
            createOpen = false
        }
    }
    renameTarget?.let { playlist ->
        PlaylistNameDialog(
            title = "Playlist bearbeiten",
            initialName = playlist.playlist.name,
            initialDescription = playlist.playlist.description,
            onDismiss = { renameTarget = null }
        ) { name, description ->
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
        var selected by remember { mutableStateOf(setOf<String>()) }
        val available = tracks
            .filter { it.audioParts.isNotEmpty() }
            .filter { track -> playlist.items.none { it.trackId == track.track.id } }
            .filter { it.track.title.contains(query, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { addTarget = null },
            title = { Text("Zur Playlist hinzufügen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("audio/*", "image/*", "application/json", "text/plain"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Neue Dateien importieren") }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text("Gespeicherte Inhalte suchen") }
                    )
                    if (available.isEmpty()) {
                        Text("Keine weiteren gespeicherten Titel verfügbar.", style = MaterialTheme.typography.bodySmall)
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        lazyItems(available, key = { it.track.id }) { track ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = track.track.id in selected,
                                    onCheckedChange = { checked ->
                                        selected = if (checked) selected + track.track.id else selected - track.track.id
                                    }
                                )
                                Text(track.track.title, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.addTracksToNfcPlaylist(playlist.playlist.id, selected)
                        addTarget = null
                    },
                    enabled = selected.isNotEmpty()
                ) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { addTarget = null }) { Text("Abbrechen") } }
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
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onPlay) { Text("Abspielen") }
                TextButton(onClick = onAdd) { Text("Hinzufügen") }
                TextButton(onClick = onAssignNfc) { Text("NFC") }
                TextButton(onClick = onRename) { Icon(Icons.Outlined.Edit, contentDescription = "Bearbeiten") }
                TextButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Löschen") }
            }
            playlistItems.forEachIndexed { index, item ->
                key(item.trackId) {
                    val track = tracks.firstOrNull { it.track.id == item.trackId }
                    var menu by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}.", modifier = Modifier.width(28.dp))
                        Text(
                            (track?.track?.title ?: "Nicht verfügbar") + if (item.startPositionMs > 0) " · ab ${item.startPositionMs / 60000L} min" else "",
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Box {
                            TextButton(onClick = { menu = true }) { Text("⋮") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Nach oben") }, enabled = index > 0, onClick = { menu = false; onMove(item, true) })
                                DropdownMenuItem(text = { Text("Nach unten") }, enabled = index < playlistItems.lastIndex, onClick = { menu = false; onMove(item, false) })
                                DropdownMenuItem(text = { Text("Startposition") }, onClick = { menu = false; onStart(item) })
                                DropdownMenuItem(text = { Text("Entfernen") }, onClick = { menu = false; onRemove(item) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCover(covers: List<String>) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF74B9FF))
    ) {
        when {
            covers.isEmpty() -> Unit
            covers.size == 1 -> CoverArt(covers[0], Modifier.fillMaxSize())
            else -> Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    CoverArt(covers[0], Modifier.weight(1f).fillMaxHeight())
                    covers.getOrNull(1)?.let { CoverArt(it, Modifier.weight(1f).fillMaxHeight()) }
                        ?: Spacer(Modifier.weight(1f))
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    covers.getOrNull(2)?.let { CoverArt(it, Modifier.weight(1f).fillMaxHeight()) }
                        ?: Spacer(Modifier.weight(1f))
                    covers.getOrNull(3)?.let { CoverArt(it, Modifier.weight(1f).fillMaxHeight()) }
                        ?: Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }
    AlertDialog(
        onDismissRequest = onDismiss,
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}

@Composable
fun AssignPlaylistDialog(
    count: Int,
    playlists: List<NfcPlaylistWithItems>,
    onDismiss: () -> Unit,
    onAssign: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playlist zuweisen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$count markierte Titel zu einer Playlist hinzufügen. Bereits enthaltene Titel werden übersprungen.")
                if (playlists.isEmpty()) Text("Noch keine Playlist vorhanden.")
                LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                    lazyItems(playlists, key = { it.playlist.id }) { playlist ->
                        TextButton(onClick = { onAssign(playlist.playlist.id) }) {
                            Text(playlist.playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}

@Composable
fun AddTrackToPlaylistDialog(
    trackId: String,
    playlists: List<NfcPlaylistWithItems>,
    tracks: List<TrackWithAudio>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    val track = tracks.firstOrNull { it.track.id == trackId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Zur Playlist hinzufügen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(track?.track?.title ?: "Titel")
                if (playlists.isEmpty()) Text("Noch keine Playlist vorhanden.")
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    lazyItems(playlists, key = { it.playlist.id }) { playlist ->
                        TextButton(onClick = { onAdd(playlist.playlist.id) }) {
                            Text(playlist.playlist.name)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
