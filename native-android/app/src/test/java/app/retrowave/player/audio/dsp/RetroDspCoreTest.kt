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
    fun defaultPresetIs1980sCassetteAt50Percent() {
        val defaults = DspSettings()
        assertEquals("cassette_1980", defaults.activePresetId)
        assertEquals(50f, defaults.retroIntensity, 0.01f)
        assertEquals(AbMode.B, defaults.abMode)
        assertTrue(defaults.autoLevelMatch)
    }
}
