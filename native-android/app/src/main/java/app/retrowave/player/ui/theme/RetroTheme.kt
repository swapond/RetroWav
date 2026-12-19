package app.retrowave.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.retrowave.player.audio.dsp.HardwareTheme

@Immutable
data class RetroPalette(
    val chassis: Color,
    val panel: Color,
    val panelElevated: Color,
    val border: Color,
    val accent: Color,
    val accentSecondary: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val lcdBackground: Color,
    val lcdText: Color,
    val lcdMuted: Color,
    val reelShell: Color,
    val reelHub: Color,
    val danger: Color,
    val isLight: Boolean
)

val WalkmanPalette = RetroPalette(
    chassis = Color(0xFF171817),
    panel = Color(0xFF232421),
    panelElevated = Color(0xFF2E302C),
    border = Color(0xFF3E403B),
    accent = Color(0xFFFF9D38),
    accentSecondary = Color(0xFF7FD1AE),
    textPrimary = Color(0xFFECE9DF),
    textMuted = Color(0xFF9B9B90),
    lcdBackground = Color(0xFF8F9E78),
    lcdText = Color(0xFF1B2414),
    lcdMuted = Color(0xFF3F4C33),
    reelShell = Color(0xFF1C1D1B),
    reelHub = Color(0xFFE5DFD2),
    danger = Color(0xFFE85D4A),
    isLight = false
)

val SilverPalette = RetroPalette(
    chassis = Color(0xFFDAD9D2),
    panel = Color(0xFFC7C6BE),
    panelElevated = Color(0xFFE6E5DF),
    border = Color(0xFF9E9F98),
    accent = Color(0xFFC9621A),
    accentSecondary = Color(0xFF3D6F5B),
    textPrimary = Color(0xFF1F211E),
    textMuted = Color(0xFF565852),
    lcdBackground = Color(0xFFA5B98D),
    lcdText = Color(0xFF172210),
    lcdMuted = Color(0xFF425437),
    reelShell = Color(0xFF3A3C38),
    reelHub = Color(0xFFECEAE2),
    danger = Color(0xFFBE3E2C),
    isLight = true
)

val NeonPalette = RetroPalette(
    chassis = Color(0xFF0F1014),
    panel = Color(0xFF181A20),
    panelElevated = Color(0xFF232630),
    border = Color(0xFF353A48),
    accent = Color(0xFFFF8E3C),
    accentSecondary = Color(0xFF64E8DC),
    textPrimary = Color(0xFFF0F2F7),
    textMuted = Color(0xFF8F96A8),
    lcdBackground = Color(0xFF13262A),
    lcdText = Color(0xFF64E8DC),
    lcdMuted = Color(0xFF3A8D8A),
    reelShell = Color(0xFF111318),
    reelHub = Color(0xFFE8EEF5),
    danger = Color(0xFFFF5E78),
    isLight = false
)

val CreamPalette = RetroPalette(
    chassis = Color(0xFFE8DDC3),
    panel = Color(0xFFD7C9AB),
    panelElevated = Color(0xFFF2E9D5),
    border = Color(0xFFB3A280),
    accent = Color(0xFFB85322),
    accentSecondary = Color(0xFF4B6443),
    textPrimary = Color(0xFF2B2218),
    textMuted = Color(0xFF675845),
    lcdBackground = Color(0xFFB8C296),
    lcdText = Color(0xFF1E2616),
    lcdMuted = Color(0xFF4A563C),
    reelShell = Color(0xFF3C3126),
    reelHub = Color(0xFFF5ECD8),
    danger = Color(0xFFA63426),
    isLight = true
)

fun paletteFor(theme: HardwareTheme): RetroPalette = when (theme) {
    HardwareTheme.WALKMAN -> WalkmanPalette
    HardwareTheme.SILVER -> SilverPalette
    HardwareTheme.NEON -> NeonPalette
    HardwareTheme.CREAM -> CreamPalette
}

val LocalRetroPalette = staticCompositionLocalOf { WalkmanPalette }

private val RetroTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 28.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 0.2.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun RetroWaveTheme(
    hardwareTheme: HardwareTheme = HardwareTheme.WALKMAN,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(hardwareTheme)
    val colors = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            secondary = palette.accentSecondary,
            background = palette.chassis,
            surface = palette.panel,
            surfaceVariant = palette.panelElevated,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            outline = palette.border,
            error = palette.danger
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.accentSecondary,
            background = palette.chassis,
            surface = palette.panel,
            surfaceVariant = palette.panelElevated,
            onPrimary = Color(0xFF16130E),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            outline = palette.border,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalRetroPalette provides palette) {
        MaterialTheme(
            colorScheme = colors,
            typography = RetroTypography,
            content = content
        )
    }
}
