package app.retrowave.player.audio.service

import app.retrowave.player.audio.dsp.AbMode
import app.retrowave.player.audio.dsp.DspSettings
import app.retrowave.player.audio.dsp.RetroAudioProcessor
import app.retrowave.player.audio.dsp.RetroPresets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Process-wide bridge allowing the singleton PlaybackController to push
 * atomic DSP parameter updates and read REAL live engine diagnostics
 * without holding a reference to the Service or ExoPlayer.
 */
object DspEngineBridge {
    private val processorRef = AtomicReference<RetroAudioProcessor?>(null)
    private val lastSettings = AtomicReference(DspSettings())
    private val lastMakeupDb = AtomicReference(RetroPresets.defaultPreset.makeupDb)
    private val serviceRunning = AtomicBoolean(false)
    private val playbackActive = AtomicBoolean(false)
    private val audioSessionId = AtomicInteger(0)
    private val engineStateLabel = AtomicReference("IDLE")

    fun attach(processor: RetroAudioProcessor) {
        processorRef.set(processor)
        serviceRunning.set(true)
        processor.setPlaybackActive(playbackActive.get())
        processor.updateSettings(lastSettings.get(), lastMakeupDb.get())
    }

    fun detach(processor: RetroAudioProcessor) {
        processorRef.compareAndSet(processor, null)
        serviceRunning.set(false)
        playbackActive.set(false)
        audioSessionId.set(0)
        engineStateLabel.set("STOPPED")
    }

    fun setPlaybackActive(active: Boolean) {
        playbackActive.set(active)
        processorRef.get()?.setPlaybackActive(active)
    }

    fun setAudioSessionId(id: Int) {
        audioSessionId.set(id)
    }

    fun setEngineState(label: String) {
        engineStateLabel.set(label)
    }

    fun apply(settings: DspSettings, makeupDbAtFull: Float) {
        lastSettings.set(settings)
        lastMakeupDb.set(makeupDbAtFull)
        processorRef.get()?.updateSettings(settings, makeupDbAtFull)
    }

    fun getFormatInfo(): String = processorRef.get()?.getActiveFormatInfo() ?: "Not available"
    fun getAudioSessionId(): Int = audioSessionId.get()
    fun isServiceRunning(): Boolean = serviceRunning.get()
    fun getEngineStateLabel(): String = engineStateLabel.get()

    fun getActiveEffectsSummary(): String {
        val dsp = lastSettings.get()
        if (!dsp.masterEnabled || dsp.abMode == AbMode.A || dsp.retroIntensity <= 0.1f) {
            return "Bypassed (Clean Signal)"
        }
        val p = dsp.params
        val stages = mutableListOf<String>()
        if (p.highPassHz > 30f || p.lowPassHz < 18500f) stages.add("EQ/Filters")
        if (p.tapeSaturation > 2f) stages.add("Saturation")
        if (p.compression > 2f) stages.add("Comp")
        if (p.bitDepth < 16 || p.sampleRateCrush > 1) stages.add("${p.bitDepth}b Lo-Fi")
        if (p.wow > 2f || p.flutter > 2f) stages.add("Wow/Flutter")
        if (p.monoMode) stages.add("Mono")
        else if (p.stereoWidth < 95f || p.stereoWidth > 105f) stages.add("Stereo")
        if (p.ambience > 4f) stages.add("Ambience")
        if (p.masterNoiseEnabled && p.analogAtmosphere > 1f) {
            val layers = mutableListOf<String>()
            if (p.tapeHissEnabled && p.tapeHiss > 1f) layers.add("Hiss")
            if (p.vinylCrackleEnabled && p.vinylCrackle > 1f) layers.add("Crackle")
            if (p.recordPopsEnabled && p.recordPops > 1f) layers.add("Pops")
            if (p.analogHumEnabled && p.analogHum > 1f) layers.add("${p.humFrequencyHz}Hz Hum")
            if (layers.isNotEmpty()) stages.add(layers.joinToString("+"))
        }
        return if (stages.isEmpty()) "Warmth Pass" else stages.joinToString(" · ")
    }
}
