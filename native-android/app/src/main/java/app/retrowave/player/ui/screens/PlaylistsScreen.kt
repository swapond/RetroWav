package app.retrowave.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.data.db.PlaylistEntity
import app.retrowave.player.data.db.PlaylistTrackCrossRef
import app.retrowave.player.data.db.TrackEntity
import app.retrowave.player.ui.components.CassetteArtwork
import app.retrowave.player.ui.components.SectionHeader
import app.retrowave.player.ui.theme.LocalRetroPalette

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    crossRefs: List<PlaylistTrackCrossRef>,
    allTracks: List<TrackEntity>,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveTrack: (playlistId: String, trackId: String) -> Unit,
    onAddTrack: (playlistId: String, trackId: String) -> Unit,
    onPlayTrack: (TrackEntity, List<TrackEntity>) -> Unit
) {
    val palette = LocalRetroPalette.current
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var showAddTracksFor by remember { mutableStateOf<PlaylistEntity?>(null) }

    val trackMap = remember(allTracks) { allTracks.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = "Playlists",
                subtitle = "${playlists.size} mixtape(s)",
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { showCreate = true },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF1A140D)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(42.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("New Tape", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        if (playlists.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panel)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.QueueMusic, contentDescription = null, tint = palette.accent, modifier = Modifier.size(36.dp))
                Text("No mixtapes created yet", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Text(
                    "Build custom Side A / Side B playlists from your scanned library.",
                    color = palette.textMuted,
                    fontSize = 12.sp
                )
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(playlists, key = { it.id }) { pl ->
                val plTracks = crossRefs
                    .filter { it.playlistId == pl.id }
                    .sortedBy { it.position }
                    .mapNotNull { trackMap[it.trackId] }
                val expanded = selectedPlaylistId == pl.id

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.panel)
                        .border(1.dp, if (expanded) palette.accent else palette.border, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPlaylistId = if (expanded) null else pl.id },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CassetteArtwork(
                            artUri = plTracks.firstOrNull()?.albumArtUri,
                            contentDescription = pl.name,
                            cornerRadius = 5.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${plTracks.size} track(s)",
                                color = palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                        if (plTracks.isNotEmpty()) {
                            IconButton(onClick = { onPlayTrack(plTracks.first(), plTracks) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play playlist", tint = palette.accent)
                            }
                        }
                        IconButton(onClick = { renameTarget = pl }) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = palette.danger, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (expanded) {
                        TextButton(onClick = { showAddTracksFor = pl }) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Add tracks from library", color = palette.accent, fontSize = 12.sp)
                        }
                        plTracks.forEach { tr ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.chassis)
                                    .clickable { onPlayTrack(tr, plTracks) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CassetteArtwork(
                                    artUri = tr.albumArtUri,
                                    contentDescription = tr.title,
                                    cornerRadius = 4.dp,
                                    modifier = Modifier.size(34.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tr.title, color = palette.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tr.artist, color = palette.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onRemoveTrack(pl.id, tr.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        TextInputDialog(
            title = "New Mixtape",
            initialValue = "",
            placeholder = "Late Night CrO2",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreate = false
            }
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "Rename Mixtape",
            initialValue = target.name,
            placeholder = "Playlist name",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                onRenamePlaylist(target.id, name)
                renameTarget = null
            }
        )
    }

    showAddTracksFor?.let { target ->
        val existingIds = crossRefs.filter { it.playlistId == target.id }.map { it.trackId }.toSet()
        val available = allTracks.filter { it.id !in existingIds }
        AlertDialog(
            onDismissRequest = { showAddTracksFor = null },
            title = { Text("Add to ${target.name}") },
            text = {
                if (available.isEmpty()) {
                    Text("All library tracks are already in this playlist.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(available, key = { it.id }) { t ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAddTrack(target.id, t.id) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(t.artist, fontSize = 11.sp, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.Default.Add, contentDescription = "Add", tint = palette.accent)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddTracksFor = null }) { Text("Done") } }
        )
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
