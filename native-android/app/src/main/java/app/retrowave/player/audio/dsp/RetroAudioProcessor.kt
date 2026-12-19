package app.retrowave.player.audio.dsp

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import app.retrowave.player.util.DiagnosticLogger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure Kotlin real-time DSP core running on ExoPlayer's audio rendering thread
 * (and directly unit-testable on the JVM).
 *
 * Includes the 4 independent analog noise layers:
 *   A. Cassette Tape Hiss (soft broadband pink-ish noise with analog HF roll-off)
 *   B. Vinyl Crackle (organic fine surface texture & platter rumble)
 *   C. Analog Record Pops (infrequent randomized soft transient impulses)
 *   D. Analog Hum (subtle 50Hz or 60Hz vintage equipment hum)
 *
 * Zero heap allocations occur inside [processFrame] once configured.
 */
class RetroDspCore {

    private var sampleRate: Float = 44100f
    private var channels: Int = 2

    // Music filter bank (per channel: 0=L, 1=R)
    private val hpfA = Array(2) { BiquadFilter() }
    private val hpfB = Array(2) { BiquadFilter() }
    private val lpfA = Array(2) { BiquadFilter() }
    private val lpfB = Array(2) { BiquadFilter() }
    private val bassShelf = Array(2) { BiquadFilter() }
    private val warmthPeak = Array(2) { BiquadFilter() }
    private val speakerPeak = Array(2) { BiquadFilter() }
    private val trebleShelf = Array(2) { BiquadFilter() }

    // Dedicated analog noise shaping filters
    private val hissLpFilter = Array(2) { BiquadFilter() }
    private val hissHpFilter = Array(2) { BiquadFilter() }
    private val crackleHpFilter = Array(2) { BiquadFilter() }

    // Dynamics state
    private var compEnv = 0f
    private var limiterEnv = 0f

    // Click-free parameter smoothing
    private var wetMix = 0f
    private var wetCoeff = 0.002f
    private var noiseFadeCoeff = 0.001f

    private var smoothNoiseMaster = 0f
    private var smoothHissGain = 0f
    private var smoothCrackleGain = 0f
    private var smoothPopsGain = 0f
    private var smoothHumGain = 0f

    // Cached filter params
    private var cachedHpf = -1f
    private var cachedLpf = -1f
    private var cachedBass = -999f
    private var cachedWarmth = -999f
    private var cachedSpkFreq = -1f
    private var cachedSpkDb = -999f
    private var cachedSpkQ = -1f
    private var cachedTreble = -999f

    // Bit & sample-rate crusher state
    private var crushCounter = 0
    private var heldL = 0f
    private var heldR = 0f
    private var prevCrushL = 0f
    private var prevCrushR = 0f

    // Ring-buffer fractional-delay Wow & Flutter
    private var delayBufferL = FloatArray(4096)
    private var delayBufferR = FloatArray(4096)
    private var delayWritePos = 0
    private var lfoPhaseWow = 0.0
    private var lfoPhaseFlutter1 = 0.0
    private var lfoPhaseFlutter2 = 0.0

    // Warm damped stereo ambience comb tail
    private var ambBufL = FloatArray(8192)
    private var ambBufR = FloatArray(9012)
    private var ambPosL = 0
    private var ambPosR = 0
    private var ambLpL = 0f
    private var ambLpR = 0f

    // Fast lock-free PRNG & noise generator states
    private var rngState: Int = 0x5EED1234
    private val pinkB = Array(2) { FloatArray(7) }
    private val rumble = FloatArray(2)
    private val lastDust = FloatArray(2)

    // Layer C: Analog Record Pops (soft decaying transient envelope per channel)
    private val popEnv = FloatArray(2)
    private val popSign = FloatArray(2)
    private var popCooldownSamples = 18000

    // Layer D: Analog Hum oscillator phase (50Hz or 60Hz)
    private var humPhase = 0.0

    fun configure(sampleRateHz: Int, channelCount: Int) {
        sampleRate = sampleRateHz.coerceAtLeast(8000).toFloat()
        channels = channelCount.coerceIn(1, 2)

        // ~18ms A/B crossfade & ~35ms noise fade for click-free toggling/pausing
        wetCoeff = (1f - exp(-1.0 / (sampleRate * 0.018))).toFloat()
        noiseFadeCoeff = (1f - exp(-1.0 / (sampleRate * 0.035))).toFloat()

        val delayLen = max(2048, nextPow2((sampleRate * 0.07f).toInt()))
        if (delayBufferL.size != delayLen) {
            delayBufferL = FloatArray(delayLen)
            delayBufferR = FloatArray(delayLen)
        }

        val ambLenL = max(1024, (sampleRate * 0.141f).toInt())
        val ambLenR = max(1024, (sampleRate * 0.173f).toInt())
        if (ambBufL.size != ambLenL) ambBufL = FloatArray(ambLenL)
        if (ambBufR.size != ambLenR) ambBufR = FloatArray(ambLenR)

        // Analog tape hiss contour: gentle low cut + softened HF roll-off (~7.2kHz)
        for (ch in 0..1) {
            hissHpFilter[ch].setHighPass(sampleRate, 480f, 0.65f)
            hissLpFilter[ch].setLowPass(sampleRate, 7200f, 0.62f)
            crackleHpFilter[ch].setHighPass(sampleRate, 260f, 0.707f)
        }

        invalidateCoeffCache()
        reset()
    }

    private fun invalidateCoeffCache() {
        cachedHpf = -1f
        cachedLpf = -1f
        cachedBass = -999f
        cachedWarmth = -999f
        cachedSpkFreq = -1f
        cachedSpkDb = -999f
        cachedSpkQ = -1f
        cachedTreble = -999f
    }

    fun reset() {
        for (ch in 0..1) {
            hpfA[ch].reset()
            hpfB[ch].reset()
            lpfA[ch].reset()
            lpfB[ch].reset()
            bassShelf[ch].reset()
            warmthPeak[ch].reset()
            speakerPeak[ch].reset()
            trebleShelf[ch].reset()
            hissHpFilter[ch].reset()
            hissLpFilter[ch].reset()
            crackleHpFilter[ch].reset()
            pinkB[ch].fill(0f)
            rumble[ch] = 0f
            lastDust[ch] = 0f
            popEnv[ch] = 0f
            popSign[ch] = 1f
        }
        delayBufferL.fill(0f)
        delayBufferR.fill(0f)
        ambBufL.fill(0f)
        ambBufR.fill(0f)
        delayWritePos = 0
        ambPosL = 0
        ambPosR = 0
        ambLpL = 0f
        ambLpR = 0f
        compEnv = 0f
        limiterEnv = 0f
        crushCounter = 0
        heldL = 0f
        heldR = 0f
        prevCrushL = 0f
        prevCrushR = 0f
        humPhase = 0.0
        popCooldownSamples = (sampleRate * 0.4f).toInt()
        smoothNoiseMaster = 0f
        smoothHissGain = 0f
        smoothCrackleGain = 0f
        smoothPopsGain = 0f
        smoothHumGain = 0f
    }

    private fun updateFilterCoefficients(p: RetroParams) {
        val hpf = p.highPassHz.coerceIn(20f, min(1200f, sampleRate * 0.4f))
        if (abs(hpf - cachedHpf) > 0.5f) {
            cachedHpf = hpf
            for (ch in 0..1) {
                hpfA[ch].setHighPass(sampleRate, hpf, 0.707f)
                hpfB[ch].setHighPass(sampleRate, hpf, 0.707f)
            }
        }
        val lpf = p.lowPassHz.coerceIn(1200f, min(20000f, sampleRate * 0.48f))
        if (abs(lpf - cachedLpf) > 2f) {
            cachedLpf = lpf
            for (ch in 0..1) {
                lpfA[ch].setLowPass(sampleRate, lpf, 0.707f)
                lpfB[ch].setLowPass(sampleRate, lpf, 0.707f)
            }
        }
        val bassCutDb = -(p.bassReduction / 100f) * 14f
        if (abs(bassCutDb - cachedBass) > 0.05f) {
            cachedBass = bassCutDb
            for (ch in 0..1) bassShelf[ch].setLowShelf(sampleRate, 95f, bassCutDb)
        }
        val warmthDb = (p.warmth / 100f) * 7.5f
        if (abs(warmthDb - cachedWarmth) > 0.05f) {
            cachedWarmth = warmthDb
            for (ch in 0..1) warmthPeak[ch].setPeaking(sampleRate, 250f, 0.85f, warmthDb)
        }
        val spkFreq = p.speakerPeakFreq.coerceIn(500f, min(3800f, sampleRate * 0.42f))
        if (abs(spkFreq - cachedSpkFreq) > 1f || abs(p.speakerPeakDb - cachedSpkDb) > 0.05f || abs(p.speakerPeakQ - cachedSpkQ) > 0.02f) {
            cachedSpkFreq = spkFreq
            cachedSpkDb = p.speakerPeakDb
            cachedSpkQ = p.speakerPeakQ
            for (ch in 0..1) speakerPeak[ch].setPeaking(sampleRate, spkFreq, p.speakerPeakQ, p.speakerPeakDb)
        }
        val trebleCutDb = -(p.trebleReduction / 100f) * 13f
        if (abs(trebleCutDb - cachedTreble) > 0.05f) {
            cachedTreble = trebleCutDb
            for (ch in 0..1) trebleShelf[ch].setHighShelf(sampleRate, 4600f, trebleCutDb)
        }
    }

    /**
     * Processes one stereo frame (or duplicated mono frame) in-place with zero allocations.
     * [noiseAllowed] smoothly fades noise to silence when playback is paused/stopped.
     */
    fun processFrame(
        inL: Float,
        inR: Float,
        resolved: ResolvedRetroParams,
        outFrame: FloatArray,
        noiseAllowed: Boolean = true
    ) {
        val targetWet = if (resolved.retroEngaged) 1f else 0f
        wetMix += (targetWet - wetMix) * wetCoeff

        // Fast bypass when completely clean & crossfade finished
        if (!resolved.retroEngaged && wetMix < 0.0002f) {
            wetMix = 0f
            smoothNoiseMaster *= (1f - noiseFadeCoeff)
            outFrame[0] = softLimit(inL)
            outFrame[1] = softLimit(inR)
            return
        }

        val p = resolved.params
        updateFilterCoefficients(p)

        // Slight headroom trim before filters & harmonic saturation
        var l = inL * 0.88f
        var r = inR * 0.88f

        // 1. Cascaded High-Pass & Low-Pass Bandwidth Filters
        l = lpfB[0].process(lpfA[0].process(hpfB[0].process(hpfA[0].process(l))))
        r = lpfB[1].process(lpfA[1].process(hpfB[1].process(hpfA[1].process(r))))

        // 2. 4-Band Parametric EQ
        l = trebleShelf[0].process(speakerPeak[0].process(warmthPeak[0].process(bassShelf[0].process(l))))
        r = trebleShelf[1].process(speakerPeak[1].process(warmthPeak[1].process(bassShelf[1].process(r))))

        // 3. Asymmetric Soft-Clip Harmonic Saturation
        val satNorm = p.tapeSaturation / 100f
        if (satNorm > 0.01f) {
            val drive = 1f + satNorm * 5.8f
            val invNorm = 1f / tanh(drive.toDouble()).toFloat().coerceAtLeast(0.001f)
            val biasL = l + 0.055f * satNorm * l * l
            val biasR = r + 0.055f * satNorm * r * r
            val satComp = 1f - satNorm * 0.16f
            l = tanh((drive * biasL).toDouble()).toFloat() * invNorm * satComp
            r = tanh((drive * biasR).toDouble()).toFloat() * invNorm * satComp
        }

        // 4. Optional Bit-Depth & Sample-Rate Crusher (1990s Lo-Fi)
        if (p.bitDepth < 16 || p.sampleRateCrush > 1 || p.digitalColor > 1f) {
            val down = p.sampleRateCrush.coerceIn(1, 12)
            if (crushCounter <= 0) {
                val levels = (1 shl (p.bitDepth.coerceIn(4, 16) - 1)).toFloat()
                heldL = floor(l * levels + 0.5f) / levels
                heldR = floor(r * levels + 0.5f) / levels
                crushCounter = down
            }
            crushCounter--
            val edge = (p.digitalColor / 100f) * 0.22f
            val outCL = heldL + (heldL - prevCrushL) * edge
            val outCR = heldR + (heldR - prevCrushR) * edge
            prevCrushL = heldL
            prevCrushR = heldR
            l = outCL
            r = outCR
        }

        // 5. Analog Tape Compression
        val compNorm = p.compression / 100f
        if (compNorm > 0.02f) {
            val peak = max(abs(l), abs(r))
            val coeff = if (peak > compEnv) 0.0028f else 0.00018f
            compEnv += (peak - compEnv) * coeff
            val thresholdLin = 10.0.pow((-2.0 - compNorm * 22.0) / 20.0).toFloat()
            if (compEnv > thresholdLin) {
                val ratio = 1f + compNorm * 4.8f
                val over = compEnv / thresholdLin
                val gain = over.toDouble().pow((1.0 / ratio) - 1.0).toFloat()
                l *= gain
                r *= gain
            }
        }

        // 6. Ring-Buffer Fractional-Delay Wow & Flutter
        val wowNorm = p.wow / 100f
        val flutNorm = p.flutter / 100f
        if (wowNorm > 0.01f || flutNorm > 0.01f) {
            val mask = delayBufferL.size - 1
            delayBufferL[delayWritePos] = l
            delayBufferR[delayWritePos] = r

            lfoPhaseWow += (2.0 * PI * 0.38) / sampleRate
            lfoPhaseFlutter1 += (2.0 * PI * 5.6) / sampleRate
            lfoPhaseFlutter2 += (2.0 * PI * 8.1) / sampleRate
            if (lfoPhaseWow > 2.0 * PI) lfoPhaseWow -= 2.0 * PI
            if (lfoPhaseFlutter1 > 2.0 * PI) lfoPhaseFlutter1 -= 2.0 * PI
            if (lfoPhaseFlutter2 > 2.0 * PI) lfoPhaseFlutter2 -= 2.0 * PI

            val baseDelay = sampleRate * 0.012f
            val wowDepthSamples = wowNorm * sampleRate * 0.0075f
            val flutDepthSamples = flutNorm * sampleRate * 0.0014f
            val modOffset =
                (sin(lfoPhaseWow) * wowDepthSamples +
                    (sin(lfoPhaseFlutter1) * 0.7 + sin(lfoPhaseFlutter2) * 0.3) * flutDepthSamples).toFloat()
            val delaySamples = (baseDelay + modOffset).coerceIn(1f, (delayBufferL.size - 4).toFloat())

            val readPos = delayWritePos - delaySamples
            val idx0 = floor(readPos).toInt()
            val frac = readPos - idx0
            val i0 = idx0 and mask
            val i1 = (idx0 + 1) and mask

            l = delayBufferL[i0] + (delayBufferL[i1] - delayBufferL[i0]) * frac
            r = delayBufferR[i0] + (delayBufferR[i1] - delayBufferR[i0]) * frac
            delayWritePos = (delayWritePos + 1) and mask
        }

        // 7. M/S Stereo Width & Strict Mono Matrix
        val widthRatio = if (p.monoMode) 0f else (p.stereoWidth / 100f).coerceIn(0f, 2f)
        val mid = 0.5f * (l + r)
        val side = 0.5f * (l - r)
        val midGain = if (widthRatio > 1.25f) 0.92f else if (widthRatio == 0f) 1.04f else 1f
        l = mid * midGain + side * widthRatio
        r = mid * midGain - side * widthRatio

        // 8. Warm Damped Stereo Ambience
        val ambLevel = (p.ambience / 100f) * 0.34f
        if (ambLevel > 0.004f) {
            val dL = ambBufL[ambPosL]
            val dR = ambBufR[ambPosR]
            ambLpL = ambLpL * 0.68f + dL * 0.32f
            ambLpR = ambLpR * 0.68f + dR * 0.32f
            ambBufL[ambPosL] = (l + ambLpR * 0.52f).coerceIn(-2f, 2f)
            ambBufR[ambPosR] = (r + ambLpL * 0.52f).coerceIn(-2f, 2f)
            ambPosL++
            if (ambPosL >= ambBufL.size) ambPosL = 0
            ambPosR++
            if (ambPosR >= ambBufR.size) ambPosR = 0
            l += ambLpL * ambLevel
            r += ambLpR * ambLevel
        }

        // 9. Loudness Auto Makeup Gain (music ONLY — never scaled by noise)
        l *= resolved.makeupGain
        r *= resolved.makeupGain

        // 10. Four Independent Real-Time Analog Static Noise Layers (click-free smoothed)
        val targetMaster = if (noiseAllowed) resolved.masterNoiseScale else 0f
        smoothNoiseMaster += (targetMaster - smoothNoiseMaster) * noiseFadeCoeff
        smoothHissGain += ((p.tapeHiss / 100f) * 0.085f - smoothHissGain) * noiseFadeCoeff
        smoothCrackleGain += ((p.vinylCrackle / 100f) * 0.14f - smoothCrackleGain) * noiseFadeCoeff
        smoothPopsGain += ((p.recordPops / 100f) * 0.18f - smoothPopsGain) * noiseFadeCoeff
        smoothHumGain += ((p.analogHum / 100f) * 0.024f - smoothHumGain) * noiseFadeCoeff

        if (smoothNoiseMaster > 0.0004f) {
            var nL = 0f
            var nR = 0f

            // A. Cassette Tape Hiss (filtered pink-ish broadband bed)
            if (smoothHissGain > 0.0002f) {
                val hL = hissLpFilter[0].process(hissHpFilter[0].process(nextPink(0)))
                val hR = hissLpFilter[1].process(hissHpFilter[1].process(nextPink(1)))
                nL += hL * smoothHissGain
                nR += hR * smoothHissGain
            }

            // B. Vinyl Crackle (subtle fine surface texture + faint platter rumble)
            if (smoothCrackleGain > 0.0002f) {
                val cL = crackleHpFilter[0].process(nextVinylCrackle(0))
                val cR = crackleHpFilter[1].process(nextVinylCrackle(1))
                nL += cL * smoothCrackleGain
                nR += cR * smoothCrackleGain
            }

            // C. Analog Record Pops (infrequent randomized soft transient impulses)
            if (smoothPopsGain > 0.0002f) {
                updateRecordPops(p.recordPops)
                nL += popEnv[0] * popSign[0] * smoothPopsGain
                nR += popEnv[1] * popSign[1] * smoothPopsGain
            }

            // D. Analog Equipment Hum (50Hz or 60Hz fundamental + subtle harmonics)
            if (smoothHumGain > 0.0001f) {
                val humFreq = if (p.humFrequencyHz == 50) 50.0 else 60.0
                humPhase += (2.0 * PI * humFreq) / sampleRate
                if (humPhase > 2.0 * PI) humPhase -= 2.0 * PI
                val humSample = (
                    sin(humPhase) * 0.72 +
                        sin(humPhase * 2.0) * 0.22 +
                        sin(humPhase * 3.0) * 0.06
                    ).toFloat() * smoothHumGain
                nL += humSample
                nR += humSample
            }

            // Hard safety clamp on noise bus so noise never overpowers music
            val mixedNoiseL = (nL * smoothNoiseMaster).coerceIn(-0.22f, 0.22f)
            val mixedNoiseR = (nR * smoothNoiseMaster).coerceIn(-0.22f, 0.22f)
            l += mixedNoiseL
            r += mixedNoiseR
        }

        // 11. Click-Free A/B Crossfade & Safety Ceiling Limiter
        val mixedL = inL * (1f - wetMix) + l * wetMix
        val mixedR = inR * (1f - wetMix) + r * wetMix

        outFrame[0] = softLimit(mixedL)
        outFrame[1] = softLimit(mixedR)
    }

    private fun updateRecordPops(popIntensityPercent: Float) {
        // Decay active pop impulses with warm exponential tail (~3-5 ms)
        popEnv[0] *= 0.968f
        popEnv[1] *= 0.968f
        if (popEnv[0] < 0.0005f) popEnv[0] = 0f
        if (popEnv[1] < 0.0005f) popEnv[1] = 0f

        popCooldownSamples--
        if (popCooldownSamples <= 0) {
            val intensity = (popIntensityPercent / 100f).coerceIn(0f, 1f)
            // Randomize spacing between 0.35s and 2.8s depending on intensity — never repetitive
            val minGap = (sampleRate * (0.65f - intensity * 0.30f)).toInt().coerceAtLeast(4000)
            val maxGap = (sampleRate * (3.2f - intensity * 1.6f)).toInt().coerceAtLeast(minGap + 4000)
            popCooldownSamples = minGap + (nextUniform01() * (maxGap - minGap)).toInt()

            val amp = 0.28f + nextUniform01() * 0.55f
            val channelPick = nextUniform01()
            if (channelPick < 0.42f) {
                popEnv[0] = amp
                popSign[0] = if (nextWhite() >= 0f) 1f else -1f
            } else if (channelPick < 0.84f) {
                popEnv[1] = amp
                popSign[1] = if (nextWhite() >= 0f) 1f else -1f
            } else {
                // Occasional correlated dust tick across both channels
                popEnv[0] = amp * 0.85f
                popEnv[1] = amp * 0.72f
                popSign[0] = if (nextWhite() >= 0f) 1f else -1f
                popSign[1] = popSign[0]
            }
        }
    }

    private fun softLimit(x: Float): Float {
        val ax = abs(x)
        if (ax > limiterEnv) {
            limiterEnv += (ax - limiterEnv) * 0.18f
        } else {
            limiterEnv += (ax - limiterEnv) * 0.0005f
        }
        val ceiling = 0.94f
        val scaled = if (limiterEnv > ceiling) x * (ceiling / limiterEnv) else x
        return when {
            scaled > 0.98f -> 0.98f + 0.019f * tanh(((scaled - 0.98f) * 8f).toDouble()).toFloat()
            scaled < -0.98f -> -0.98f + 0.019f * tanh(((scaled + 0.98f) * 8f).toDouble()).toFloat()
            else -> scaled
        }
    }

    private fun nextWhite(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return (x.toFloat() / Int.MAX_VALUE.toFloat()).coerceIn(-1f, 1f)
    }

    private fun nextUniform01(): Float = (nextWhite() + 1f) * 0.5f

    private fun nextPink(ch: Int): Float {
        val w = nextWhite()
        val b = pinkB[ch]
        b[0] = 0.99886f * b[0] + w * 0.0555179f
        b[1] = 0.99332f * b[1] + w * 0.0750759f
        b[2] = 0.96900f * b[2] + w * 0.1538520f
        b[3] = 0.86650f * b[3] + w * 0.3104856f
        b[4] = 0.55000f * b[4] + w * 0.5329522f
        b[5] = -0.7616f * b[5] - w * 0.0168980f
        val pink = (b[0] + b[1] + b[2] + b[3] + b[4] + b[5] + b[6] + w * 0.5362f) * 0.08f
        b[6] = w * 0.115926f
        return pink * 0.70f + w * 0.07f
    }

    private fun nextVinylCrackle(ch: Int): Float {
        val w = nextWhite()
        rumble[ch] = rumble[ch] * 0.995f + w * 0.010f
        var dust = w * 0.014f
        val r = nextUniform01()
        // Organic fine crackles without harsh repetitive clicking
        if (r > 0.9989f) {
            dust += nextWhite() * (0.20f + nextUniform01() * 0.25f)
        } else if (r > 0.9972f) {
            dust += nextWhite() * 0.11f
        }
        val out = dust * 0.68f + lastDust[ch] * 0.32f + rumble[ch]
        lastDust[ch] = dust
        return out.coerceIn(-0.65f, 0.65f)
    }

    private fun nextPow2(n: Int): Int {
        var p = 1
        while (p < n) p = p shl 1
        return p
    }
}

/**
 * Standard Direct Form I Audio EQ Cookbook biquad filter.
 */
class BiquadFilter {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var x1 = 0f
    private var x2 = 0f
    private var y1 = 0f
    private var y2 = 0f

    fun reset() {
        x1 = 0f; x2 = 0f; y1 = 0f; y2 = 0f
    }

    fun process(x: Float): Float {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1; x1 = x
        y2 = y1; y1 = if (y.isFinite()) y else 0f
        return y1
    }

    fun setHighPass(fs: Float, freq: Float, q: Float) {
        val w0 = 2.0 * PI * (freq / fs)
        val cosW = cos(w0)
        val alpha = sin(w0) / (2.0 * max(0.1f, q))
        val a0 = 1.0 + alpha
        b0 = ((1.0 + cosW) / 2.0 / a0).toFloat()
        b1 = (-(1.0 + cosW) / a0).toFloat()
        b2 = ((1.0 + cosW) / 2.0 / a0).toFloat()
        a1 = (-2.0 * cosW / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun setLowPass(fs: Float, freq: Float, q: Float) {
        val w0 = 2.0 * PI * (freq / fs)
        val cosW = cos(w0)
        val alpha = sin(w0) / (2.0 * max(0.1f, q))
        val a0 = 1.0 + alpha
        b0 = ((1.0 - cosW) / 2.0 / a0).toFloat()
        b1 = ((1.0 - cosW) / a0).toFloat()
        b2 = ((1.0 - cosW) / 2.0 / a0).toFloat()
        a1 = (-2.0 * cosW / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun setPeaking(fs: Float, freq: Float, q: Float, gainDb: Float) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * (freq / fs)
        val cosW = cos(w0)
        val alpha = sin(w0) / (2.0 * max(0.1f, q))
        val a0 = 1.0 + alpha / a
        b0 = ((1.0 + alpha * a) / a0).toFloat()
        b1 = (-2.0 * cosW / a0).toFloat()
        b2 = ((1.0 - alpha * a) / a0).toFloat()
        a1 = (-2.0 * cosW / a0).toFloat()
        a2 = ((1.0 - alpha / a) / a0).toFloat()
    }

    fun setLowShelf(fs: Float, freq: Float, gainDb: Float) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * (freq / fs)
        val cosW = cos(w0)
        val sinW = sin(w0)
        val alpha = sinW / 2.0 * sqrt(2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha) / a0).toFloat()
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW) / a0).toFloat()
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha) / a0).toFloat()
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW) / a0).toFloat()
        a2 = (((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha) / a0).toFloat()
    }

    fun setHighShelf(fs: Float, freq: Float, gainDb: Float) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * (freq / fs)
        val cosW = cos(w0)
        val sinW = sin(w0)
        val alpha = sinW / 2.0 * sqrt(2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha) / a0).toFloat()
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW) / a0).toFloat()
        b2 = (a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha) / a0).toFloat()
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW) / a0).toFloat()
        a2 = (((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha) / a0).toFloat()
    }
}

/**
 * Media3 [BaseAudioProcessor] running strictly on ExoPlayer's audio rendering thread.
 * Supports 16-bit PCM and Float PCM (mono/stereo) with lock-free atomic updates
 * and smooth noise fade-out when paused.
 */
@OptIn(UnstableApi::class)
class RetroAudioProcessor : BaseAudioProcessor() {

    private val core = RetroDspCore()
    private val resolvedRef = AtomicReference(
        RetroParamResolver.resolve(DspSettings(), RetroPresets.defaultPreset.makeupDb)
    )
    private val isPlayingRef = AtomicBoolean(true)
    private val outFrame = FloatArray(2)
    private val waveformBuf = FloatArray(64)
    private val bandAccum = FloatArray(16)
    private val bandsBuf = FloatArray(16)
    private val formatInfo = AtomicReference("Not available")
    private val bypassCount = AtomicInteger(0)

    private var activeEncoding = C.ENCODING_INVALID
    private var activeChannels = 0
    private var activeSampleRate = 0

    private var visFrameCounter = 0
    private var sumSqL = 0f
    private var sumSqR = 0f
    private var peakL = 0f
    private var peakR = 0f
    private var waveIdx = 0
    private var prevMono = 0f
    private var bandLp = FloatArray(4)

    fun updateSettings(settings: DspSettings, makeupDbAtFull: Float) {
        resolvedRef.set(RetroParamResolver.resolve(settings, makeupDbAtFull))
    }

    fun setPlaybackActive(active: Boolean) {
        isPlayingRef.set(active)
    }

    fun getActiveFormatInfo(): String = formatInfo.get()

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val supportedEncoding = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val supportedChannels = inputAudioFormat.channelCount in 1..2

        if (!supportedEncoding || !supportedChannels) {
            val msg = "Bypassed unsupported format: ${inputAudioFormat.sampleRate}Hz ${inputAudioFormat.channelCount}ch enc=${inputAudioFormat.encoding}"
            formatInfo.set(msg)
            bypassCount.incrementAndGet()
            DiagnosticLogger.log("DSP", msg)
            throw UnhandledAudioFormatException(inputAudioFormat)
        }

        activeEncoding = inputAudioFormat.encoding
        activeChannels = inputAudioFormat.channelCount
        activeSampleRate = inputAudioFormat.sampleRate
        core.configure(activeSampleRate, activeChannels)
        bandLp = FloatArray(4)

        val encLabel = if (activeEncoding == C.ENCODING_PCM_FLOAT) "PCM-Float" else "PCM-16"
        val info = "${activeSampleRate / 1000f} kHz · ${activeChannels}ch · $encLabel"
        formatInfo.set(info)
        DiagnosticLogger.log("DSP", "Configured real-time DSP + 4-layer Analog Noise ($info)")
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        inputBuffer.order(ByteOrder.nativeOrder())
        outputBuffer.order(ByteOrder.nativeOrder())

        val resolved = resolvedRef.get()
        val noiseAllowed = isPlayingRef.get()
        val visEnabled = VisualizerFrameBuffer.isEnabled()

        if (activeEncoding == C.ENCODING_PCM_16BIT) {
            val bytesPerFrame = activeChannels * 2
            val frames = remaining / bytesPerFrame
            val inv32768 = 1f / 32768f

            for (i in 0 until frames) {
                val l = inputBuffer.short * inv32768
                val r = if (activeChannels == 2) inputBuffer.short * inv32768 else l

                core.processFrame(l, r, resolved, outFrame, noiseAllowed)
                if (visEnabled) accumulateVisualizer(outFrame[0], outFrame[1])

                outputBuffer.putShort((outFrame[0].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                if (activeChannels == 2) {
                    outputBuffer.putShort((outFrame[1].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                }
            }
            while (inputBuffer.hasRemaining()) {
                outputBuffer.put(inputBuffer.get())
            }
        } else if (activeEncoding == C.ENCODING_PCM_FLOAT) {
            val bytesPerFrame = activeChannels * 4
            val frames = remaining / bytesPerFrame

            for (i in 0 until frames) {
                val l = inputBuffer.float
                val r = if (activeChannels == 2) inputBuffer.float else l

                core.processFrame(l, r, resolved, outFrame, noiseAllowed)
                if (visEnabled) accumulateVisualizer(outFrame[0], outFrame[1])

                outputBuffer.putFloat(outFrame[0].coerceIn(-1f, 1f))
                if (activeChannels == 2) {
                    outputBuffer.putFloat(outFrame[1].coerceIn(-1f, 1f))
                }
            }
            while (inputBuffer.hasRemaining()) {
                outputBuffer.put(inputBuffer.get())
            }
        } else {
            outputBuffer.put(inputBuffer)
        }

        outputBuffer.flip()
    }

    private fun accumulateVisualizer(l: Float, r: Float) {
        sumSqL += l * l
        sumSqR += r * r
        val al = abs(l)
        val ar = abs(r)
        if (al > peakL) peakL = al
        if (ar > peakR) peakR = ar

        val mono = 0.5f * (l + r)
        bandLp[0] += (mono - bandLp[0]) * 0.015f
        bandLp[1] += (mono - bandLp[1]) * 0.06f
        bandLp[2] += (mono - bandLp[2]) * 0.22f
        bandLp[3] += (mono - bandLp[3]) * 0.55f

        val sub = abs(bandLp[0])
        val lowMid = abs(bandLp[1] - bandLp[0])
        val mid = abs(bandLp[2] - bandLp[1])
        val highMid = abs(bandLp[3] - bandLp[2])
        val air = abs(mono - prevMono)
        prevMono = mono

        bandAccum[0] += sub * 1.4f
        bandAccum[1] += sub * 1.25f
        bandAccum[2] += sub * 0.9f + lowMid * 0.35f
        bandAccum[3] += lowMid * 1.35f
        bandAccum[4] += lowMid * 1.2f
        bandAccum[5] += lowMid * 0.7f + mid * 0.5f
        bandAccum[6] += mid * 1.15f
        bandAccum[7] += mid * 1.3f
        bandAccum[8] += mid * 1.05f + highMid * 0.35f
        bandAccum[9] += highMid * 1.3f
        bandAccum[10] += highMid * 1.25f
        bandAccum[11] += highMid * 0.9f + air * 0.35f
        bandAccum[12] += air * 1.1f
        bandAccum[13] += air * 1.3f
        bandAccum[14] += air * 1.15f
        bandAccum[15] += air * 0.95f

        visFrameCounter++
        if (visFrameCounter % 16 == 0 && waveIdx < waveformBuf.size) {
            waveformBuf[waveIdx++] = mono
        }

        val publishStride = max(512, activeSampleRate / 30)
        if (visFrameCounter >= publishStride) {
            val inv = 1f / visFrameCounter
            val rmsL = sqrt(sumSqL * inv).coerceIn(0f, 1f)
            val rmsR = sqrt(sumSqR * inv).coerceIn(0f, 1f)
            for (b in 0 until 16) {
                bandsBuf[b] = (bandAccum[b] * inv * 3.4f).coerceIn(0f, 1f)
                bandAccum[b] = 0f
            }
            VisualizerFrameBuffer.publish(
                leftRms = rmsL,
                rightRms = rmsR,
                leftPeak = peakL.coerceIn(0f, 1f),
                rightPeak = peakR.coerceIn(0f, 1f),
                waveform = waveformBuf,
                bands = bandsBuf
            )
            sumSqL = 0f
            sumSqR = 0f
            peakL = 0f
            peakR = 0f
            waveIdx = 0
            visFrameCounter = 0
        }
    }

    override fun onFlush() {
        core.reset()
        sumSqL = 0f; sumSqR = 0f; peakL = 0f; peakR = 0f
        waveIdx = 0; visFrameCounter = 0
    }

    override fun onReset() {
        core.reset()
        activeEncoding = C.ENCODING_INVALID
        activeChannels = 0
        activeSampleRate = 0
        formatInfo.set("Not available")
    }
}
