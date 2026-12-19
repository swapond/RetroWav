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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import app.retrowave.player.audio.dsp.AbMode
import app.retrowave.player.audio.dsp.DspSettings
import app.retrowave.player.audio.dsp.RetroParams
import app.retrowave.player.audio.dsp.RetroPreset
import app.retrowave.player.audio.dsp.RetroPresets
import app.retrowave.player.ui.components.AbSwitch
import app.retrowave.player.ui.components.RotaryKnob
import app.retrowave.player.ui.components.SectionHeader
import app.retrowave.player.ui.theme.LocalRetroPalette
import kotlin.math.roundToInt

@Composable
fun SoundStudioScreen(
    dsp: DspSettings,
    customPresets: List<RetroPreset>,
    hapticsEnabled: Boolean,
    onSelectPreset: (RetroPreset) -> Unit,
    onUpdateDsp: ((DspSettings) -> DspSettings) -> Unit,
    onSetAb: (AbMode) -> Unit,
    onToggleBypass: () -> Unit,
    onToggleAutoLevel: () -> Unit,
    onResetPreset: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onRenameCustomPreset: (String, String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit
) {
    val palette = LocalRetroPalette.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<RetroPreset?>(null) }

    val p = dsp.params
    val activePreset = RetroPresets.findById(dsp.activePresetId, customPresets) ?: RetroPresets.defaultPreset
    val engineActive = dsp.masterEnabled && dsp.abMode == AbMode.B && dsp.retroIntensity > 0f
    val noiseActive = engineActive && p.masterNoiseEnabled && p.analogAtmosphere > 0.5f

    fun updateParams(block: (RetroParams) -> RetroParams) {
        onUpdateDsp { it.copy(params = block(it.params), masterEnabled = true, abMode = AbMode.B) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Retro Sound Studio",
            subtitle = "Real-time analog coloration & 4-layer static noise engine"
        )

        // Master Retro Intensity & A/B Deck
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .border(1.5.dp, if (engineActive) palette.accent.copy(alpha = 0.7f) else palette.border, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RotaryKnob(
                    label = "INTENSITY",
                    valueText = "${dsp.retroIntensity.roundToInt()}%",
                    value = dsp.retroIntensity,
                    valueRange = 0f..100f,
                    defaultValue = 45f,
                    size = 86.dp,
                    hapticsEnabled = hapticsEnabled,
                    active = engineActive,
                    onValueChange = { value -> onUpdateDsp { it.copy(retroIntensity = value) } }
                )

                Spacer(Modifier.size(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    AbSwitch(abMode = dsp.abMode, masterEnabled = dsp.masterEnabled, onSelect = onSetAb)
                    Text(
                        text = when {
                            !dsp.masterEnabled -> "EFFECTS BYPASSED"
                            dsp.abMode == AbMode.A -> "CLEAN REFERENCE (A)"
                            dsp.retroIntensity < 10f -> "CLEAN / TRACE WARMTH"
                            dsp.retroIntensity < 35f -> "SUBTLE VINTAGE WARMTH"
                            dsp.retroIntensity < 65f -> "AUTHENTIC ANALOG (45% DEF)"
                            dsp.retroIntensity < 90f -> "STRONG VINTAGE CHARACTER"
                            else -> "HEAVY TRANSFORMATION"
                        },
                        color = if (engineActive) palette.accent else palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onToggleBypass, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(40.dp)) {
                            Text(
                                text = if (dsp.masterEnabled) "FX: ON" else "FX: OFF",
                                color = if (dsp.masterEnabled) palette.accentSecondary else palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                        OutlinedButton(onClick = onResetPreset, shape = RoundedCornerShape(6.dp), modifier = Modifier.height(40.dp)) {
                            Icon(Icons.Default.RestartAlt, contentDescription = "Reset", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Reset", fontSize = 10.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Auto loudness-match A / B", color = palette.textPrimary, fontSize = 12.sp)
                    Switch(checked = dsp.autoLevelMatch, onCheckedChange = { onToggleAutoLevel() })
                }
                Button(
                    onClick = { showSaveDialog = true },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(40.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF1A140D))
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save preset", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // DEDICATED ANALOG ATMOSPHERE — 4 Independent Static Noise Layers
        StudioModule(
            title = "Analog Atmosphere (Real-Time Noise Engine)",
            active = noiseActive
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RotaryKnob(
                    label = "ATMOS",
                    valueText = "${p.analogAtmosphere.roundToInt()}%",
                    value = p.analogAtmosphere,
                    valueRange = 0f..100f,
                    defaultValue = 32f,
                    size = 76.dp,
                    hapticsEnabled = hapticsEnabled,
                    active = noiseActive,
                    onValueChange = { v -> updateParams { it.copy(analogAtmosphere = v) } }
                )
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Master Noise Switch", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Switch(
                            checked = p.masterNoiseEnabled,
                            onCheckedChange = { on -> updateParams { it.copy(masterNoiseEnabled = on) } }
                        )
                    }
                    Text(
                        text = when {
                            !p.masterNoiseEnabled || p.analogAtmosphere < 1f -> "0% · Completely clean background"
                            p.analogAtmosphere < 28f -> "Subtle vintage room texture"
                            p.analogAtmosphere < 50f -> "Natural cassette-style ambience"
                            p.analogAtmosphere < 72f -> "Clearly audible analog recording floor"
                            p.analogAtmosphere < 90f -> "Strong vintage noise character"
                            else -> "Heavy experimental lo-fi texture"
                        },
                        color = palette.textMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Fades silently on pause · never raises music volume",
                        color = palette.accentSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
            }

            // A. Cassette Tape Hiss
            NoiseLayerControl(
                title = "A · Cassette Tape Hiss",
                subtitle = "Soft filtered pink-ish tape hiss bed",
                enabled = p.tapeHissEnabled && p.masterNoiseEnabled,
                value = p.tapeHiss,
                onToggle = { on -> updateParams { it.copy(tapeHissEnabled = on) } },
                onValueChange = { v -> updateParams { it.copy(tapeHiss = v) } }
            )

            // B. Vinyl Crackle
            NoiseLayerControl(
                title = "B · Vinyl Crackle",
                subtitle = "Organic fine record surface texture",
                enabled = p.vinylCrackleEnabled && p.masterNoiseEnabled,
                value = p.vinylCrackle,
                onToggle = { on -> updateParams { it.copy(vinylCrackleEnabled = on) } },
                onValueChange = { v -> updateParams { it.copy(vinylCrackle = v) } }
            )

            // C. Analog Record Pops
            NoiseLayerControl(
                title = "C · Analog Record Pops",
                subtitle = "Occasional soft randomized dust impulses",
                enabled = p.recordPopsEnabled && p.masterNoiseEnabled,
                value = p.recordPops,
                onToggle = { on -> updateParams { it.copy(recordPopsEnabled = on) } },
                onValueChange = { v -> updateParams { it.copy(recordPops = v) } }
            )

            // D. Analog Hum (50Hz or 60Hz)
            NoiseLayerControl(
                title = "D · Analog Hum (${p.humFrequencyHz} Hz)",
                subtitle = "Subtle vintage mains equipment hum",
                enabled = p.analogHumEnabled && p.masterNoiseEnabled,
                value = p.analogHum,
                onToggle = { on -> updateParams { it.copy(analogHumEnabled = on) } },
                onValueChange = { v -> updateParams { it.copy(analogHum = v) } }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(50, 60).forEach { hz ->
                    val selected = p.humFrequencyHz == hz
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) palette.accent else palette.chassis)
                            .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(6.dp))
                            .clickable { updateParams { it.copy(humFrequencyHz = hz) } }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "$hz Hz HUM",
                            color = if (selected) Color(0xFF1A140D) else palette.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Preset Profiles Bank
        StudioModule(title = "Retro Recording Profiles (${activePreset.era})", active = engineActive) {
            (RetroPresets.BUILT_IN + customPresets).forEach { preset ->
                val selected = dsp.activePresetId == preset.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.panelElevated else palette.chassis)
                        .border(if (selected) 1.5.dp else 1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(8.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (selected) palette.accent else palette.panel),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(preset.code, color = if (selected) Color(0xFF1A140D) else palette.textMuted, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                    Spacer(Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(preset.name, color = if (selected) palette.accent else palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(preset.era.uppercase(), color = palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        }
                        Text(preset.description, color = palette.textMuted, fontSize = 11.sp, maxLines = 2)
                    }
                    if (preset.isCustom) {
                        IconButton(onClick = { renameTarget = preset }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename preset", tint = palette.textMuted, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { onDeleteCustomPreset(preset.id) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = palette.danger, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }

        // Physical Rotary Console — Analog Character & Motion
        StudioModule(
            title = "Analog Character & Tape Motion",
            active = engineActive && (p.warmth > 1f || p.tapeSaturation > 1f || p.compression > 1f || p.wow > 1f || p.flutter > 1f)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                RotaryKnob("WARMTH", "${p.warmth.roundToInt()}%", p.warmth, 0f..100f, { v -> updateParams { it.copy(warmth = v) } }, defaultValue = 40f, hapticsEnabled = hapticsEnabled, active = engineActive)
                RotaryKnob("DRIVE", "${p.tapeSaturation.roundToInt()}%", p.tapeSaturation, 0f..100f, { v -> updateParams { it.copy(tapeSaturation = v) } }, defaultValue = 35f, hapticsEnabled = hapticsEnabled, active = engineActive)
                RotaryKnob("COMP", "${p.compression.roundToInt()}%", p.compression, 0f..100f, { v -> updateParams { it.copy(compression = v) } }, defaultValue = 40f, hapticsEnabled = hapticsEnabled, active = engineActive)
                RotaryKnob("SPACE", "${p.ambience.roundToInt()}%", p.ambience, 0f..100f, { v -> updateParams { it.copy(ambience = v) } }, defaultValue = 0f, hapticsEnabled = hapticsEnabled, active = engineActive)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                RotaryKnob("WOW", "${p.wow.roundToInt()}%", p.wow, 0f..100f, { v -> updateParams { it.copy(wow = v) } }, defaultValue = 0f, hapticsEnabled = hapticsEnabled, active = engineActive)
                RotaryKnob("FLUTTER", "${p.flutter.roundToInt()}%", p.flutter, 0f..100f, { v -> updateParams { it.copy(flutter = v) } }, defaultValue = 0f, hapticsEnabled = hapticsEnabled, active = engineActive)
                RotaryKnob("WIDTH", "${p.stereoWidth.roundToInt()}%", p.stereoWidth, 0f..200f, { v -> updateParams { it.copy(stereoWidth = v) } }, defaultValue = 100f, hapticsEnabled = hapticsEnabled, active = engineActive)
            }
        }

        // Bandwidth Filters & Parametric EQ
        StudioModule(title = "Bandwidth & Speaker EQ", active = engineActive && (p.highPassHz > 30f || p.lowPassHz < 18500f || p.speakerPeakDb > 0.2f)) {
            StudioSlider("High-Pass Filter", "${p.highPassHz.roundToInt()} Hz", p.highPassHz, 20f..800f) { v -> updateParams { it.copy(highPassHz = v) } }
            StudioSlider("Low-Pass Filter", "${p.lowPassHz.roundToInt()} Hz", p.lowPassHz, 1800f..20000f) { v -> updateParams { it.copy(lowPassHz = v) } }
            StudioSlider("Bass Reduction", "${p.bassReduction.roundToInt()}%", p.bassReduction, 0f..100f) { v -> updateParams { it.copy(bassReduction = v) } }
            StudioSlider("Treble Reduction", "${p.trebleReduction.roundToInt()}%", p.trebleReduction, 0f..100f) { v -> updateParams { it.copy(trebleReduction = v) } }
            StudioSlider("Speaker Resonance", "${"%.1f".format(p.speakerPeakDb)} dB @ ${p.speakerPeakFreq.roundToInt()}Hz", p.speakerPeakDb, 0f..10f) { v -> updateParams { it.copy(speakerPeakDb = v) } }
        }

        // 1990s Lo-Fi & Stereo Mono
        StudioModule(title = "Digital Color & Mono Mode", active = engineActive && (p.bitDepth < 16 || p.sampleRateCrush > 1 || p.monoMode)) {
            StudioSlider("Bit Depth (90s Lo-Fi)", "${p.bitDepth} bit", p.bitDepth.toFloat(), 4f..16f) { v -> updateParams { it.copy(bitDepth = v.roundToInt()) } }
            StudioSlider("Sample-Rate Crush", "${p.sampleRateCrush}x", p.sampleRateCrush.toFloat(), 1f..12f) { v -> updateParams { it.copy(sampleRateCrush = v.roundToInt()) } }
            StudioSlider("Digital Color", "${p.digitalColor.roundToInt()}%", p.digitalColor, 0f..100f) { v -> updateParams { it.copy(digitalColor = v) } }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Strict Mono Playback", color = palette.textPrimary, fontSize = 13.sp)
                Switch(checked = p.monoMode, onCheckedChange = { checked -> updateParams { it.copy(monoMode = checked) } })
            }
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("My Listening Room") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Preset") },
            text = { OutlinedTextField(value = presetName, onValueChange = { presetName = it }, label = { Text("Preset name") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (presetName.isNotBlank()) { onSaveCustomPreset(presetName); showSaveDialog = false }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Preset") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("New name") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) { onRenameCustomPreset(target.id, newName); renameTarget = null }
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun NoiseLayerControl(
    title: String,
    subtitle: String,
    enabled: Boolean,
    value: Float,
    onToggle: (Boolean) -> Unit,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalRetroPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.chassis)
            .border(1.dp, if (enabled && value > 1f) palette.accentSecondary.copy(alpha = 0.4f) else palette.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = if (enabled) palette.textPrimary else palette.textMuted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(subtitle, color = palette.textMuted, fontSize = 10.sp)
            }
            Text(
                text = "${value.roundToInt()}%",
                color = if (enabled) palette.accentSecondary else palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 6.dp)
            )
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..100f,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = palette.accentSecondary,
                activeTrackColor = palette.accentSecondary,
                inactiveTrackColor = palette.border
            )
        )
    }
}

@Composable
private fun StudioModule(title: String, active: Boolean, content: @Composable () -> Unit) {
    val palette = LocalRetroPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.panel)
            .border(1.dp, if (active) palette.accent.copy(alpha = 0.45f) else palette.border, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title.uppercase(), color = if (active) palette.accent else palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (active) palette.accentSecondary else palette.border))
                Text(if (active) "ACTIVE" else "IDLE", color = if (active) palette.accentSecondary else palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        content()
    }
}

@Composable
private fun StudioSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val palette = LocalRetroPalette.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = palette.textPrimary, fontSize = 12.sp)
            Text(valueText, color = palette.textMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent, inactiveTrackColor = palette.border)
        )
    }
}
