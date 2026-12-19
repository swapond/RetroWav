package app.retrowave.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.audio.dsp.LibrarySort
import app.retrowave.player.data.db.PlaylistEntity
import app.retrowave.player.data.db.TrackEntity
import app.retrowave.player.ui.components.SectionHeader
import app.retrowave.player.ui.components.formatDuration
import app.retrowave.player.ui.theme.LocalRetroPalette
import coil.compose.AsyncImage

@Composable
fun LibraryScreen(
    tracks: List<TrackEntity>,
    recentlyPlayed: List<TrackEntity>,
    playlists: List<PlaylistEntity>,
    currentTrackId: String?,
    isScanning: Boolean,
    onPlayTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylist: (playlistId: String, trackId: String) -> Unit,
    onDeleteTrack: (TrackEntity) -> Unit,
    onScanDeviceMusic: () -> Unit,
    onImportSafFiles: () -> Unit
) {
    val palette = LocalRetroPalette.current
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(LibrarySort.RECENT) }

    val filtered = remember(tracks, query, favoritesOnly, sort) {
        val base = tracks.filter { t ->
            val matchFav = !favoritesOnly || t.isFavorite
            val matchQuery = query.isBlank() ||
                t.title.contains(query, ignoreCase = true) ||
                t.artist.contains(query, ignoreCase = true) ||
                t.album.contains(query, ignoreCase = true)
            matchFav && matchQuery
        }
        when (sort) {
            LibrarySort.RECENT -> base.sortedByDescending { it.addedAt }
            LibrarySort.TITLE -> base.sortedBy { it.title.lowercase() }
            LibrarySort.ARTIST -> base.sortedBy { it.artist.lowercase() }
        }
    }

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
                title = "Music Library",
                subtitle = "${tracks.size} local track(s)",
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onScanDeviceMusic, enabled = !isScanning) {
                Icon(Icons.Default.Refresh, contentDescription = "Scan MediaStore", tint = palette.accent)
            }
            IconButton(onClick = onImportSafFiles, enabled = !isScanning) {
                Icon(Icons.Default.FolderOpen, contentDescription = "Import audio files", tint = palette.textPrimary)
            }
        }

        if (isScanning) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = palette.accent,
                trackColor = palette.panel
            )
        }

        if (tracks.isEmpty()) {
            // Empty state per confirmed user choice (start empty + MediaStore / SAF)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panel)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = palette.accent, modifier = Modifier.size(40.dp))
                Text(
                    text = "Your cassette rack is empty",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Scan your device music library using MediaStore or import MP3, FLAC, WAV, M4A, and OGG files via Android's file picker.",
                    color = palette.textMuted,
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onScanDeviceMusic,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF1A140D)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Scan Device Music", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onImportSafFiles,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Import Files", color = palette.textPrimary)
                    }
                }
            }
            return@Column
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search title, artist, album…", color = palette.textMuted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textMuted) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Filter & Sort row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterTab("ALL (${tracks.size})", !favoritesOnly) { favoritesOnly = false }
            FilterTab("FAVORITES", favoritesOnly) { favoritesOnly = true }
            Spacer(Modifier.width(6.dp))
            LibrarySort.entries.forEach { option ->
                FilterTab(option.name, sort == option) { sort = option }
            }
        }

        if (recentlyPlayed.isNotEmpty() && query.isBlank() && !favoritesOnly) {
            Text(
                text = "RECENTLY PLAYED",
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                recentlyPlayed.take(8).forEach { track ->
                    Column(
                        modifier = Modifier
                            .width(136.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.panel)
                            .border(1.dp, if (track.id == currentTrackId) palette.accent else palette.border, RoundedCornerShape(8.dp))
                            .clickable { onPlayTrack(track, recentlyPlayed) }
                            .padding(8.dp)
                    ) {
                        Text(
                            text = track.title,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered, key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    isActive = track.id == currentTrackId,
                    playlists = playlists,
                    onClick = { onPlayTrack(track, filtered) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { plId -> onAddToPlaylist(plId, track.id) },
                    onDelete = { onDeleteTrack(track) }
                )
            }
        }
    }
}

@Composable
private fun FilterTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalRetroPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) palette.accent else palette.panel)
            .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF1A140D) else palette.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TrackRow(
    track: TrackEntity,
    isActive: Boolean,
    playlists: List<PlaylistEntity>,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalRetroPalette.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) palette.panelElevated else palette.panel)
            .border(1.dp, if (isActive) palette.accent else palette.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(palette.chassis),
            contentAlignment = Alignment.Center
        ) {
            if (track.albumArtUri != null) {
                AsyncImage(
                    model = track.albumArtUri,
                    contentDescription = track.album,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isActive) palette.accent else palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} · ${track.format} · ${formatDuration(track.durationMs)}",
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(42.dp)) {
            Icon(
                imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (track.isFavorite) palette.accent else palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(42.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "More", tint = palette.textMuted)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Play Next") }, onClick = { menuOpen = false; onPlayNext() })
                DropdownMenuItem(text = { Text("Add to Queue") }, onClick = { menuOpen = false; onAddToQueue() })
                playlists.forEach { pl ->
                    DropdownMenuItem(
                        text = { Text("+ Playlist: ${pl.name}") },
                        onClick = { menuOpen = false; onAddToPlaylist(pl.id) }
                    )
                }
                DropdownMenuItem(text = { Text("Remove from Library") }, onClick = { menuOpen = false; onDelete() })
            }
        }
    }
}
