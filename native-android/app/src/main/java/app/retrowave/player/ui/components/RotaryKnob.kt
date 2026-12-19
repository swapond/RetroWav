package app.retrowave.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.ui.theme.LocalRetroPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Physical-style analog rotary knob modeled after 1970s–1980s hi-fi hardware.
 * Uses smooth vertical drag (standard pro-audio interaction) so one-thumb
 * tuning on phones is precise, plus optional double-tap reset and haptic detents.
 */
@Composable
fun RotaryKnob(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    onValueChange: (Float) -> Unit,
    defaultValue: Float? = null,
    size: Dp = 64.dp,
    hapticsEnabled: Boolean = true,
    active: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    val haptics = LocalHapticFeedback.current
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val norm = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var lastDetent by remember { mutableIntStateOf((norm * 16).roundToInt()) }

    val startAngle = 135f
    val sweepAngle = 270f
    val pointerAngle = startAngle + norm * sweepAngle

    Column(
        modifier = modifier.widthIn(min = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .pointerInput(valueRange, defaultValue) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (defaultValue != null) {
                                latestOnChange(defaultValue.coerceIn(valueRange.start, valueRange.endInclusive))
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    )
                }
                .pointerInput(valueRange) {
                    detectVerticalDragGestures(
                        onDragStart = { dragAccum = latestValue },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val deltaNorm = -dragAmount / 170f
                            val nextVal = (dragAccum + deltaNorm * span)
                                .coerceIn(valueRange.start, valueRange.endInclusive)
                            dragAccum = nextVal
                            val detent = (((nextVal - valueRange.start) / span) * 16f).roundToInt()
                            if (detent != lastDetent) {
                                lastDetent = detent
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            latestOnChange(nextVal)
                        }
                    )
                }
        ) {
            val radius = this.size.minDimension * 0.5f
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val tickInner = radius * 0.78f
            val tickOuter = radius * 0.94f

            // Radial hardware scale ticks
            for (i in 0..10) {
                val deg = startAngle + i * (sweepAngle / 10f)
                val rad = deg * PI / 180.0
                val lit = (i / 10f) <= norm + 0.01f && active
                drawLine(
                    color = if (lit) palette.accent else palette.border,
                    start = Offset(center.x + (cos(rad) * tickInner).toFloat(), center.y + (sin(rad) * tickInner).toFloat()),
                    end = Offset(center.x + (cos(rad) * tickOuter).toFloat(), center.y + (sin(rad) * tickOuter).toFloat()),
                    strokeWidth = if (i % 5 == 0) 3.2f else 2f,
                    cap = StrokeCap.Round
                )
            }

            // Recessed bezel ring
            val capRadius = radius * 0.68f
            drawCircle(
                color = Color(0xFF0E0F0E),
                radius = capRadius + 2.5f,
                center = center
            )

            // Brushed dial cap with subtle top-lit sheen
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.panelElevated,
                        palette.reelShell
                    ),
                    startY = center.y - capRadius,
                    endY = center.y + capRadius
                ),
                radius = capRadius,
                center = center
            )
            drawCircle(
                color = if (active) palette.border.copy(alpha = 0.9f) else palette.border.copy(alpha = 0.4f),
                radius = capRadius,
                center = center,
                style = Stroke(width = 1.6f)
            )

            // Physical notch indicator needle
            val pRad = pointerAngle * PI / 180.0
            drawLine(
                color = if (active) palette.accent else palette.textMuted,
                start = Offset(
                    center.x + (cos(pRad) * capRadius * 0.25f).toFloat(),
                    center.y + (sin(pRad) * capRadius * 0.25f).toFloat()
                ),
                end = Offset(
                    center.x + (cos(pRad) * capRadius * 0.86f).toFloat(),
                    center.y + (sin(pRad) * capRadius * 0.86f).toFloat()
                ),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
        }

        Text(
            text = label.uppercase(),
            color = palette.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = valueText,
            color = if (active) palette.textPrimary else palette.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
