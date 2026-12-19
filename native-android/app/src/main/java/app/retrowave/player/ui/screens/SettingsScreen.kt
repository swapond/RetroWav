package app.retrowave.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.audio.controller.PlaybackUiState
import app.retrowave.player.audio.dsp.HardwareTheme
import app.retrowave.player.data.prefs.PlayerPreferences
import app.retrowave.player.ui.components.SectionHeader
import app.retrowave.player.ui.theme.LocalRetroPalette
import app.retrowave.player.ui.theme.paletteFor
import app.retrowave.player.util.DiagnosticEvent

@Composable
fun SettingsScreen(
    prefs: PlayerPreferences,
    playback: PlaybackUiState,
    diagnostics: List<DiagnosticEvent>,
    onSelectTheme: (HardwareTheme) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAutoLevelChange: () -> Unit,
    onSleepTimer: (Int) -> Unit,
    onScanMusic: () -> Unit,
    onImportFiles: () -> Unit,
    onClearLogs: () -> Unit
) {
    val palette = LocalRetroPalette.current
    var showLogs by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Settings & Deck",
            subtitle = "Hardware themes, playback engine, and diagnostics"
        )

        // 4 Hardware Themes
        SettingsCard("Hardware Theme") {
            HardwareTheme.entries.forEach { theme ->
                val tp = paletteFor(theme)
                val active = prefs.theme == theme
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) palette.panelElevated else palette.chassis)
                        .border(if (active) 1.5.dp else 1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(8.dp))
                        .clickable { onSelectTheme(theme) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        listOf(tp.chassis, tp.panel, tp.accent, tp.lcdBackground).forEach { sw ->
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(sw)
                                    .border(0.5.dp, Color.Black.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
                            )
                        }
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(theme.displayName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(theme.subtitle, color = palette.textMuted, fontSize = 11.sp)
                    }
                }
            }
        }

        // Playback Controls
        SettingsCard("Playback & Audio") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Playback Speed", color = palette.textPrimary, fontSize = 13.sp)
                Text("${"%.2f".format(prefs.playbackSpeed)}x", color = palette.accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = prefs.playbackSpeed,
                onValueChange = onSpeedChange,
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = palette.border
                )
            )

            ToggleRow("Gapless Track Queue", prefs.gapless, onGaplessChange)
            ToggleRow("Auto Loudness-Match A/B", prefs.dsp.autoLevelMatch) { onAutoLevelChange() }
            ToggleRow("Tactile Haptic Keys", prefs.hapticsEnabled, onHapticsChange)
        }

        // Sleep Timer
        SettingsCard("Sleep Timer (${if (playback.sleepTimerMinutesLeft > 0) "${playback.sleepTimerMinutesLeft} min left" else "Off"})") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                    val selected = (mins == 0 && playback.sleepTimerMinutesLeft == 0) ||
                        (mins > 0 && playback.sleepTimerMinutesLeft in (mins - 14)..mins)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) palette.accent else palette.chassis)
                            .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(6.dp))
                            .clickable { onSleepTimer(mins) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color(0xFF1A140D) else palette.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Local Library Import
        SettingsCard("Local Music Library") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onScanMusic,
                    modifier = Modifier.weight(1f).height(46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF1A140D))
                ) {
                    Text("Rescan Device", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onImportFiles,
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("Import Files", color = palette.textPrimary, fontSize = 12.sp)
                }
            }
        }

        // Diagnostics panel (collapsible)
        SettingsCard("Engine Diagnostics") {
            Text(
                text = "Service: ${if (playback.connected) "CONNECTED (Single ExoPlayer)" else "CONNECTING…"}",
                color = palette.textPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
            Text(
                text = "DSP Pipe: ${playback.activeFormatInfo}",
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { showLogs = !showLogs }) {
                    Text(if (showLogs) "Hide Event Log" else "Show Event Log (${diagnostics.size})", color = palette.accent, fontSize = 12.sp)
                }
                if (showLogs) {
                    TextButton(onClick = onClearLogs) {
                        Text("Clear", color = palette.textMuted, fontSize = 12.sp)
                    }
                }
            }
            if (showLogs) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.chassis)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (diagnostics.isEmpty()) {
                        Text("No events logged yet.", color = palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    } else {
                        diagnostics.takeLast(25).reversed().forEach { ev ->
                            Text(
                                text = "[${ev.formattedTime()}] ${ev.tag}: ${ev.message}",
                                color = if (ev.isError) palette.danger else palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    val palette = LocalRetroPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.panel)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title.uppercase(),
            color = palette.accent,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalRetroPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = palette.textPrimary, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
