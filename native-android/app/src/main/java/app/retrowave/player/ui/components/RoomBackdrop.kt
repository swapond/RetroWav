package app.retrowave.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.retrowave.player.audio.dsp.RoomAtmosphere
import app.retrowave.player.ui.theme.LocalRetroPalette
import kotlin.math.sin

/**
 * Procedural cozy 1970s/1980s listening room backdrop.
 * Purely visual — NEVER mixes environmental rain or room noise into the music stream.
 * Decorative animations automatically pause when [animationsEnabled] is false (battery/reduced motion).
 */
@Composable
fun RoomBackdrop(
    atmosphere: RoomAtmosphere,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalRetroPalette.current

    // Gentle lamp breathing / rain drift phase (only animated when explicitly enabled)
    val drift = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "roomAmbience")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (atmosphere == RoomAtmosphere.RAINY_WINDOW) 2600 else 6800,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "roomPhase"
        )
        phase
    } else 0f

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Base room wall tone blended softly with active hardware theme
            val (topTone, glowColor, woodTone, glowStrength) = when (atmosphere) {
                RoomAtmosphere.WARM_EVENING -> Quad(
                    palette.chassis,
                    Color(0xFFFFA94D),
                    Color(0xFF3E291A),
                    0.16f + (if (animationsEnabled) sin(drift * Math.PI * 2).toFloat() * 0.015f else 0f)
                )
                RoomAtmosphere.RAINY_WINDOW -> Quad(
                    Color(0xFF101518),
                    Color(0xFF8AA8BA),
                    Color(0xFF28221D),
                    0.12f
                )
                RoomAtmosphere.VINTAGE_STUDY -> Quad(
                    Color(0xFF181410),
                    Color(0xFFE09A43),
                    Color(0xFF47301E),
                    0.17f
                )
                RoomAtmosphere.MIDNIGHT_LISTENING -> Quad(
                    Color(0xFF0C0D10),
                    palette.accent,
                    Color(0xFF1E1A17),
                    0.09f
                )
                RoomAtmosphere.COZY_BEDROOM -> Quad(
                    Color(0xFF191513),
                    Color(0xFFF2A064),
                    Color(0xFF3F2B20),
                    0.15f
                )
            }

            // Room base gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(topTone, palette.chassis)
                ),
                size = size
            )

            // Warm tungsten overhead lamp halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = glowStrength), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.14f),
                    radius = maxOf(w, h) * 0.62f
                ),
                radius = maxOf(w, h) * 0.62f,
                center = Offset(w * 0.5f, h * 0.14f)
            )

            // Subtle side bookshelf speaker silhouette trim for depth
            val panelW = w * 0.045f
            drawRect(
                color = woodTone.copy(alpha = if (palette.isLight) 0.16f else 0.32f),
                topLeft = Offset(0f, 0f),
                size = Size(panelW, h)
            )
            drawRect(
                color = woodTone.copy(alpha = if (palette.isLight) 0.16f else 0.32f),
                topLeft = Offset(w - panelW, 0f),
                size = Size(panelW, h)
            )

            // Subtle wood-shelf grain lines along lower listening console edge
            val shelfTop = h * 0.72f
            drawLine(
                color = woodTone.copy(alpha = 0.42f),
                start = Offset(0f, shelfTop),
                end = Offset(w, shelfTop),
                strokeWidth = 3f
            )
            for (i in 0..5) {
                val y = shelfTop + 26f + i * 38f
                if (y < h) {
                    drawLine(
                        color = woodTone.copy(alpha = 0.10f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.6f
                    )
                }
            }

            // Rainy Window visual-only rain droplets on glass (soft & faint, never noisy)
            if (atmosphere == RoomAtmosphere.RAINY_WINDOW) {
                val dropCount = 22
                for (i in 0 until dropCount) {
                    val x = ((i * 73 % 100) / 100f) * w
                    val baseY = ((i * 41 % 100) / 100f) * h
                    val y = (baseY + drift * h) % h
                    val len = 14f + (i % 4) * 10f
                    drawLine(
                        color = Color(0xFFB5CFDE).copy(alpha = 0.12f),
                        start = Offset(x, y),
                        end = Offset(x - 3f, y + len),
                        strokeWidth = 1.5f
                    )
                }
            }
        }
        content()
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
