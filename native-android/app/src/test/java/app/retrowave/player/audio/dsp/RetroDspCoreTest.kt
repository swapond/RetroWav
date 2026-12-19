package app.retrowave.player.audio.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class RetroDspCoreTest {

    @Test
    fun intensityZeroProducesCleanBypass() {
        val settings = DspSettings(
            masterEnabled = true,
            abMode = AbMode.B,
            activePresetId = "radio_1950",
            retroIntensity = 0f,
            params = RetroPresets.BUILT_IN.first { it.id == "radio_1950" }.params
        )
        val resolved = RetroParamResolver.resolve(settings, makeupDbAtFull = 3.8f)
        assertFalse(resolved.retroEngaged)
        assertEquals(20f, resolved.params.highPassHz, 0.5f)
        assertEquals(20000f, resolved.params.lowPassHz, 2f)
        assertEquals(1f, resolved.makeupGain, 0.001f)
    }

    @Test
    fun abModeADisablesRetroEvenAtFullIntensity() {
        val settings = DspSettings(
            masterEnabled = true,
            abMode = AbMode.A,
            activePresetId = "ancient_mono",
            retroIntensity = 100f,
            params = RetroPresets.BUILT_IN.first { it.id == "ancient_mono" }.params
        )
        val resolved = RetroParamResolver.resolve(settings, makeupDbAtFull = 4.8f)
        assertFalse(resolved.retroEngaged)
    }

    @Test
    fun monoPresetFoldsStereoChannelsAtFullIntensity() {
        val radio = RetroPresets.BUILT_IN.first { it.id == "radio_1950" }
        val settings = DspSettings(
            masterEnabled = true,
            abMode = AbMode.B,
            activePresetId = radio.id,
            retroIntensity = 100f,
            params = radio.params.copy(vinylCrackle = 0f, tapeHiss = 0f)
        )
        val resolved = RetroParamResolver.resolve(settings, radio.makeupDb)
        assertTrue(resolved.params.monoMode)
        assertEquals(0f, resolved.params.stereoWidth, 0.01f)

        val core = RetroDspCore()
        core.configure(44100, 2)
        val out = FloatArray(2)
        // Run enough samples for the ~18ms crossfade ramp to settle
        for (i in 0 until 8000) {
            val l = sin(i * 0.08).toFloat() * 0.6f
            val r = -sin(i * 0.03).toFloat() * 0.4f
            core.processFrame(l, r, resolved, out)
        }
        assertTrue("Expected mono fold L==R, got L=${out[0]} R=${out[1]}", abs(out[0] - out[1]) < 0.02f)
    }

    @Test
    fun safetyLimiterPreventsHardClippingOnLoudInput() {
        val cassette = RetroPresets.BUILT_IN.first { it.id == "cassette_1980" }
        val settings = DspSettings(
            masterEnabled = true,
            abMode = AbMode.B,
            activePresetId = cassette.id,
            retroIntensity = 100f,
            params = cassette.params.copy(tapeSaturation = 100f),
            autoLevelMatch = true
        )
        val resolved = RetroParamResolver.resolve(settings, 6f)
        val core = RetroDspCore()
        core.configure(48000, 2)
        val out = FloatArray(2)
        var maxPeak = 0f
        for (i in 0 until 4000) {
            val hot = sin(i * 0.05).toFloat() * 1.4f
            core.processFrame(hot, hot, resolved, out)
            maxPeak = maxOf(maxPeak, abs(out[0]), abs(out[1]))
            assertTrue("Output must be finite", out[0].isFinite() && out[1].isFinite())
        }
        assertTrue("Limiter must keep peak <= 1.0, was $maxPeak", maxPeak <= 1.0f)
    }

    @Test
    fun defaultPresetIs1980sCassetteAt45Percent() {
        val defaults = DspSettings()
        assertEquals("cassette_1980", defaults.activePresetId)
        assertEquals(45f, defaults.retroIntensity, 0.01f)
        assertEquals(AbMode.B, defaults.abMode)
        assertTrue(defaults.autoLevelMatch)
        assertTrue(defaults.params.masterNoiseEnabled)
        assertEquals(32f, defaults.params.analogAtmosphere, 0.01f)
    }

    @Test
    fun masterNoiseOffOrAtmosphereZeroProducesSilenceOnSilentInput() {
        val core = RetroDspCore()
        core.configure(44100, 2)
        val out = FloatArray(2)

        val disabledSettings = DspSettings(
            masterEnabled = true,
            abMode = AbMode.B,
            activePresetId = "ancient_mono",
            retroIntensity = 100f,
            params = RetroPresets.BUILT_IN.first { it.id == "ancient_mono" }.params.copy(
                masterNoiseEnabled = false
            )
        )
        val disabledResolved = RetroParamResolver.resolve(disabledSettings)
        assertEquals(0f, disabledResolved.masterNoiseScale, 0.0001f)
        for (i in 0 until 1000) {
            core.processFrame(0f, 0f, disabledResolved, out, noiseAllowed = true)
        }
        assertEquals(0f, out[0], 0.0001f)
        assertEquals(0f, out[1], 0.0001f)

        val zeroAtmos = disabledSettings.copy(
            params = disabledSettings.params.copy(masterNoiseEnabled = true, analogAtmosphere = 0f)
        )
        val zeroAtmosResolved = RetroParamResolver.resolve(zeroAtmos)
        assertEquals(0f, zeroAtmosResolved.masterNoiseScale, 0.0001f)
        for (i in 0 until 1000) {
            core.processFrame(0f, 0f, zeroAtmosResolved, out, noiseAllowed = true)
        }
        assertEquals(0f, out[0], 0.0001f)
        assertEquals(0f, out[1], 0.0001f)
    }

    @Test
    fun eachAnalogNoiseLayerGeneratesBoundedFiniteOutputOnSilence() {
        val baseParams = RetroParams(
            masterNoiseEnabled = true,
            analogAtmosphere = 80f,
            tapeHissEnabled = false,
            vinylCrackleEnabled = false,
            recordPopsEnabled = false,
            analogHumEnabled = false
        )

        val layers = listOf(
            "tapeHiss" to baseParams.copy(tapeHissEnabled = true, tapeHiss = 75f),
            "vinylCrackle" to baseParams.copy(vinylCrackleEnabled = true, vinylCrackle = 85f),
            "recordPops" to baseParams.copy(recordPopsEnabled = true, recordPops = 100f),
            "hum50Hz" to baseParams.copy(analogHumEnabled = true, analogHum = 80f, humFrequencyHz = 50),
            "hum60Hz" to baseParams.copy(analogHumEnabled = true, analogHum = 80f, humFrequencyHz = 60)
        )

        for ((name, params) in layers) {
            val core = RetroDspCore()
            core.configure(44100, 2)
            val resolved = RetroParamResolver.resolve(
                DspSettings(
                    masterEnabled = true,
                    abMode = AbMode.B,
                    retroIntensity = 100f,
                    params = params
                )
            )
            val out = FloatArray(2)
            var peak = 0f
            val frames = if (name == "recordPops") 110000 else 12000
            for (i in 0 until frames) {
                core.processFrame(0f, 0f, resolved, out, noiseAllowed = true)
                assertTrue("$name output must be finite", out[0].isFinite() && out[1].isFinite())
                peak = maxOf(peak, abs(out[0]), abs(out[1]))
            }
            assertTrue("$name must produce audible noise, got peak=$peak", peak > 0.0005f)
            assertTrue("$name must stay softly bounded (< 0.30), got peak=$peak", peak < 0.30f)
        }
    }

    @Test
    fun noiseFadesSmoothlyToSilenceWhenPaused() {
        val core = RetroDspCore()
        core.configure(44100, 2)
        val resolved = RetroParamResolver.resolve(
            DspSettings(
                masterEnabled = true,
                abMode = AbMode.B,
                retroIntensity = 100f,
                params = RetroParams(
                    masterNoiseEnabled = true,
                    analogAtmosphere = 100f,
                    tapeHissEnabled = true,
                    tapeHiss = 80f,
                    vinylCrackleEnabled = false,
                    recordPopsEnabled = false,
                    analogHumEnabled = true,
                    analogHum = 60f
                )
            )
        )
        val out = FloatArray(2)
        var playingPeak = 0f
        for (i in 0 until 10000) {
            core.processFrame(0f, 0f, resolved, out, noiseAllowed = true)
            if (i > 6000) playingPeak = maxOf(playingPeak, abs(out[0]), abs(out[1]))
        }
        assertTrue("Noise should be active during playback", playingPeak > 0.002f)

        var pausedTailPeak = 0f
        for (i in 0 until 16000) {
            core.processFrame(0f, 0f, resolved, out, noiseAllowed = false)
            if (i > 14000) pausedTailPeak = maxOf(pausedTailPeak, abs(out[0]), abs(out[1]))
        }
        assertTrue("Noise must fade near zero when paused, got $pausedTailPeak", pausedTailPeak < 0.0005f)
    }

    @Test
    fun makeupGainDoesNotDependOnAnalogAtmosphereLevel() {
        val cassette = RetroPresets.BUILT_IN.first { it.id == "cassette_1980" }
        val lowNoise = RetroParamResolver.resolve(
            DspSettings(
                masterEnabled = true,
                abMode = AbMode.B,
                activePresetId = cassette.id,
                retroIntensity = 65f,
                params = cassette.params.copy(analogAtmosphere = 0f, tapeHiss = 0f, analogHum = 0f)
            ),
            makeupDbAtFull = cassette.makeupDb
        )
        val highNoise = RetroParamResolver.resolve(
            DspSettings(
                masterEnabled = true,
                abMode = AbMode.B,
                activePresetId = cassette.id,
                retroIntensity = 65f,
                params = cassette.params.copy(analogAtmosphere = 100f, tapeHiss = 100f, vinylCrackle = 100f)
            ),
            makeupDbAtFull = cassette.makeupDb
        )
        assertEquals(lowNoise.makeupGain, highNoise.makeupGain, 0.00001f)
    }

    @Test
    fun allBuiltInPresetsResolveSafelyWithZeroNaN() {
        val expectedIds = listOf(
            "radio_1950",
            "vinyl_1960",
            "tape_1970",
            "cassette_1980",
            "cd_1990",
            "dreamy_vintage",
            "ancient_mono"
        )
        val actualIds = RetroPresets.BUILT_IN.map { it.id }
        assertTrue("All 7 presets must be present", actualIds.containsAll(expectedIds))

        val core = RetroDspCore()
        core.configure(48000, 2)
        val out = FloatArray(2)
        for (preset in RetroPresets.BUILT_IN) {
            core.reset()
            val resolved = RetroParamResolver.resolve(
                DspSettings(
                    masterEnabled = true,
                    abMode = AbMode.B,
                    activePresetId = preset.id,
                    retroIntensity = 100f,
                    params = preset.params
                ),
                makeupDbAtFull = preset.makeupDb
            )
            for (i in 0 until 2000) {
                val sample = sin(i * 0.04).toFloat() * 0.5f
                core.processFrame(sample, -sample * 0.8f, resolved, out, noiseAllowed = true)
                assertTrue("${preset.id} produced non-finite sample", out[0].isFinite() && out[1].isFinite())
                assertTrue("${preset.id} exceeded safety ceiling", abs(out[0]) <= 1.0f && abs(out[1]) <= 1.0f)
            }
        }
    }
}
