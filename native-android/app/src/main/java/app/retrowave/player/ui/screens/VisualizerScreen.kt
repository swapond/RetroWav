package app.retrowave.player.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import kotlin.math.sin

@Composable
fun VisualizerScreen(
    mode: VisualizerMode,
    snapshot: VisualizerSnapshot,
    isPlaying: Boolean,
    formatInfo: String,
    onSelectMode: (VisualizerMode) -> Unit
) {
    val palette = LocalRetroPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Audio Visualizer",
            subtitle = if (isPlaying) "Live post-DSP signal · $formatInfo" else "Standby (pauses automatically in background)"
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

        // Main visualizer bay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0E100E))
                .border(1.5.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            when (mode) {
                VisualizerMode.VU -> AnalogVuPair(
                    left = if (isPlaying) snapshot.leftRms else 0f,
                    right = if (isPlaying) snapshot.rightRms else 0f
                )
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "L RMS: ${(snapshot.leftRms * 100).toInt()}%  PEAK: ${(snapshot.leftPeak * 100).toInt()}%",
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
            Text(
                text = "R RMS: ${(snapshot.rightRms * 100).toInt()}%  PEAK: ${(snapshot.rightPeak * 100).toInt()}%",
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun AnalogVuPair(left: Float, right: Float) {
    val palette = LocalRetroPalette.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        listOf("CH L" to left, "CH R" to right).forEach { (label, level) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.lcdBackground)
                    .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Text(label, color = palette.lcdText, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 1.08f
                    val radius = minOf(size.width * 0.44f, size.height * 0.92f)
                    // Scale arc ticks
                    for (i in 0..10) {
                        val deg = 215f + i * 11f
                        val rad = deg * PI / 180.0
                        val r0 = radius * 0.85f
                        val r1 = radius * 0.98f
                        drawLine(
                            color = if (i >= 8) palette.danger else palette.lcdText,
                            start = Offset(cx + (cos(rad) * r0).toFloat(), cy + (sin(rad) * r0).toFloat()),
                            end = Offset(cx + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1).toFloat()),
                            strokeWidth = if (i % 2 == 0) 4f else 2f
                        )
                    }
                    // Needle
                    val needleDeg = 215f + (level.coerceIn(0f, 1f) * 1.45f).coerceIn(0f, 1f) * 110f
                    val nRad = needleDeg * PI / 180.0
                    drawLine(
                        color = palette.lcdText,
                        start = Offset(cx, cy),
                        end = Offset(cx + (cos(nRad) * radius * 0.92f).toFloat(), cy + (sin(nRad) * radius * 0.92f).toFloat()),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = palette.lcdText, radius = 8f, center = Offset(cx, cy))
                }
            }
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
