package app.retrowave.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.ui.theme.LocalRetroPalette

/**
 * Displays album artwork as a physical vintage vinyl record sleeve
 * with a peeking grooved disc edge. Falls back to the RETRO.WAVE
 * cassette illustration when artwork is absent or fails to load.
 */
@Composable
fun VinylSleeveCard(
    title: String,
    artist: String,
    artUri: String?,
    isPlaying: Boolean = false,
    isActive: Boolean = false,
    animationsEnabled: Boolean = true,
    sleeveSize: Dp = 104.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    val discAngle = if (isPlaying && animationsEnabled) {
        val t = rememberInfiniteTransition(label = "vinylDisc")
        val a by t.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "vinylSpin"
        )
        a
    } else 0f

    Column(
        modifier = modifier
            .width(sleeveSize + 24.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(sleeveSize + 20.dp)
                .height(sleeveSize),
            contentAlignment = Alignment.CenterStart
        ) {
            // Peeking grooved black vinyl record disc
            Canvas(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(sleeveSize * 0.90f)
            ) {
                val r = size.minDimension * 0.5f
                val c = Offset(r, r)
                drawCircle(color = Color(0xFF101010), radius = r, center = c)
                rotate(degrees = discAngle, pivot = c) {
                    listOf(0.86f, 0.76f, 0.65f, 0.54f).forEach { frac ->
                        drawCircle(
                            color = Color(0xFF282828),
                            radius = r * frac,
                            center = c,
                            style = Stroke(width = 1.4f)
                        )
                    }
                    // Warm amber highlight sheen on vinyl
                    drawArc(
                        color = Color.White.copy(alpha = 0.08f),
                        startAngle = -20f,
                        sweepAngle = 52f,
                        useCenter = false,
                        style = Stroke(width = r * 0.28f)
                    )
                    drawCircle(color = palette.accent, radius = r * 0.30f, center = c)
                    drawCircle(color = Color(0xFF141414), radius = r * 0.06f, center = c)
                }
            }

            // Physical cardboard album sleeve with spine shadow
            Box(
                modifier = Modifier
                    .size(sleeveSize)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.reelShell)
                    .border(
                        width = if (isActive) 1.8.dp else 1.dp,
                        color = if (isActive) palette.accent else Color(0xFF5A4331).copy(alpha = 0.55f),
                        shape = RoundedCornerShape(4.dp)
                    )
            ) {
                CassetteArtwork(
                    artUri = artUri,
                    contentDescription = title,
                    cornerRadius = 4.dp,
                    modifier = Modifier.size(sleeveSize)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = title,
            color = if (isActive) palette.accent else palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = artist,
            color = palette.textMuted,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
