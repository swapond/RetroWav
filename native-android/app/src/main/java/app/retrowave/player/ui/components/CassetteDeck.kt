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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.ui.theme.LocalRetroPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CassetteDeck(
    title: String,
    artist: String,
    formatBadge: String,
    isPlaying: Boolean,
    progress: Float,
    presetLabel: String,
    intensityPercent: Int,
    abActive: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    // Only drive reel rotation when actively playing in the foreground
    val transition = rememberInfiniteTransition(label = "reels")
    val spinAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reelSpin"
    )
    val effectiveAngle = if (isPlaying) spinAngle else 12f
    val clampedProgress = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.reelShell)
            .border(1.5.dp, palette.border, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Cassette top label band
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.accent)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.uppercase(),
                        color = Color(0xFF1A140D),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artist,
                        color = Color(0xFF332619),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatBadge.uppercase(),
                    color = Color(0xFF1A140D),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Reel window
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.panel.copy(alpha = 0.92f))
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val centerY = h * 0.5f
                    val leftX = w * 0.28f
                    val rightX = w * 0.72f

                    // Tape pack diameter tracks playback progress
                    val maxPack = minOf(h * 0.42f, w * 0.145f)
                    val minPack = maxPack * 0.54f
                    val leftPack = maxPack - (maxPack - minPack) * clampedProgress
                    val rightPack = minPack + (maxPack - minPack) * clampedProgress

                    // Outer dark magnetic tape pancake
                    drawCircle(color = Color(0xFF2B221D), radius = leftPack, center = Offset(leftX, centerY))
                    drawCircle(color = Color(0xFF2B221D), radius = rightPack, center = Offset(rightX, centerY))

                    // Subtle tape bridge line
                    drawLine(
                        color = Color(0xFF3E3129),
                        start = Offset(leftX, centerY + leftPack * 0.75f),
                        end = Offset(rightX, centerY + rightPack * 0.75f),
                        strokeWidth = 3f
                    )

                    // Center progress ruler bar
                    val barW = w * 0.20f
                    val barH = h * 0.16f
                    val barLeft = (w - barW) * 0.5f
                    val barTop = centerY - barH * 0.5f
                    drawRoundRect(
                        color = Color(0xFF101110),
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = palette.accent,
                        topLeft = Offset(barLeft + 2f, barTop + 2f),
                        size = Size(((barW - 4f) * clampedProgress).coerceAtLeast(2f), barH - 4f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )

                    // Rotating sprockets
                    val hubRadius = minPack * 0.62f
                    listOf(leftX, rightX).forEach { cx ->
                        drawCircle(
                            color = palette.reelHub,
                            radius = hubRadius,
                            center = Offset(cx, centerY)
                        )
                        drawCircle(
                            color = Color(0xFF171817),
                            radius = hubRadius * 0.52f,
                            center = Offset(cx, centerY)
                        )
                        rotate(degrees = effectiveAngle, pivot = Offset(cx, centerY)) {
                            for (i in 0 until 6) {
                                val rad = (i * 60.0) * PI / 180.0
                                val inner = hubRadius * 0.45f
                                val outer = hubRadius * 0.85f
                                drawLine(
                                    color = Color(0xFF171817),
                                    start = Offset(
                                        cx + (cos(rad) * inner).toFloat(),
                                        centerY + (sin(rad) * inner).toFloat()
                                    ),
                                    end = Offset(
                                        cx + (cos(rad) * outer).toFloat(),
                                        centerY + (sin(rad) * outer).toFloat()
                                    ),
                                    strokeWidth = 4.5f
                                )
                            }
                        }
                        drawCircle(
                            color = palette.accent.copy(alpha = if (isPlaying) 0.9f else 0.35f),
                            radius = 3.5f,
                            center = Offset(cx, centerY)
                        )
                    }

                    // Bottom capstan window frame border
                    drawRoundRect(
                        color = palette.border.copy(alpha = 0.6f),
                        topLeft = Offset(6f, 6f),
                        size = Size(w - 12f, h - 12f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 1.5f)
                    )
                }
            }

            // Bottom legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (abActive) "DSP: $presetLabel · $intensityPercent%" else "DSP: ORIGINAL BYPASS",
                    color = if (abActive) palette.accent else palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "TYPE II CrO₂ · 90",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
        }
    }
}
