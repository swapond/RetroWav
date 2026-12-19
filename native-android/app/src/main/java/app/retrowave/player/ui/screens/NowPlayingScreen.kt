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
import app.retrowave.player.ui.components.formatDuration
import app.retrowave.player.ui.theme.LocalRetroPalette

@Composable
fun NowPlayingScreen(
    playback: PlaybackUiState,
    prefs: PlayerPreferences,
    currentTrack: TrackEntity?,
    allPresets: List<RetroPreset>,
    visSnapshot: VisualizerSnapshot,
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
    val activePreset = RetroPresets.findById(dsp.activePresetId, allPresets.filter { it.isCustom }) ?: RetroPresets.defaultPreset
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val retroEngaged = dsp.masterEnabled && dsp.abMode == AbMode.B && dsp.retroIntensity > 0f

    fun hapticClick() {
        if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Brand & quick status header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "RETRO.WAVE",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    letterSpacing = 1.8.sp
                )
                Text(
                    text = "NATIVE MEDIA3 · ${playback.activeFormatInfo.uppercase()}",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
            if (currentTrack != null) {
                IconButton(onClick = { hapticClick(); onToggleFavorite() }) {
                    Icon(
                        imageVector = if (currentTrack.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (currentTrack.isFavorite) palette.accent else palette.textMuted
                    )
                }
            }
        }

        // Animated Cassette Deck
        CassetteDeck(
            title = currentTrack?.title ?: if (hasTracks) "Ready to Play" else "No Tape Loaded",
            artist = currentTrack?.artist ?: if (hasTracks) "Pick a track in Library" else "Scan device music or import files",
            formatBadge = currentTrack?.format ?: "STBY",
            isPlaying = playback.isPlaying,
            progress = progress,
            presetLabel = activePreset.shortName,
            intensityPercent = dsp.retroIntensity.toInt(),
            abActive = retroEngaged
        )

        // Matte LCD Readout
        LcdDisplay(
            topLeft = if (playback.isPlaying) "PLAY ►" else if (playback.isBuffering) "LOAD…" else "STOP ■",
            topRight = if (playback.sleepTimerMinutesLeft > 0) "SLP ${playback.sleepTimerMinutesLeft}M" else "${"%.2f".format(playback.playbackSpeed)}x",
            centerCounter = "${formatDuration(playback.positionMs)} / ${formatDuration(playback.durationMs)}",
            bottomStatus = currentTrack?.let {
                "${it.album} · TRACK ${playback.queueIndex.coerceAtLeast(0) + 1}/${playback.queueIds.size.coerceAtLeast(1)}"
            } ?: "EMPTY LIBRARY · TAP SCAN OR IMPORT BELOW"
        )

        // Live stereo mini VU bar
        MiniVuBar(
            leftLevel = if (playback.isPlaying) visSnapshot.leftRms else 0f,
            rightLevel = if (playback.isPlaying) visSnapshot.rightRms else 0f
        )

        // Empty library CTA on first launch
        if (!hasTracks) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

        // Seek scrubber
        Slider(
            value = progress,
            onValueChange = { frac ->
                if (playback.durationMs > 0L) {
                    onSeek((frac * playback.durationMs).toLong())
                }
            },
            enabled = playback.durationMs > 0L,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.border
            )
        )

        // Tactile Walkman Transport Keys (minimum 48dp touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { hapticClick(); onToggleShuffle() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (prefs.shuffle) palette.accent else palette.textMuted
                )
            }
            IconButton(
                onClick = { hapticClick(); onPrev() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(30.dp))
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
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
            IconButton(
                onClick = { hapticClick(); onStop() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Stop, contentDescription = "Stop", tint = palette.textPrimary, modifier = Modifier.size(26.dp))
            }
            IconButton(
                onClick = { hapticClick(); onNext() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(30.dp))
            }
            IconButton(
                onClick = { hapticClick(); onToggleRepeat() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (prefs.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = "Repeat",
                    tint = if (prefs.repeatMode != RepeatMode.OFF) palette.accent else palette.textMuted
                )
            }
        }

        // Compact Retro Engine Strip (Preset selector + Intensity + A/B + Studio link)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "RETRO ENGINE",
                        color = palette.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (retroEngaged) "${activePreset.name} · ${dsp.retroIntensity.toInt()}%" else "Bypassed (Original Clean)",
                        color = palette.textMuted,
                        fontSize = 11.sp
                    )
                }
                AbSwitch(
                    abMode = dsp.abMode,
                    masterEnabled = dsp.masterEnabled,
                    onSelect = { hapticClick(); onSelectAb(it) }
                )
            }

            // Preset horizontal strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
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
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Retro Intensity quick slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "INTENSITY",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
                Slider(
                    value = dsp.retroIntensity,
                    onValueChange = onIntensityChange,
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.border
                    )
                )
                Text(
                    text = "${dsp.retroIntensity.toInt()}%",
                    color = palette.accent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { hapticClick(); onToggleBypass() },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(40.dp)
                ) {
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
}
