package app.retrowave.player.audio.dsp

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class AbMode {
    A, // Original Clean Signal
    B  // Retro Processed Signal
}

enum class HardwareTheme(val id: String, val displayName: String, val subtitle: String) {
    WALKMAN("walkman", "Walkman Classic", "Charcoal body, amber keys, matte green LCD"),
    SILVER("silver", "Silver Hi-Fi", "Brushed aluminum faceplate, emerald LCD"),
    NEON("neon", "80s Neon", "Obsidian deck, amber & phosphor cyan meters"),
    CREAM("cream", "Vintage Cream", "Warm parchment casing, walnut legends");

    companion object {
        fun fromId(id: String): HardwareTheme =
            entries.firstOrNull { it.id == id } ?: WALKMAN
    }
}

enum class RepeatMode { OFF, ALL, ONE }

enum class VisualizerMode { VU, SPECTRUM, WAVEFORM, LED }

enum class LibrarySort { RECENT, TITLE, ARTIST }

/**
 * Full real-time multi-stage Retro Audio parameter vector.
 */
@Serializable
data class RetroParams(
    // Tone & Bandwidth
    val highPassHz: Float = 20f,        // 20..800 Hz
    val lowPassHz: Float = 20000f,      // 1800..20000 Hz
    val warmth: Float = 0f,             // 0..100 (low-mid 250 Hz analog fullness)
    val bassReduction: Float = 0f,      // 0..100 (cuts sub/low shelf at 95 Hz)
    val trebleReduction: Float = 0f,    // 0..100 (cuts high shelf at 4.6 kHz)
    val speakerPeakFreq: Float = 1400f, // 600..3200 Hz (vintage cone/horn resonance)
    val speakerPeakDb: Float = 0f,      // 0..10 dB
    val speakerPeakQ: Float = 1.2f,     // 0.5..3.2

    // Coloration & Dynamics
    val tapeSaturation: Float = 0f,     // 0..100 (harmonic soft-clipping drive)
    val compression: Float = 0f,        // 0..100 (analog tape/optical compression)
    val bitDepth: Int = 16,             // 4..16 bits (16 = clean)
    val sampleRateCrush: Int = 1,       // 1..12 downsample factor (1 = clean)
    val digitalColor: Float = 0f,       // 0..100 (subtle early DAC HF edge)

    // Motion & Space
    val wow: Float = 0f,                // 0..100 (slow capstan drift)
    val flutter: Float = 0f,            // 0..100 (fast pinch-roller warble)
    val monoMode: Boolean = false,      // force strict mono
    val stereoWidth: Float = 100f,      // 0..200 (%) 0 = mono, 100 = natural, 200 = wide
    val ambience: Float = 0f,           // 0..100 (dreamy stereo room/plate tail)

    // Noise Layers
    val vinylCrackle: Float = 0f,       // 0..100
    val tapeHiss: Float = 0f,           // 0..100
    val noiseIntensity: Float = 100f    // 0..100 master noise multiplier
)

data class RetroPreset(
    val id: String,
    val code: String,
    val name: String,
    val shortName: String,
    val era: String,
    val description: String,
    val makeupDb: Float,
    val params: RetroParams,
    val isCustom: Boolean = false
)

data class DspSettings(
    val masterEnabled: Boolean = true,
    val abMode: AbMode = AbMode.B,
    val activePresetId: String = RetroPresets.DEFAULT_PRESET_ID,
    val retroIntensity: Float = 50f,
    val params: RetroParams = RetroPresets.defaultPreset.params,
    val autoLevelMatch: Boolean = true
)

data class ResolvedRetroParams(
    val params: RetroParams,
    val makeupGain: Float,
    val retroEngaged: Boolean
)

object RetroParamResolver {
    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun logLerp(a: Float, b: Float, t: Float): Float {
        val safeA = max(10f, a)
        val safeB = max(10f, b)
        return (safeA * (safeB / safeA).toDouble().pow(t.toDouble())).toFloat()
    }

    /**
     * Scales target RetroParams smoothly between clean original audio (0%)
     * and full vintage transformation (100%) using logarithmic frequency curves.
     */
    fun resolve(
        settings: DspSettings,
        makeupDbAtFull: Float = 0f
    ): ResolvedRetroParams {
        val t = (settings.retroIntensity / 100f).coerceIn(0f, 1f)
        val target = settings.params
        val engaged = settings.masterEnabled && settings.abMode == AbMode.B && t > 0.001f

        val effective = RetroParams(
            highPassHz = logLerp(20f, target.highPassHz.coerceIn(20f, 1200f), t),
            lowPassHz = logLerp(20000f, target.lowPassHz.coerceIn(1200f, 20000f), t),
            warmth = lerp(0f, target.warmth.coerceIn(0f, 100f), t),
            bassReduction = lerp(0f, target.bassReduction.coerceIn(0f, 100f), t),
            trebleReduction = lerp(0f, target.trebleReduction.coerceIn(0f, 100f), t),
            speakerPeakFreq = target.speakerPeakFreq.coerceIn(500f, 3800f),
            speakerPeakDb = lerp(0f, target.speakerPeakDb.coerceIn(0f, 11f), t),
            speakerPeakQ = target.speakerPeakQ.coerceIn(0.5f, 3.5f),
            tapeSaturation = lerp(0f, target.tapeSaturation.coerceIn(0f, 100f), t),
            compression = lerp(0f, target.compression.coerceIn(0f, 100f), t),
            bitDepth = lerp(16f, target.bitDepth.coerceIn(4, 16).toFloat(), t).roundToInt().coerceIn(4, 16),
            sampleRateCrush = max(1, lerp(1f, target.sampleRateCrush.coerceIn(1, 12).toFloat(), t).roundToInt()),
            digitalColor = lerp(0f, target.digitalColor.coerceIn(0f, 100f), t),
            wow = lerp(0f, target.wow.coerceIn(0f, 100f), t),
            flutter = lerp(0f, target.flutter.coerceIn(0f, 100f), t),
            monoMode = target.monoMode && t >= 0.72f,
            stereoWidth = if (target.monoMode) {
                lerp(100f, 0f, t)
            } else {
                lerp(100f, target.stereoWidth.coerceIn(0f, 200f), t)
            },
            ambience = lerp(0f, target.ambience.coerceIn(0f, 100f), t),
            vinylCrackle = lerp(0f, target.vinylCrackle.coerceIn(0f, 100f), t),
            tapeHiss = lerp(0f, target.tapeHiss.coerceIn(0f, 100f), t),
            noiseIntensity = target.noiseIntensity.coerceIn(0f, 100f)
        )

        val dynamicMakeupDb = if (makeupDbAtFull > 0f) {
            makeupDbAtFull * t
        } else {
            (target.bassReduction * 0.015f + target.trebleReduction * 0.01f + target.compression * 0.012f) * t
        }
        val clampedDb = min(6f, max(-3f, dynamicMakeupDb))
        val makeupGain = if (settings.autoLevelMatch) {
            10.0.pow(clampedDb / 20.0).toFloat()
        } else {
            1f
        }

        return ResolvedRetroParams(
            params = effective,
            makeupGain = makeupGain,
            retroEngaged = engaged
        )
    }
}
