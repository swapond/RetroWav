package app.retrowave.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.audio.dsp.AbMode
import app.retrowave.player.ui.theme.LocalRetroPalette

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

@Composable
fun LcdDisplay(
    topLeft: String,
    topRight: String,
    centerCounter: String,
    bottomStatus: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.lcdBackground)
            .border(1.5.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = topLeft,
                color = palette.lcdMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = topRight,
                color = palette.lcdMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = centerCounter,
            color = palette.lcdText,
            fontFamily = FontFamily.Monospace,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp
        )
        Text(
            text = bottomStatus,
            color = palette.lcdText.copy(alpha = 0.85f),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun MiniVuBar(
    leftLevel: Float,
    rightLevel: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF101210))
            .border(1.dp, palette.border, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        val segments = 20
        val gap = 3f
        val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
        val rowH = (size.height - 4f) / 2f

        listOf(leftLevel, rightLevel).forEachIndexed { row, lvl ->
            val litCount = (lvl.coerceIn(0f, 1f) * segments * 1.45f).toInt().coerceIn(0, segments)
            val y = row * (rowH + 4f)
            for (s in 0 until segments) {
                val active = s < litCount
                val segColor = when {
                    s >= 16 -> palette.danger
                    s >= 12 -> palette.accent
                    else -> palette.accentSecondary
                }
                drawRoundRect(
                    color = if (active) segColor else Color(0xFF252825),
                    topLeft = Offset(s * (segW + gap), y),
                    size = Size(segW, rowH),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
            }
        }
    }
}

@Composable
fun AbSwitch(
    abMode: AbMode,
    masterEnabled: Boolean,
    onSelect: (AbMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.chassis)
            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(AbMode.A to "A · ORIG", AbMode.B to "B · RETRO").forEach { (mode, label) ->
            val selected = abMode == mode && (mode == AbMode.A || masterEnabled)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (selected) palette.accent else Color.Transparent)
                    .clickable { onSelect(mode) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .widthIn(min = 56.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) Color(0xFF1A140D) else palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            color = palette.textPrimary,
            fontWeight = FontWeight.Black,
            fontSize = 17.sp,
            letterSpacing = 1.sp
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 12.sp
            )
        }
    }
}
