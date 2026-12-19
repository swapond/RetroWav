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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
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
import app.retrowave.player.ui.components.SectionHeader
import app.retrowave.player.ui.theme.LocalRetroPalette
import kotlin.math.roundToInt

@Composable
fun SoundStudioScreen(
    dsp: DspSettings,
    customPresets: List<RetroPreset>,
    onSelectPreset: (RetroPreset) -> Unit,
    onUpdateDsp: ((DspSettings) -> DspSettings) -> Unit,
    onSetAb: (AbMode) -> Unit,
    onToggleBypass: () -> Unit,
    onToggleAutoLevel: () -> Unit,
    onResetPreset: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit
) {
    val palette = LocalRetroPalette.current
    var showSaveDialog by remember { mutableStateOf(false) }
    val p = dsp.params
    val activePreset = RetroPresets.findById(dsp.activePresetId, customPresets) ?: RetroPresets.defaultPreset

    fun updateParams(block: (RetroParams) -> RetroParams) {
        onUpdateDsp { it.copy(params = block(it.params), masterEnabled = true, abMode = AbMode.B) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Retro Sound Studio",
            subtitle = "Real-time Media3 AudioProcessor DSP pipeline"
        )

        // Master Intensity & A/B Comparison Deck
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .border(1.5.dp, palette.accent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "RETRO INTENSITY",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${dsp.retroIntensity.roundToInt()}%",
                        color = palette.accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                AbSwitch(
                    abMode = dsp.abMode,
                    masterEnabled = dsp.masterEnabled,
                    onSelect = onSetAb
                )
            }

            Slider(
                value = dsp.retroIntensity,
                onValueChange = { value -> onUpdateDsp { it.copy(retroIntensity = value) } },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = palette.border
                )
            )

            Text(
                text = when {
                    dsp.retroIntensity < 10f -> "Clean digital reference"
                    dsp.retroIntensity < 35f -> "Subtle vintage warmth"
                    dsp.retroIntensity < 65f -> "Clearly noticeable analog character"
                    dsp.retroIntensity < 90f -> "Strong vintage recording character"
                    else -> "Heavy vintage transformation"
                },
                color = palette.textMuted,
                fontSize = 11.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleBypass,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f).height(42.dp)
                ) {
                    Text(
                        text = if (dsp.masterEnabled) "Effects: ON" else "Effects: OFF",
                        color = if (dsp.masterEnabled) palette.accentSecondary else palette.textMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                OutlinedButton(
                    onClick = onResetPreset,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(42.dp)
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Reset", fontSize = 11.sp)
                }
                Button(
                    onClick = { showSaveDialog = true },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(42.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF1A140D))
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save preset", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto loudness-match A / B", color = palette.textPrimary, fontSize = 12.sp)
                Switch(checked = dsp.autoLevelMatch, onCheckedChange = { onToggleAutoLevel() })
            }
        }

        // Preset Bank (7 built-in + custom)
        StudioGroup(title = "Preset Profiles (${activePreset.era})") {
            (RetroPresets.BUILT_IN + customPresets).forEach { preset ->
                val selected = dsp.activePresetId == preset.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.panelElevated else palette.chassis)
                        .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(8.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) palette.accent else palette.panel),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.code,
                            color = if (selected) Color(0xFF1A140D) else palette.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.name, color = if (selected) palette.accent else palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(preset.description, color = palette.textMuted, fontSize = 11.sp, maxLines = 2)
                    }
                    if (preset.isCustom) {
                        IconButton(onClick = { onDeleteCustomPreset(preset.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = palette.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Tone & Bandwidth
        StudioGroup(title = "Tone & Bandwidth") {
            DspSlider("High-Pass Filter", "${p.highPassHz.roundToInt()} Hz", p.highPassHz, 20f..800f) { v ->
                updateParams { it.copy(highPassHz = v) }
            }
            DspSlider("Low-Pass Filter", "${p.lowPassHz.roundToInt()} Hz", p.lowPassHz, 1800f..20000f) { v ->
                updateParams { it.copy(lowPassHz = v) }
            }
            DspSlider("Warmth (250 Hz)", "${p.warmth.roundToInt()}%", p.warmth, 0f..100f) { v ->
                updateParams { it.copy(warmth = v) }
            }
            DspSlider("Bass Reduction", "${p.bassReduction.roundToInt()}%", p.bassReduction, 0f..100f) { v ->
                updateParams { it.copy(bassReduction = v) }
            }
            DspSlider("Treble Reduction", "${p.trebleReduction.roundToInt()}%", p.trebleReduction, 0f..100f) { v ->
                updateParams { it.copy(trebleReduction = v) }
            }
            DspSlider("Speaker Resonance", "${"%.1f".format(p.speakerPeakDb)} dB @ ${p.speakerPeakFreq.roundToInt()}Hz", p.speakerPeakDb, 0f..10f) { v ->
                updateParams { it.copy(speakerPeakDb = v) }
            }
        }

        // Saturation, Compression & 90s Digital Color
        StudioGroup(title = "Saturation, Compression & Digital Crush") {
            DspSlider("Tape Saturation", "${p.tapeSaturation.roundToInt()}%", p.tapeSaturation, 0f..100f) { v ->
                updateParams { it.copy(tapeSaturation = v) }
            }
            DspSlider("Tape Compression", "${p.compression.roundToInt()}%", p.compression, 0f..100f) { v ->
                updateParams { it.copy(compression = v) }
            }
            DspSlider("Bit Depth (90s CD)", "${p.bitDepth} bit", p.bitDepth.toFloat(), 4f..16f) { v ->
                updateParams { it.copy(bitDepth = v.roundToInt()) }
            }
            DspSlider("Sample-Rate Crush", "${p.sampleRateCrush}x", p.sampleRateCrush.toFloat(), 1f..12f) { v ->
                updateParams { it.copy(sampleRateCrush = v.roundToInt()) }
            }
            DspSlider("Digital Color", "${p.digitalColor.roundToInt()}%", p.digitalColor, 0f..100f) { v ->
                updateParams { it.copy(digitalColor = v) }
            }
        }

        // Motion & Stereo Space
        StudioGroup(title = "Wow, Flutter & Stereo Image") {
            DspSlider("Wow (Slow Drift)", "${p.wow.roundToInt()}%", p.wow, 0f..100f) { v ->
                updateParams { it.copy(wow = v) }
            }
            DspSlider("Flutter (Warble)", "${p.flutter.roundToInt()}%", p.flutter, 0f..100f) { v ->
                updateParams { it.copy(flutter = v) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Strict Mono Playback", color = palette.textPrimary, fontSize = 13.sp)
                Switch(
                    checked = p.monoMode,
                    onCheckedChange = { checked -> updateParams { it.copy(monoMode = checked) } }
                )
            }
            DspSlider("Stereo Width", "${p.stereoWidth.roundToInt()}%", p.stereoWidth, 0f..200f) { v ->
                updateParams { it.copy(stereoWidth = v) }
            }
            DspSlider("Dreamy Ambience", "${p.ambience.roundToInt()}%", p.ambience, 0f..100f) { v ->
                updateParams { it.copy(ambience = v) }
            }
        }

        // Noise Layers
        StudioGroup(title = "Surface Noise Layers") {
            DspSlider("Vinyl Crackle", "${p.vinylCrackle.roundToInt()}%", p.vinylCrackle, 0f..100f) { v ->
                updateParams { it.copy(vinylCrackle = v) }
            }
            DspSlider("Tape Hiss", "${p.tapeHiss.roundToInt()}%", p.tapeHiss, 0f..100f) { v ->
                updateParams { it.copy(tapeHiss = v) }
            }
            DspSlider("Master Noise Level", "${p.noiseIntensity.roundToInt()}%", p.noiseIntensity, 0f..100f) { v ->
                updateParams { it.copy(noiseIntensity = v) }
            }
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("My Vintage Deck") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (presetName.isNotBlank()) {
                        onSaveCustomPreset(presetName)
                        showSaveDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StudioGroup(
    title: String,
    content: @Composable () -> Unit
) {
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
            letterSpacing = 0.8.sp
        )
        content()
    }
}

@Composable
private fun DspSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val palette = LocalRetroPalette.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = palette.textPrimary, fontSize = 12.sp)
            Text(
                valueText,
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.border
            )
        )
    }
}
