package app.retrowave.player.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.retrowave.player.BuildConfig
import app.retrowave.player.audio.controller.PlaybackUiState
import app.retrowave.player.audio.dsp.HardwareTheme
import app.retrowave.player.audio.dsp.RoomAtmosphere
import app.retrowave.player.data.prefs.PlayerPreferences
import app.retrowave.player.ui.components.MiniCassettePlaceholder
import app.retrowave.player.ui.components.SectionHeader
import app.retrowave.player.ui.theme.LocalRetroPalette
import app.retrowave.player.ui.theme.paletteFor
import app.retrowave.player.util.AudioHardwareHelper
import app.retrowave.player.util.DiagnosticEvent

@Composable
fun SettingsScreen(
    prefs: PlayerPreferences,
    playback: PlaybackUiState,
    systemReducedMotion: Boolean,
    diagnostics: List<DiagnosticEvent>,
    onSelectTheme: (HardwareTheme) -> Unit,
    onSelectRoomAtmosphere: (RoomAtmosphere) -> Unit,
    onRoomAnimationsChange: (Boolean) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onAutoLevelChange: () -> Unit,
    onResetDsp: () -> Unit,
    onSleepTimer: (Int) -> Unit,
    onScanMusic: () -> Unit,
    onImportFiles: () -> Unit,
    onClearLogs: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRetroPalette.current
    var showLogs by remember { mutableStateOf(false) }

    // Real live Android hardware & permission queries (zero hardcoded fakes)
    val outputDevice = remember(playback.isPlaying, playback.engineStateLabel) {
        AudioHardwareHelper.getActiveOutputDeviceLabel(context)
    }
    val notificationsGranted = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Settings",
            subtitle = "Hardware themes, audio engine, and real diagnostics"
        )

        // 1. Hardware Themes (compact mini-cassette previews)
        SettingsCard("1 · Hardware Themes") {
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
                    Box(
                        modifier = Modifier
                            .size(width = 50.dp, height = 34.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(tp.chassis)
                            .border(1.dp, tp.border, RoundedCornerShape(5.dp))
                    ) {
                        MiniCassettePlaceholder(
                            accent = tp.accent,
                            windowColor = tp.lcdBackground,
                            shellColor = tp.panel,
                            hubColor = tp.reelHub
                        )
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(theme.displayName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(theme.subtitle, color = palette.textMuted, fontSize = 11.sp)
                    }
                    if (active) {
                        Text("ACTIVE", color = palette.accent, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // 2. Playback
        SettingsCard("2 · Playback") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
            Text(
                text = "Sleep Timer: ${if (playback.sleepTimerMinutesLeft > 0) "${playback.sleepTimerMinutesLeft} min left" else "Off"}",
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        Text(label, color = if (selected) Color(0xFF1A140D) else palette.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        // 3. Audio Engine
        SettingsCard("3 · Audio Engine") {
            ToggleRow("Auto Loudness-Match A / B", prefs.dsp.autoLevelMatch) { onAutoLevelChange() }
            DiagRow("Default Intensity", "45% (1980s Cassette)")
            DiagRow("Current Intensity", "${prefs.dsp.retroIntensity.toInt()}%")
            OutlinedButton(
                onClick = onResetDsp,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(42.dp)
            ) {
                Text("Reset Active Preset to Default (45%)", color = palette.textPrimary, fontSize = 12.sp)
            }
        }

        // 4. Background Playback
        SettingsCard("4 · Background Playback") {
            DiagRow("Playback Service", if (playback.serviceRunning) "Running (MediaSessionService)" else "Standby")
            Text(
                text = "Uses a single foreground ExoPlayer instance with Android Audio Focus, local wake lock, and automatic pause when headphones or Bluetooth disconnect.",
                color = palette.textMuted,
                fontSize = 12.sp
            )
        }

        // 5. Notifications
        SettingsCard("5 · Notifications") {
            DiagRow("Notification Permission", if (notificationsGranted) "Granted" else "Not granted")
            Text(
                text = "Persistent media notification shows title, artist, album artwork, play/pause, previous, next, and seek controls on the lock screen.",
                color = palette.textMuted,
                fontSize = 12.sp
            )
        }

        // 6. Storage
        SettingsCard("6 · Storage") {
            Text(
                text = "Uses Android scoped storage (MediaStore + SAF picker). No broad file-access permission is requested.",
                color = palette.textMuted,
                fontSize = 12.sp
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        // 7. Room Atmosphere & Appearance (visual only — separate from audio effects)
        SettingsCard("7 · Room Atmosphere & Appearance") {
            Text(
                text = "Visual ambience only — does not mix rain or room noise into the music.",
                color = palette.textMuted,
                fontSize = 11.sp
            )
            RoomAtmosphere.entries.forEach { atm ->
                val active = prefs.roomAtmosphere == atm
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) palette.panelElevated else palette.chassis)
                        .border(if (active) 1.5.dp else 1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(8.dp))
                        .clickable { onSelectRoomAtmosphere(atm) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(atm.displayName, color = if (active) palette.accent else palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(atm.subtitle, color = palette.textMuted, fontSize = 11.sp)
                    }
                    if (active) {
                        Text("ACTIVE", color = palette.accent, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            ToggleRow("Decorative Room Animations", prefs.roomAnimationsEnabled, onRoomAnimationsChange)
            ToggleRow("Reduced Motion (in-app)", prefs.reducedMotion, onReducedMotionChange)
            DiagRow("System Animator Scale", if (systemReducedMotion) "Reduced (0x)" else "Standard")
            ToggleRow("Tactile Haptic Keys", prefs.hapticsEnabled, onHapticsChange)
            Text(
                text = "Respects Android font scaling and supports Bengali (বাংলা) and English scripts.",
                color = palette.textMuted,
                fontSize = 11.sp
            )
        }

        // 8. Real Diagnostics (zero hardcoded fake values)
        SettingsCard("8 · Diagnostics") {
            DiagRow("Engine State", playback.engineStateLabel)
            DiagRow("Audio Session ID", if (playback.audioSessionId > 0) "${playback.audioSessionId}" else "Not assigned")
            DiagRow("Background Service", if (playback.serviceRunning) "Active" else "Idle")
            DiagRow("Output Device", outputDevice)
            DiagRow("Active Effects", playback.activeEffectsSummary)
            DiagRow("Audio Format", playback.activeFormatInfo)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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

        // 9. About
        SettingsCard("9 · About") {
            DiagRow("Application", "RETRO.WAVE Native Android")
            DiagRow("Version", BuildConfig.VERSION_NAME)
            DiagRow("Min SDK / Target", "Android 8.0 (API 26) / API 35")
            Text(
                text = "Offline-first cassette music player powered by Kotlin, Jetpack Compose, Android Media3 ExoPlayer, and real-time PCM DSP.",
                color = palette.textMuted,
                fontSize = 12.sp
            )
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
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
        content()
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    val palette = LocalRetroPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = palette.textMuted, fontSize = 12.sp)
        Text(
            text = value,
            color = palette.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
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
