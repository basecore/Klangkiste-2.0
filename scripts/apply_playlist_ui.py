#!/usr/bin/env python3
import pathlib, sys

root = pathlib.Path(__file__).resolve().parents[1]
apply_changes = "--apply" in sys.argv

edits = [
(
"app/src/main/java/de/basecore/klangkiste2/ui/AdminScreen.kt",
"    val nfcCounts by vm.nfcCounts.collectAsState()\n",
"    val nfcCounts by vm.nfcCounts.collectAsState()\n    val nfcPlaylists by vm.nfcPlaylists.collectAsState()\n    var playlistTarget by remember { mutableStateOf<String?>(null) }\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/AdminScreen.kt",
'                AdminSection("Datenbank und Backup", section == "backup", { section = if (section == "backup") "" else "backup" }) {\n',
'                AdminSection("Playlists", section == "playlists", { section = if (section == "playlists") "" else "playlists" }) {\n                    NfcPlaylistsScreen(viewModel, tracks, compact = true)\n                }\n                AdminSection("Datenbank und Backup", section == "backup", { section = if (section == "backup") "" else "backup" }) {\n'
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/AdminScreen.kt",
'                        val areas = track.libraryAreas()\n                        if (areas.isNotEmpty()) Text(areas.joinToString(" · "), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)\n',
'                        val areas = track.libraryAreas()\n                        if (areas.isNotEmpty()) Text(areas.joinToString(" · "), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)\n                        val playlistNames = nfcPlaylists.filter { playlist -> playlist.items.any { it.trackId == track.id } }.map { it.playlist.name }\n                        if (playlistNames.isNotEmpty()) Text("Playlists: ${playlistNames.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)\n'
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/AdminScreen.kt",
'                            DropdownMenuItem(text = { Text("NFC-Tag zuordnen") }, onClick = { menu = false; vm.beginNfcPairing(track.id) })\n',
'                            DropdownMenuItem(text = { Text("NFC-Tag zuordnen") }, onClick = { menu = false; vm.beginNfcPairing(track.id) })\n                            DropdownMenuItem(text = { Text("Zur Playlist hinzufügen") }, onClick = { menu = false; playlistTarget = track.id })\n'
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/AdminScreen.kt",
'    if (clear) DeleteConfirmation("Datenbank leeren?", "Tracks, NFC-Zuordnungen und Verlauf werden gelöscht.", { clear = false }) { vm.clearAll(); clear = false }\n',
'    playlistTarget?.let { trackId ->\n        AddTrackToPlaylistDialog(\n            trackId = trackId,\n            playlists = nfcPlaylists,\n            tracks = tracks,\n            onDismiss = { playlistTarget = null }\n        ) { playlistId ->\n            vm.addTrackToNfcPlaylist(playlistId, trackId)\n            playlistTarget = null\n        }\n    }\n    if (clear) DeleteConfirmation("Datenbank leeren?", "Tracks, NFC-Zuordnungen und Verlauf werden gelöscht.", { clear = false }) { vm.clearAll(); clear = false }\n'
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/NfcPlaylistsScreen.kt",
"import androidx.compose.material3.CardDefaults\n",
"import androidx.compose.material3.CardDefaults\nimport androidx.compose.material3.Checkbox\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/NfcPlaylistsScreen.kt",
"fun NfcPlaylistsScreen(vm: KlangKisteViewModel, tracks: List<TrackWithAudio>) {\n",
"fun NfcPlaylistsScreen(vm: KlangKisteViewModel, tracks: List<TrackWithAudio>, compact: Boolean = false) {\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/NfcPlaylistsScreen.kt",
"    Column(\n        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),\n",
"    Column(\n        modifier = Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.fillMaxSize()).padding(horizontal = 16.dp, vertical = 8.dp),\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/NfcPlaylistsScreen.kt",
"        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {\n",
"        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = if (compact) Modifier.heightIn(max = 420.dp) else Modifier.fillMaxSize()) {\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/NfcPlaylistsScreen.kt",
"        var query by remember { mutableStateOf(\"\") }\n",
"        var query by remember { mutableStateOf(\"\") }\n        var selected by remember { mutableStateOf(setOf<String>()) }\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/NfcPlaylistsScreen.kt",
"                        lazyItems(available, key = { it.track.id }) { track ->\n                            TextButton(onClick = {\n                                vm.addTrackToNfcPlaylist(playlist.playlist.id, track.track.id)\n                                addTarget = null\n                            }) {\n                                Text(track.track.title)\n                            }\n                        }\n",
"                        lazyItems(available, key = { it.track.id }) { track ->\n                            Row(verticalAlignment = Alignment.CenterVertically) {\n                                Checkbox(\n                                    checked = track.track.id in selected,\n                                    onCheckedChange = { checked ->\n                                        selected = if (checked) selected + track.track.id else selected - track.track.id\n                                    }\n                                )\n                                Text(track.track.title, modifier = Modifier.weight(1f))\n                            }\n                        }\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/NfcPlaylistsScreen.kt",
"            confirmButton = {},\n            dismissButton = { TextButton(onClick = { addTarget = null }) { Text(\"Abbrechen\") } }\n",
"            confirmButton = {\n                Button(\n                    onClick = {\n                        selected.forEach { vm.addTrackToNfcPlaylist(playlist.playlist.id, it) }\n                        addTarget = null\n                    },\n                    enabled = selected.isNotEmpty()\n                ) { Text(\"Übernehmen\") }\n            },\n            dismissButton = { TextButton(onClick = { addTarget = null }) { Text(\"Abbrechen\") } }\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/NfcPlaylistsScreen.kt",
"        dismissButton = { TextButton(onClick = onDismiss) { Text(\"Abbrechen\") } }\n    )\n}\n",
"        dismissButton = { TextButton(onClick = onDismiss) { Text(\"Abbrechen\") } }\n    )\n}\n\n@Composable\nfun AddTrackToPlaylistDialog(\n    trackId: String,\n    playlists: List<NfcPlaylistWithItems>,\n    tracks: List<TrackWithAudio>,\n    onDismiss: () -> Unit,\n    onAdd: (String) -> Unit\n) {\n    val track = tracks.firstOrNull { it.track.id == trackId }\n    AlertDialog(\n        onDismissRequest = onDismiss,\n        title = { Text(\"Zur Playlist hinzufügen\") },\n        text = {\n            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {\n                Text(track?.track?.title ?: "Titel")\n                if (playlists.isEmpty()) Text(\"Noch keine Playlist vorhanden.\")\n                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {\n                    lazyItems(playlists, key = { it.playlist.id }) { playlist ->\n                        TextButton(onClick = { onAdd(playlist.playlist.id) }) {\n                            Text(playlist.playlist.name)\n                        }\n                    }\n                }\n            }\n        },\n        confirmButton = {},\n        dismissButton = { TextButton(onClick = onDismiss) { Text(\"Abbrechen\") } }\n    )\n}\n"
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/KlangKisteApp.kt",
"    var playlistsOpen by rememberSaveable { mutableStateOf(false) }\n",
""
),
(
"app/src/main/java/de/basecore/klangkiste2/ui/KlangKisteApp.kt",
"                                ParentPage.ADMIN -> Column(Modifier.fillMaxSize()) {\n                                    Card(\n                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),\n                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF42494C), contentColor = Color.White)\n                                    ) {\n                                        TextButton(onClick = { playlistsOpen = !playlistsOpen }, modifier = Modifier.fillMaxWidth()) {\n                                            Text((if (playlistsOpen) "▾  " else "▸  ") + "Playlists")\n                                        }\n                                    }\n                                    if (playlistsOpen) {\n                                        Box(Modifier.weight(1f).fillMaxWidth()) { NfcPlaylistsScreen(viewModel, tracks) }\n                                    }\n                                    Box(Modifier.weight(1f).fillMaxWidth()) { AdminScreen(viewModel, tracks, onPinApp) }\n                                }\n",
"                                ParentPage.ADMIN -> Box(Modifier.fillMaxSize()) {\n                                    AdminScreen(viewModel, tracks, onPinApp)\n                                }\n"
)
]

for rel, old, new in edits:
    path = root / rel
    if not path.exists():
        print(f"ABBRUCH: Datei fehlt: {rel}")
        sys.exit(1)
    text = path.read_text(encoding="utf-8")
    count = text.count(old)
    if count != 1:
        print(f"ABBRUCH: Muster in {rel} {count}-mal gefunden, erwartet 1:\n{old[:300]}")
        sys.exit(1)
    if apply_changes:
        path.write_text(text.replace(old, new, 1), encoding="utf-8")
        print(f"GEÄNDERT: {rel}")
    else:
        print(f"VORSCHAU OK: {rel}")

if apply_changes:
    print("Alle Änderungen wurden geschrieben.")
else:
    print("Vorschau erfolgreich. Zum Schreiben: python3 scripts/apply_playlist_ui.py --apply")
