package app.retrowave.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.retrowave.player.ui.theme.LocalRetroPalette
import coil.compose.AsyncImage

/**
 * Reliable album artwork renderer that ALWAYS falls back to a consistent
 * RETRO.WAVE cassette illustration when artwork is missing or fails to decode.
 * Never displays unrelated or stale cached art across track rows.
 */
@Composable
fun CassetteArtwork(
    artUri: String?,
    contentDescription: String,
    cornerRadius: Dp = 6.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current
    var failed by remember(artUri) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(palette.reelShell)
            .border(1.dp, palette.border.copy(alpha = 0.75f), RoundedCornerShape(cornerRadius))
    ) {
        if (!artUri.isNullOrBlank() && !failed) {
            AsyncImage(
                model = artUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            MiniCassettePlaceholder(
                accent = palette.accent,
                windowColor = palette.lcdBackground,
                shellColor = palette.panelElevated,
                hubColor = palette.reelHub
            )
        }
    }
}

@Composable
fun MiniCassettePlaceholder(
    accent: Color,
    windowColor: Color,
    shellColor: Color,
    hubColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = w * 0.12f
        val bodyW = w - pad * 2f
        val bodyH = h * 0.62f
        val bodyTop = (h - bodyH) * 0.5f

        drawRoundRect(
            color = shellColor,
            topLeft = Offset(pad, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        // Label stripe
        drawRect(
            color = accent,
            topLeft = Offset(pad + bodyW * 0.07f, bodyTop + bodyH * 0.14f),
            size = Size(bodyW * 0.86f, bodyH * 0.22f)
        )
        // Window
        val winTop = bodyTop + bodyH * 0.44f
        val winH = bodyH * 0.34f
        drawRoundRect(
            color = windowColor,
            topLeft = Offset(pad + bodyW * 0.12f, winTop),
            size = Size(bodyW * 0.76f, winH),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        // Dual tape hubs
        val hubY = winTop + winH * 0.5f
        val hubR = (winH * 0.34f).coerceAtLeast(2f)
        drawCircle(color = Color(0xFF171817), radius = hubR, center = Offset(pad + bodyW * 0.32f, hubY))
        drawCircle(color = hubColor, radius = hubR * 0.46f, center = Offset(pad + bodyW * 0.32f, hubY))
        drawCircle(color = Color(0xFF171817), radius = hubR, center = Offset(pad + bodyW * 0.68f, hubY))
        drawCircle(color = hubColor, radius = hubR * 0.46f, center = Offset(pad + bodyW * 0.68f, hubY))
    }
}
