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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.audio.dsp.LibrarySort
import app.retrowave.player.data.db.PlaylistEntity
import app.retrowave.player.data.db.TrackEntity
import app.retrowave.player.ui.components.CassetteArtwork
import app.retrowave.player.ui.components.SectionHeader
import app.retrowave.player.ui.components.formatDuration
import app.retrowave.player.ui.theme.LocalRetroPalette

private enum class LibraryBrowseTab(val label: String) {
    TRACKS("Tracks"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    RECENT("Recent"),
    FAVORITES("Favs")
}

private data class LibraryGroup(
    val title: String,
    val subtitle: String,
    val artUri: String?,
    val tracks: List<TrackEntity>
)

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
    var browseTab by remember { mutableStateOf(LibraryBrowseTab.TRACKS) }
    var sort by remember { mutableStateOf(LibrarySort.RECENT) }
    var drillGroupTitle by remember { mutableStateOf<String?>(null) }

    val matchingTracks = remember(tracks, query, sort) {
        val base = tracks.filter { t ->
            query.isBlank() ||
                t.title.contains(query, ignoreCase = true) ||
                t.artist.contains(query, ignoreCase = true) ||
                t.album.contains(query, ignoreCase = true) ||
                t.folderName.contains(query, ignoreCase = true)
        }
        when (sort) {
            LibrarySort.RECENT -> base.sortedByDescending { it.addedAt }
            LibrarySort.TITLE -> base.sortedBy { it.title.lowercase() }
            LibrarySort.ARTIST -> base.sortedBy { it.artist.lowercase() }
            LibrarySort.DURATION -> base.sortedByDescending { it.durationMs }
        }
    }

    val activeGroups: List<LibraryGroup> = remember(matchingTracks, browseTab) {
        when (browseTab) {
            LibraryBrowseTab.ALBUMS -> matchingTracks
                .groupBy { it.album }
                .map { (album, list) ->
                    LibraryGroup(
                        title = album,
                        subtitle = "${list.first().artist} · ${list.size} track(s)",
                        artUri = list.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                        tracks = list
                    )
                }.sortedBy { it.title.lowercase() }

            LibraryBrowseTab.ARTISTS -> matchingTracks
                .groupBy { it.artist }
                .map { (artist, list) ->
                    val albumCount = list.map { it.album }.distinct().size
                    LibraryGroup(
                        title = artist,
                        subtitle = "$albumCount album(s) · ${list.size} track(s)",
                        artUri = list.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                        tracks = list
                    )
                }.sortedBy { it.title.lowercase() }

            LibraryBrowseTab.FOLDERS -> matchingTracks
                .groupBy { it.folderName }
                .map { (folder, list) ->
                    LibraryGroup(
                        title = folder,
                        subtitle = "${list.size} audio file(s)",
                        artUri = null,
                        tracks = list
                    )
                }.sortedBy { it.title.lowercase() }

            else -> emptyList()
        }
    }

    val displayedTracks: List<TrackEntity> = remember(browseTab, matchingTracks, recentlyPlayed, drillGroupTitle, activeGroups) {
        if (drillGroupTitle != null) {
            activeGroups.firstOrNull { it.title == drillGroupTitle }?.tracks ?: emptyList()
        } else {
            when (browseTab) {
                LibraryBrowseTab.TRACKS -> matchingTracks
                LibraryBrowseTab.RECENT -> {
                    if (recentlyPlayed.isNotEmpty()) recentlyPlayed
                    else matchingTracks.sortedByDescending { it.addedAt }.take(20)
                }
                LibraryBrowseTab.FAVORITES -> matchingTracks.filter { it.isFavorite }
                else -> emptyList()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (drillGroupTitle != null) {
                IconButton(onClick = { drillGroupTitle = null }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.accent)
                }
            }
            SectionHeader(
                title = drillGroupTitle ?: "Music Library",
                subtitle = if (drillGroupTitle != null) "${displayedTracks.size} track(s)" else "${tracks.size} local track(s)",
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onScanDeviceMusic, enabled = !isScanning, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = "Scan MediaStore", tint = palette.accent)
            }
            IconButton(onClick = onImportSafFiles, enabled = !isScanning, modifier = Modifier.size(48.dp)) {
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panel)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CassetteArtwork(artUri = null, contentDescription = "Empty rack", modifier = Modifier.size(64.dp))
                Text(
                    text = "Your cassette rack is empty",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Scan your device music library via MediaStore or import MP3, FLAC, WAV, M4A, and OGG files directly.",
                    color = palette.textMuted,
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onScanDeviceMusic,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF1A140D)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Scan Music", fontWeight = FontWeight.Bold)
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
            placeholder = { Text("Search tracks, albums, artists, folders…", color = palette.textMuted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textMuted) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Browse tabs (Tracks, Albums, Artists, Folders, Recent, Favorites)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LibraryBrowseTab.entries.forEach { tab ->
                FilterChipButton(
                    label = tab.label.uppercase(),
                    selected = browseTab == tab && drillGroupTitle == null,
                    onClick = { browseTab = tab; drillGroupTitle = null }
                )
            }
        }

        // Sort strip for flat track lists
        if (browseTab == LibraryBrowseTab.TRACKS || drillGroupTitle != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SORT:", color = palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                LibrarySort.entries.forEach { option ->
                    FilterChipButton(
                        label = option.name,
                        selected = sort == option,
                        onClick = { sort = option }
                    )
                }
            }
        }

        val showGroups = drillGroupTitle == null &&
            (browseTab == LibraryBrowseTab.ALBUMS || browseTab == LibraryBrowseTab.ARTISTS || browseTab == LibraryBrowseTab.FOLDERS)

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showGroups) {
                if (activeGroups.isEmpty()) {
                    item { EmptyFilterNotice("No matching groups found.") }
                } else {
                    items(activeGroups, key = { "${browseTab.name}_${it.title}" }) { group ->
                        val fallbackIcon = when (browseTab) {
                            LibraryBrowseTab.ALBUMS -> Icons.Default.Album
                            LibraryBrowseTab.ARTISTS -> Icons.Default.Person
                            else -> Icons.Default.Folder
                        }
                        GroupRow(
                            group = group,
                            icon = fallbackIcon,
                            useArtwork = browseTab == LibraryBrowseTab.ALBUMS || browseTab == LibraryBrowseTab.ARTISTS,
                            onClick = { drillGroupTitle = group.title }
                        )
                    }
                }
            } else {
                if (displayedTracks.isEmpty()) {
                    item {
                        EmptyFilterNotice(
                            when (browseTab) {
                                LibraryBrowseTab.FAVORITES -> "No favorite tracks yet. Tap the heart icon on any song."
                                else -> "No matching tracks found."
                            }
                        )
                    }
                } else {
                    items(displayedTracks, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            isActive = track.id == currentTrackId,
                            playlists = playlists,
                            onClick = { onPlayTrack(track, displayedTracks) },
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
    }
}

@Composable
private fun EmptyFilterNotice(message: String) {
    val palette = LocalRetroPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.panel)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, color = palette.textMuted, fontSize = 13.sp)
    }
}

@Composable
private fun FilterChipButton(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalRetroPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) palette.accent else palette.panel)
            .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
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
private fun GroupRow(
    group: LibraryGroup,
    icon: ImageVector,
    useArtwork: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalRetroPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.panel)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (useArtwork) {
            CassetteArtwork(
                artUri = group.artUri,
                contentDescription = group.title,
                modifier = Modifier.size(44.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.chassis)
                    .border(1.dp, palette.border, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.title,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = group.subtitle,
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Default.MusicNote, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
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
            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Consistent RETRO.WAVE cassette fallback whenever artwork is absent/invalid
        CassetteArtwork(
            artUri = track.albumArtUri,
            contentDescription = track.album,
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isActive) palette.accent else palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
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
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (track.isFavorite) palette.accent else palette.textMuted,
                modifier = Modifier.size(19.dp)
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "More options", tint = palette.textMuted)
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
