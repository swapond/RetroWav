package app.retrowave.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Brush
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CassetteDeck(
    title: String,
    artist: String,
    albumArtUri: String?,
    formatBadge: String,
    isPlaying: Boolean,
    progress: Float,
    presetLabel: String,
    intensityPercent: Int,
    abActive: Boolean,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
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
    // Respect Reduced Motion preference (freeze reels while keeping accurate tape pack positions)
    val effectiveAngle = if (isPlaying && !reducedMotion) spinAngle else 18f
    val clampedProgress = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.panelElevated, palette.reelShell)
                )
            )
            .border(1.5.dp, palette.border, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Cassette top label band with embedded small album artwork label
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.accent)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CassetteArtwork(
                    artUri = albumArtUri,
                    contentDescription = title,
                    cornerRadius = 3.dp,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    // Bengali & English friendly: mixed-case preserved + smooth marquee when long
                    Text(
                        text = title,
                        color = Color(0xFF1A140D),
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (isPlaying && !reducedMotion) {
                            Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        } else Modifier
                    )
                    Text(
                        text = artist,
                        color = Color(0xFF332619),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "SIDE A",
                        color = Color(0xFF3B2B1C),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = formatBadge.uppercase(),
                        color = Color(0xFF1A140D),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Realistic recessed cassette reel window
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.chassis.copy(alpha = 0.94f))
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val centerY = h * 0.50f
                    val leftX = w * 0.27f
                    val rightX = w * 0.73f

                    // Subtle diagonal glass sheen
                    drawLine(
                        color = Color.White.copy(alpha = 0.04f),
                        start = Offset(w * 0.12f, 0f),
                        end = Offset(w * 0.42f, h),
                        strokeWidth = w * 0.10f
                    )

                    // Corner mounting screws inside bezel
                    val screwR = 4.2f
                    listOf(
                        Offset(12f, 12f),
                        Offset(w - 12f, 12f),
                        Offset(12f, h - 12f),
                        Offset(w - 12f, h - 12f)
                    ).forEach { pos ->
                        drawCircle(Color(0xFF424440), radius = screwR, center = pos)
                        drawLine(
                            Color(0xFF181917),
                            Offset(pos.x - 2.6f, pos.y - 1.4f),
                            Offset(pos.x + 2.6f, pos.y + 1.4f),
                            strokeWidth = 1.4f
                        )
                    }

                    // Dynamic tape pack diameter tracks real song progress
                    val maxPack = minOf(h * 0.43f, w * 0.15f)
                    val minPack = maxPack * 0.53f
                    val leftPack = maxPack - (maxPack - minPack) * clampedProgress
                    val rightPack = minPack + (maxPack - minPack) * clampedProgress

                    // Tape oxide pack rings with subtle sheen
                    drawCircle(color = Color(0xFF281D18), radius = leftPack, center = Offset(leftX, centerY))
                    drawCircle(
                        color = Color(0xFF433229),
                        radius = leftPack * 0.88f,
                        center = Offset(leftX, centerY),
                        style = Stroke(width = 1.6f)
                    )
                    drawCircle(color = Color(0xFF281D18), radius = rightPack, center = Offset(rightX, centerY))
                    drawCircle(
                        color = Color(0xFF433229),
                        radius = rightPack * 0.88f,
                        center = Offset(rightX, centerY),
                        style = Stroke(width = 1.6f)
                    )

                    // Center recessed tape counter window
                    val barW = w * 0.22f
                    val barH = h * 0.20f
                    val barLeft = (w - barW) * 0.5f
                    val barTop = centerY - barH * 0.5f
                    drawRoundRect(
                        color = Color(0xFF0E100E),
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = palette.accent,
                        topLeft = Offset(barLeft + 3f, barTop + 3f),
                        size = Size(((barW - 6f) * clampedProgress).coerceAtLeast(3f), barH - 6f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                    // Tick lines across progress window
                    for (t in 1..4) {
                        val tx = barLeft + (barW * t / 5f)
                        drawLine(
                            color = Color.Black.copy(alpha = 0.55f),
                            start = Offset(tx, barTop + 2f),
                            end = Offset(tx, barTop + barH - 2f),
                            strokeWidth = 1.2f
                        )
                    }

                    // Dual rotating toothed cassette sprockets
                    val hubRadius = minPack * 0.65f
                    listOf(leftX, rightX).forEach { cx ->
                        drawCircle(color = palette.reelHub, radius = hubRadius, center = Offset(cx, centerY))
                        drawCircle(color = Color(0xFF1A1B19), radius = hubRadius * 0.54f, center = Offset(cx, centerY))
                        rotate(degrees = effectiveAngle, pivot = Offset(cx, centerY)) {
                            for (i in 0 until 6) {
                                val rad = (i * 60.0) * PI / 180.0
                                val inner = hubRadius * 0.42f
                                val outer = hubRadius * 0.90f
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
                                    strokeWidth = 4.6f
                                )
                            }
                        }
                        drawCircle(
                            color = if (isPlaying) palette.accent else palette.textMuted.copy(alpha = 0.4f),
                            radius = 3.5f,
                            center = Offset(cx, centerY)
                        )
                    }

                    // Bottom capstan bevel line
                    drawLine(
                        color = palette.border.copy(alpha = 0.55f),
                        start = Offset(w * 0.22f, h - 6f),
                        end = Offset(w * 0.78f, h - 6f),
                        strokeWidth = 3f
                    )
                }
            }

            // Bottom hardware legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (abActive) palette.accent else palette.textMuted.copy(alpha = 0.4f))
                    )
                    Text(
                        text = if (abActive) "$presetLabel · $intensityPercent%" else "ORIGINAL BYPASS",
                        color = if (abActive) palette.accent else palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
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
