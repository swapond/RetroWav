package app.retrowave.player.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.audio.dsp.VisualizerMode
import app.retrowave.player.audio.dsp.VisualizerSnapshot
import app.retrowave.player.ui.components.SectionHeader
import app.retrowave.player.ui.theme.LocalRetroPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin

private fun toDbLabel(linear: Float): String {
    if (linear <= 0.001f) return "-∞ dB"
    val db = 20.0 * log10(linear.coerceIn(0.001f, 1.5f).toDouble())
    return "${"%+.1f".format(db)} dB"
}

@Composable
fun VisualizerScreen(
    mode: VisualizerMode,
    snapshot: VisualizerSnapshot,
    isPlaying: Boolean,
    reducedMotion: Boolean,
    formatInfo: String,
    onSelectMode: (VisualizerMode) -> Unit
) {
    val palette = LocalRetroPalette.current

    // Smooth needle ballistics + decaying peak-hold markers driven by real DSP levels
    var smoothL by remember { mutableFloatStateOf(0f) }
    var smoothR by remember { mutableFloatStateOf(0f) }
    var peakHoldL by remember { mutableFloatStateOf(0f) }
    var peakHoldR by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(snapshot, isPlaying, reducedMotion) {
        val targetL = if (isPlaying) snapshot.leftRms else 0f
        val targetR = if (isPlaying) snapshot.rightRms else 0f
        val coeffL = if (reducedMotion) 1f else if (targetL > smoothL) 0.48f else 0.16f
        val coeffR = if (reducedMotion) 1f else if (targetR > smoothR) 0.48f else 0.16f
        smoothL += (targetL - smoothL) * coeffL
        smoothR += (targetR - smoothR) * coeffR

        val pkL = if (isPlaying) snapshot.leftPeak else 0f
        val pkR = if (isPlaying) snapshot.rightPeak else 0f
        peakHoldL = if (pkL >= peakHoldL) pkL else max(0f, peakHoldL - 0.018f)
        peakHoldR = if (pkR >= peakHoldR) pkR else max(0f, peakHoldR - 0.018f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(
            title = "Audio Visualizer",
            subtitle = if (isPlaying) "Real post-DSP signal · $formatInfo" else "Standby (paused to save battery)"
        )

        // Mode switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VisualizerMode.entries.forEach { m ->
                val selected = mode == m
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) palette.accent else Color.Transparent)
                        .clickable { onSelectMode(m) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = m.name,
                        color = if (selected) Color(0xFF1A140D) else palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Main visualizer bay (side-by-side stereo VU when width permits!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0E100E))
                .border(1.5.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            val sideBySide = maxWidth >= 460.dp
            when (mode) {
                VisualizerMode.VU -> {
                    if (sideBySide) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnalogVuMeter("CH L", smoothL, peakHoldL, Modifier.weight(1f).height(190.dp))
                            AnalogVuMeter("CH R", smoothR, peakHoldR, Modifier.weight(1f).height(190.dp))
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceEvenly
                        ) {
                            AnalogVuMeter("CH L", smoothL, peakHoldL, Modifier.fillMaxWidth().height(155.dp))
                            AnalogVuMeter("CH R", smoothR, peakHoldR, Modifier.fillMaxWidth().height(155.dp))
                        }
                    }
                }
                VisualizerMode.SPECTRUM -> SpectrumCanvas(
                    bands = snapshot.bands,
                    accent = palette.accent,
                    secondary = palette.accentSecondary,
                    danger = palette.danger
                )
                VisualizerMode.WAVEFORM -> WaveformCanvas(
                    samples = snapshot.waveform,
                    color = palette.accentSecondary,
                    gridColor = palette.border.copy(alpha = 0.35f)
                )
                VisualizerMode.LED -> LedLadderCanvas(
                    bands = snapshot.bands,
                    accent = palette.accent,
                    secondary = palette.accentSecondary,
                    danger = palette.danger
                )
            }
        }

        // Real RMS & Peak dB Readout Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("LEFT RMS ${toDbLabel(smoothL)}", color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("PEAK HOLD ${toDbLabel(peakHoldL)}", color = palette.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("RIGHT RMS ${toDbLabel(smoothR)}", color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("PEAK HOLD ${toDbLabel(peakHoldR)}", color = palette.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun AnalogVuMeter(
    label: String,
    level: Float,
    peakHold: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.lcdBackground)
            .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = palette.lcdText, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Text("VU", color = palette.lcdMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 1.06f
            val radius = minOf(size.width * 0.44f, size.height * 0.90f)

            // Scale arc & overload zone
            for (i in 0..12) {
                val deg = 212f + i * (116f / 12f)
                val rad = deg * PI / 180.0
                val r0 = radius * 0.84f
                val r1 = radius * 0.98f
                drawLine(
                    color = if (i >= 9) palette.danger else palette.lcdText,
                    start = Offset(cx + (cos(rad) * r0).toFloat(), cy + (sin(rad) * r0).toFloat()),
                    end = Offset(cx + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1).toFloat()),
                    strokeWidth = if (i % 3 == 0) 4.2f else 2.2f
                )
            }

            // Peak-hold marker dot/tick
            val peakDeg = 212f + (peakHold.coerceIn(0f, 1f) * 1.25f).coerceIn(0f, 1f) * 116f
            val pRad = peakDeg * PI / 180.0
            drawCircle(
                color = if (peakHold > 0.82f) palette.danger else palette.accent,
                radius = 5.5f,
                center = Offset(cx + (cos(pRad) * radius * 0.90f).toFloat(), cy + (sin(pRad) * radius * 0.90f).toFloat())
            )

            // Main VU needle
            val needleDeg = 212f + (level.coerceIn(0f, 1f) * 1.45f).coerceIn(0f, 1f) * 116f
            val nRad = needleDeg * PI / 180.0
            drawLine(
                color = palette.lcdText,
                start = Offset(cx, cy),
                end = Offset(cx + (cos(nRad) * radius * 0.91f).toFloat(), cy + (sin(nRad) * radius * 0.91f).toFloat()),
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
            drawCircle(color = palette.lcdText, radius = 8.5f, center = Offset(cx, cy))
        }
    }
}

@Composable
private fun SpectrumCanvas(bands: FloatArray, accent: Color, secondary: Color, danger: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val count = bands.size.coerceAtLeast(1)
        val gap = 8f
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
        for (i in 0 until count) {
            val h = (bands[i].coerceIn(0f, 1f) * size.height).coerceAtLeast(6f)
            val color = when {
                bands[i] > 0.82f -> danger
                bands[i] > 0.52f -> accent
                else -> secondary
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barW + gap), size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun WaveformCanvas(samples: FloatArray, color: Color, gridColor: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val midY = size.height * 0.5f
        drawLine(gridColor, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 2f)
        drawLine(gridColor, Offset(0f, size.height * 0.25f), Offset(size.width, size.height * 0.25f), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, size.height * 0.75f), Offset(size.width, size.height * 0.75f), strokeWidth = 1f)
        if (samples.isEmpty()) return@Canvas
        val path = Path()
        val step = size.width / (samples.size - 1).coerceAtLeast(1)
        samples.forEachIndexed { idx, s ->
            val x = idx * step
            val y = midY - s.coerceIn(-1f, 1f) * (size.height * 0.44f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = color, style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}

@Composable
private fun LedLadderCanvas(bands: FloatArray, accent: Color, secondary: Color, danger: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cols = bands.size.coerceAtLeast(1)
        val rows = 14
        val gapX = 6f
        val gapY = 6f
        val cellW = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(4f)
        val cellH = ((size.height - gapY * (rows - 1)) / rows).coerceAtLeast(4f)

        for (c in 0 until cols) {
            val lit = (bands[c].coerceIn(0f, 1f) * rows).toInt()
            for (r in 0 until rows) {
                val rowFromBottom = rows - 1 - r
                val on = rowFromBottom < lit
                val color = when {
                    rowFromBottom >= rows - 2 -> danger
                    rowFromBottom >= rows - 5 -> accent
                    else -> secondary
                }
                drawRoundRect(
                    color = if (on) color else Color(0xFF1E211E),
                    topLeft = Offset(c * (cellW + gapX), r * (cellH + gapY)),
                    size = Size(cellW, cellH),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
    }
}
