package app.retrowave.player.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.audio.controller.PlaybackUiState
import app.retrowave.player.audio.dsp.AbMode
import app.retrowave.player.audio.dsp.RepeatMode
import app.retrowave.player.audio.dsp.RetroPreset
import app.retrowave.player.audio.dsp.RetroPresets
import app.retrowave.player.audio.dsp.VisualizerSnapshot
import app.retrowave.player.data.db.TrackEntity
import app.retrowave.player.data.prefs.PlayerPreferences
import app.retrowave.player.ui.components.AbSwitch
import app.retrowave.player.ui.components.CassetteDeck
import app.retrowave.player.ui.components.LcdDisplay
import app.retrowave.player.ui.components.MiniVuBar
import app.retrowave.player.ui.components.RoomBackdrop
import app.retrowave.player.ui.components.RotaryKnob
import app.retrowave.player.ui.components.VinylSleeveCard
import app.retrowave.player.ui.components.formatDuration
import app.retrowave.player.ui.theme.LocalRetroPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingScreen(
    playback: PlaybackUiState,
    prefs: PlayerPreferences,
    currentTrack: TrackEntity?,
    recentlyPlayed: List<TrackEntity>,
    favorites: List<TrackEntity>,
    allPresets: List<RetroPreset>,
    visSnapshot: VisualizerSnapshot,
    mediaVolumeFraction: Float,
    reducedMotion: Boolean,
    roomAnimationsActive: Boolean,
    onVolumeChange: (Float) -> Unit,
    onPlayTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectPreset: (RetroPreset) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onAtmosphereNoiseChange: (Float) -> Unit,
    onSelectAb: (AbMode) -> Unit,
    onToggleBypass: () -> Unit,
    onOpenStudio: () -> Unit,
    onScanLibrary: () -> Unit,
    onImportFiles: () -> Unit,
    hasTracks: Boolean
) {
    val palette = LocalRetroPalette.current
    val haptics = LocalHapticFeedback.current
    val dsp = prefs.dsp
    val activePreset = RetroPresets.findById(dsp.activePresetId, allPresets.filter { it.isCustom })
        ?: RetroPresets.defaultPreset
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val retroEngaged = dsp.masterEnabled && dsp.abMode == AbMode.B && dsp.retroIntensity > 0f
    val remainingMs = (playback.durationMs - playback.positionMs).coerceAtLeast(0L)

    fun hapticClick() {
        if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    @Composable
    fun GreetingHeader() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "YOUR LISTENING ROOM",
                    color = palette.accent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = "Sit back. Relax. Let the music play.",
                    color = palette.textMuted,
                    fontSize = 12.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.panel.copy(alpha = 0.85f))
                    .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = prefs.roomAtmosphere.displayName.uppercase(),
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    @Composable
    fun DeckCenterpiece() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Central vintage cassette deck (visual centerpiece)
            CassetteDeck(
                title = currentTrack?.title ?: if (hasTracks) "Ready to Play" else "No Tape Loaded",
                artist = currentTrack?.artist ?: if (hasTracks) "Select a record below" else "Scan music or import files",
                albumArtUri = currentTrack?.albumArtUri,
                formatBadge = currentTrack?.format ?: "STBY",
                isPlaying = playback.isPlaying,
                progress = progress,
                presetLabel = activePreset.shortName,
                intensityPercent = dsp.retroIntensity.roundToInt(),
                abActive = retroEngaged,
                reducedMotion = reducedMotion
            )

            // Large Now Playing Card with Physical Record Sleeve
            if (currentTrack != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.panel.copy(alpha = 0.90f))
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VinylSleeveCard(
                        title = "",
                        artist = "",
                        artUri = currentTrack.albumArtUri,
                        isPlaying = playback.isPlaying,
                        isActive = true,
                        animationsEnabled = roomAnimationsActive && !reducedMotion,
                        sleeveSize = 68.dp,
                        onClick = {},
                        modifier = Modifier.width(84.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NOW PLAYING",
                            color = palette.accent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = currentTrack.title,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (playback.isPlaying && !reducedMotion) {
                                Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                            } else Modifier
                        )
                        Text(
                            text = "${currentTrack.artist} · ${currentTrack.album}",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { hapticClick(); onToggleFavorite() }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (currentTrack.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (currentTrack.isFavorite) palette.accent else palette.textMuted
                        )
                    }
                }
            }

            LcdDisplay(
                topLeft = if (playback.isPlaying) "PLAY ►" else if (playback.isBuffering) "LOAD…" else "STOP ■",
                topRight = buildString {
                    if (playback.sleepTimerMinutesLeft > 0) append("SLP ${playback.sleepTimerMinutesLeft}M · ")
                    append("${"%.2f".format(playback.playbackSpeed)}x")
                },
                centerCounter = "${formatDuration(playback.positionMs)}  /  ${formatDuration(playback.durationMs)}",
                bottomStatus = currentTrack?.let {
                    "${activePreset.shortName.uppercase()} · ATMOS ${dsp.params.analogAtmosphere.roundToInt()}% · -${formatDuration(remainingMs)}"
                } ?: "EMPTY LIBRARY · SCAN OR IMPORT BELOW"
            )

            MiniVuBar(
                leftLevel = if (playback.isPlaying) visSnapshot.leftRms else 0f,
                rightLevel = if (playback.isPlaying) visSnapshot.rightRms else 0f
            )
        }
    }

    @Composable
    fun TransportAndVolume() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!hasTracks) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onScanLibrary,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF1A140D))
                    ) {
                        Text("Scan Music", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onImportFiles,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Import", fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.panel.copy(alpha = 0.90f))
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("SEEK", color = palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${formatDuration(playback.positionMs)} / ${formatDuration(playback.durationMs)}",
                            color = palette.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = progress,
                        onValueChange = { frac ->
                            if (playback.durationMs > 0L) onSeek((frac * playback.durationMs).toLong())
                        },
                        enabled = playback.durationMs > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.border
                        )
                    )
                }

                Box(modifier = Modifier.size(width = 1.dp, height = 62.dp).background(palette.border))

                RotaryKnob(
                    label = "VOL",
                    valueText = "${(mediaVolumeFraction * 100).roundToInt()}%",
                    value = mediaVolumeFraction * 100f,
                    valueRange = 0f..100f,
                    onValueChange = { pct -> onVolumeChange(pct / 100f) },
                    defaultValue = 70f,
                    size = 54.dp,
                    hapticsEnabled = prefs.hapticsEnabled
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.panel.copy(alpha = 0.92f))
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { hapticClick(); onToggleShuffle() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = if (prefs.shuffle) palette.accent else palette.textMuted)
                }
                IconButton(onClick = { hapticClick(); onPrev() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(30.dp))
                }
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent)
                        .clickable { hapticClick(); onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                        tint = Color(0xFF1A140D),
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(onClick = { hapticClick(); onStop() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop", tint = palette.textPrimary, modifier = Modifier.size(26.dp))
                }
                IconButton(onClick = { hapticClick(); onNext() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = { hapticClick(); onToggleRepeat() }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (prefs.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (prefs.repeatMode != RepeatMode.OFF) palette.accent else palette.textMuted
                    )
                }
            }
        }
    }

    @Composable
    fun RetroAtmosphereStrip() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel.copy(alpha = 0.90f))
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ANALOG SOUND PROFILE",
                        color = palette.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (retroEngaged) "${activePreset.name} · ${dsp.retroIntensity.roundToInt()}%" else "Bypassed (Original Clean)",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AbSwitch(
                    abMode = dsp.abMode,
                    masterEnabled = dsp.masterEnabled,
                    onSelect = { hapticClick(); onSelectAb(it) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                allPresets.forEach { preset ->
                    val active = dsp.activePresetId == preset.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) palette.panelElevated else palette.chassis)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) palette.accent else palette.border,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { hapticClick(); onSelectPreset(preset) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${preset.code} · ${preset.shortName}",
                            color = if (active) palette.accent else palette.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Quick Retro Intensity & Analog Atmosphere sliders
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RETRO", color = palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.width(42.dp))
                Slider(
                    value = dsp.retroIntensity,
                    onValueChange = onIntensityChange,
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent, inactiveTrackColor = palette.border)
                )
                Text("${dsp.retroIntensity.roundToInt()}%", color = palette.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ATMOS", color = palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.width(42.dp))
                Slider(
                    value = dsp.params.analogAtmosphere,
                    onValueChange = onAtmosphereNoiseChange,
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    enabled = dsp.params.masterNoiseEnabled,
                    colors = SliderDefaults.colors(thumbColor = palette.accentSecondary, activeTrackColor = palette.accentSecondary, inactiveTrackColor = palette.border)
                )
                Text("${dsp.params.analogAtmosphere.roundToInt()}%", color = palette.accentSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { hapticClick(); onToggleBypass() }, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(40.dp)) {
                    Text(
                        text = if (dsp.masterEnabled) "Effects: ON" else "Effects: OFF",
                        color = if (dsp.masterEnabled) palette.accentSecondary else palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = { hapticClick(); onOpenStudio() },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(40.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.panelElevated, contentColor = palette.textPrimary)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Sound Studio", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    @Composable
    fun VinylShelfSection(label: String, items: List<TrackEntity>) {
        if (items.isEmpty()) return
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = label.uppercase(),
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.take(10).forEach { tr ->
                    VinylSleeveCard(
                        title = tr.title,
                        artist = tr.artist,
                        artUri = tr.albumArtUri,
                        isPlaying = playback.isPlaying && tr.id == playback.currentTrackId,
                        isActive = tr.id == playback.currentTrackId,
                        animationsEnabled = roomAnimationsActive && !reducedMotion,
                        sleeveSize = 96.dp,
                        onClick = { hapticClick(); onPlayTrack(tr, items) }
                    )
                }
            }
        }
    }

    RoomBackdrop(
        atmosphere = prefs.roomAtmosphere,
        animationsEnabled = roomAnimationsActive && !reducedMotion
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GreetingHeader()
                        DeckCenterpiece()
                        VinylShelfSection("Recently Played Records", recentlyPlayed)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TransportAndVolume()
                        RetroAtmosphereStrip()
                        VinylShelfSection("Favorite Albums", favorites)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GreetingHeader()
                    DeckCenterpiece()
                    TransportAndVolume()
                    RetroAtmosphereStrip()
                    VinylShelfSection("Recently Played Records", recentlyPlayed)
                    VinylShelfSection("Favorite Albums", favorites)
                }
            }
        }
    }
}
