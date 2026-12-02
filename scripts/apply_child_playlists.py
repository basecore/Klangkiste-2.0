#!/usr/bin/env python3
import pathlib, sys

root = pathlib.Path(__file__).resolve().parents[1]
ui = "app/src/main/java/de/basecore/klangkiste2/ui/"
apply_changes = "--apply" in sys.argv
files = {}
log = []

def load(rel):
    if rel not in files:
        p = root / rel
        if not p.exists():
            print("ABBRUCH: Datei fehlt: " + rel)
            sys.exit(1)
        files[rel] = p.read_text(encoding="utf-8")
    return files[rel]

def rep(rel, old, new, label):
    text = load(rel)
    n = text.count(old)
    if n != 1:
        print("ABBRUCH: '" + label + "' in " + rel + " " + str(n) + "-mal gefunden, erwartet 1.")
        sys.exit(1)
    files[rel] = text.replace(old, new, 1)
    log.append("OK: " + label)

def rep_between(rel, start, end, new, label):
    text = load(rel)
    if text.count(start) != 1 or text.count(end) != 1:
        print("ABBRUCH: Block '" + label + "' in " + rel + " nicht eindeutig.")
        sys.exit(1)
    i = text.index(start)
    j = text.index(end) + len(end)
    if j <= i:
        print("ABBRUCH: Block '" + label + "' hat falsche Reihenfolge.")
        sys.exit(1)
    files[rel] = text[:i] + new + text[j:]
    log.append("OK: " + label)

VM = "app/src/main/java/de/basecore/klangkiste2/KlangKisteViewModel.kt"
LIB = ui + "LibraryScreen.kt"
ADM = ui + "AdminScreen.kt"
NFC = ui + "NfcPlaylistsScreen.kt"

# ViewModel: Mehrfach-Hinzufuegen in einer Transaktionsreihenfolge
rep(VM, " fun setNfcPlaylistItemStart(item:NfcPlaylistItemEntity,startPositionMs:Long){\n",
r""" fun addTracksToNfcPlaylist(playlistId:String,trackIds:Collection<String>){
  viewModelScope.launch{
   val playlist=db.nfcPlaylistDao().get(playlistId)?:return@launch
   val wanted=trackIds.distinct()
   val existing=playlist.items.map{it.trackId}.toSet()
   var next=(playlist.items.maxOfOrNull{it.position}?:-1)+1
   val fresh=wanted.filter{it !in existing}.map{id->NfcPlaylistItemEntity(playlistId=playlistId,trackId=id,position=next++)}
   if(fresh.isEmpty()){_message.value="Alle gewählten Titel sind bereits in dieser Playlist.";return@launch}
   db.nfcPlaylistDao().insertItems(fresh)
   db.nfcPlaylistDao().upsert(playlist.playlist.copy(updatedAt=System.currentTimeMillis()))
   val skipped=wanted.size-fresh.size
   _message.value=if(skipped>0)"${fresh.size} Titel hinzugefügt, $skipped waren schon enthalten." else "${fresh.size} Titel zur Playlist hinzugefügt."
  }
 }
 fun setNfcPlaylistItemStart(item:NfcPlaylistItemEntity,startPositionMs:Long){
""", "ViewModel addTracksToNfcPlaylist")

# Kinderbibliothek
rep(LIB, "    var area by rememberSaveable { mutableStateOf<String?>(null) }\n",
r"""    var area by rememberSaveable { mutableStateOf<String?>(null) }
    var playlistId by rememberSaveable { mutableStateOf<String?>(null) }
    val playlists by vm.nfcPlaylists.collectAsState()
""", "Bibliothek Zustand")

rep(LIB, r"""    val selectedArea = areas.firstOrNull { it.equals(area, true) }
    BackHandler(enabled = childMode && selectedArea != null && info == null) { area = null }
""", r"""    val selectedArea = areas.firstOrNull { it.equals(area, true) }
    val selectedPlaylist = if (childMode) playlists.firstOrNull { it.playlist.id == playlistId } else null
    val selectedPlaylistTracks = selectedPlaylist?.let { pl ->
        pl.items.sortedBy { it.position }.mapNotNull { entry -> available.firstOrNull { it.track.id == entry.trackId } }
            .filter { it.audioParts.isNotEmpty() }
    }
    val playlistFolders = remember(playlists, available, childMode, selectedArea, selectedPlaylist, flatKidsLibrary) {
        if (!childMode || selectedArea != null || selectedPlaylist != null || flatKidsLibrary) emptyList<KidsArea>() else playlists.mapNotNull { pl ->
            val rows = pl.items.sortedBy { it.position }.mapNotNull { entry -> available.firstOrNull { it.track.id == entry.trackId } }
                .filter { it.audioParts.isNotEmpty() }
            if (rows.isEmpty()) null
            else KidsArea("playlist:" + pl.playlist.id, pl.playlist.name, rows.size, rows.mapNotNull { it.track.coverUri?.takeIf(String::isNotBlank) }.distinct().take(4))
        }.sortedBy { it.label.lowercase() }
    }
    BackHandler(enabled = childMode && (selectedArea != null || selectedPlaylist != null) && info == null) {
        if (selectedPlaylist != null) playlistId = null else area = null
    }
""", "Bibliothek Playlist-Berechnung")

rep(LIB, "    val recent = remember(visible, childMode, selectedArea) {\n        if (childMode && selectedArea == null) visible.filter",
        "    val recent = remember(visible, childMode, selectedArea, playlistId) {\n        if (childMode && selectedArea == null && playlistId == null) visible.filter", "Bibliothek zuletzt gehört")

rep(LIB, "    val showFolders = childMode && selectedArea == null && !flatKidsLibrary\n",
        "    val showFolders = childMode && selectedArea == null && !flatKidsLibrary && selectedPlaylist == null\n", "Bibliothek showFolders")

rep(LIB, r"""    val individualTracks = remember(visible, folders, areasById) {
        if (folders.isEmpty()) visible else visible.filter { areasById[it.track.id].isNullOrEmpty() }
    }
""", r"""    val individualTracks = remember(visible, folders, areasById, selectedPlaylistTracks) {
        if (selectedPlaylistTracks != null) selectedPlaylistTracks.filter { row -> visible.any { it.track.id == row.track.id } }
        else if (folders.isEmpty()) visible else visible.filter { areasById[it.track.id].isNullOrEmpty() }
    }
""", "Bibliothek individualTracks")

rep(LIB, "            if (childMode && areas.isNotEmpty()) {\n                if (selectedArea != null) TextButton(onClick = { area = null })",
r"""            if (childMode && selectedPlaylist != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { playlistId = null }) { Text("‹ Zurück zur Übersicht", color = Color.White) }
                    Button(onClick = { vm.playNfcPlaylist(selectedPlaylist); onBack?.invoke() },
                        colors = ButtonDefaults.buttonColors(containerColor = LibraryGreen, contentColor = LibraryNavy)) {
                        Text("Playlist abspielen", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (childMode && (areas.isNotEmpty() || playlistFolders.isNotEmpty())) {
                if (selectedArea != null) TextButton(onClick = { area = null })""", "Bibliothek Zurück-Zeile")

rep(LIB, "                    if (recent.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {\n",
r"""                    if (playlistFolders.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionLabel("Playlists") }
                        items(playlistFolders, key = { "playlist-tile:${it.key}" }) { folder ->
                            KidsAreaTile(folder, childPreferences.cover(folder.key)) { playlistId = folder.key.removePrefix("playlist:") }
                        }
                    }
                    if (recent.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
""", "Bibliothek Playlist-Kacheln")

rep(LIB, "SectionLabel(selectedArea ?: if (folders.isEmpty())",
        "SectionLabel(selectedArea ?: selectedPlaylist?.playlist?.name ?: if (folders.isEmpty())", "Bibliothek Überschrift")

rep(LIB, "} else key(selectedArea, flatKidsLibrary) {", "} else key(selectedArea, flatKidsLibrary, playlistId) {", "Bibliothek key")

# Elternbereich: Playlist zuweisen
rep(ADM, "    var areaDialog by remember { mutableStateOf(false) }\n",
        "    var areaDialog by remember { mutableStateOf(false) }\n    var playlistAssignDialog by remember { mutableStateOf(false) }\n", "Admin Zustand")

rep(ADM, 'Button(onClick = { areaDialog = true }, enabled = selectedIds.isNotEmpty()) { Text("Bereich zuweisen") }\n',
r"""Button(onClick = { areaDialog = true }, enabled = selectedIds.isNotEmpty()) { Text("Bereich zuweisen") }
                        Button(onClick = { playlistAssignDialog = true }, enabled = selectedIds.isNotEmpty()) { Text("Playlist zuweisen") }
""", "Admin Button Playlist zuweisen")

rep(ADM, "    playlistTarget?.let { trackId ->\n",
r"""    if (playlistAssignDialog) AssignPlaylistDialog(selectedIds.size, nfcPlaylists, { playlistAssignDialog = false }) { targetId ->
        vm.addTracksToNfcPlaylist(targetId, selectedIds)
        playlistAssignDialog = false
        finishSelection()
    }
    playlistTarget?.let { trackId ->
""", "Admin Dialog Playlist zuweisen")

# Playlist-Bildschirm
rep(NFC, "import androidx.compose.material3.Checkbox\n",
        "import androidx.compose.material3.Checkbox\nimport androidx.compose.material3.DropdownMenu\nimport androidx.compose.material3.DropdownMenuItem\n", "Imports Menü")
rep(NFC, "import androidx.compose.runtime.Composable\n",
        "import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.key\n", "Import key")
rep(NFC, "import androidx.compose.ui.text.font.FontWeight\n",
        "import androidx.compose.ui.text.font.FontWeight\nimport androidx.compose.ui.text.style.TextOverflow\n", "Import TextOverflow")

rep(NFC, "selected.forEach { vm.addTrackToNfcPlaylist(playlist.playlist.id, it) }",
        "vm.addTracksToNfcPlaylist(playlist.playlist.id, selected)", "Mehrfachauswahl in einem Schritt")

rep_between(NFC, "            playlistItems.forEachIndexed { index, item ->\n",
    '                    TextButton(onClick = { onRemove(item) }) { Text("X") }\n                }\n            }\n',
r"""            playlistItems.forEachIndexed { index, item ->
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
""", "Kompakte Titelzeilen")

rep(NFC, "@Composable\nfun AddTrackToPlaylistDialog(",
r"""@Composable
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
fun AddTrackToPlaylistDialog(""", "Dialog Playlist zuweisen")

for line in log:
    print(("VORSCHAU " if not apply_changes else "") + line)
if apply_changes:
    for rel, text in files.items():
        (root / rel).write_text(text, encoding="utf-8")
        print("GESCHRIEBEN: " + rel)
    print("Fertig.")
else:
    print("Vorschau erfolgreich. Zum Schreiben: python3 scripts/apply_child_playlists.py --apply")
