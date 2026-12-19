package app.retrowave.player.audio.service

import app.retrowave.player.audio.dsp.DspSettings
import app.retrowave.player.audio.dsp.RetroAudioProcessor
import app.retrowave.player.audio.dsp.RetroPresets
import java.util.concurrent.atomic.AtomicReference

/**
 * Process-wide bridge allowing the singleton PlaybackController to push
 * atomic DSP parameter updates directly into the single ExoPlayer's
 * [RetroAudioProcessor] without holding a reference to the Service or ExoPlayer.
 */
object DspEngineBridge {
    private val processorRef = AtomicReference<RetroAudioProcessor?>(null)
    private val lastSettings = AtomicReference(DspSettings())
    private val lastMakeupDb = AtomicReference(RetroPresets.defaultPreset.makeupDb)

    fun attach(processor: RetroAudioProcessor) {
        processorRef.set(processor)
        processor.updateSettings(lastSettings.get(), lastMakeupDb.get())
    }

    fun detach(processor: RetroAudioProcessor) {
        processorRef.compareAndSet(processor, null)
    }

    fun apply(settings: DspSettings, makeupDbAtFull: Float) {
        lastSettings.set(settings)
        lastMakeupDb.set(makeupDbAtFull)
        processorRef.get()?.updateSettings(settings, makeupDbAtFull)
    }

    fun getFormatInfo(): String = processorRef.get()?.getActiveFormatInfo() ?: "Standby"
}
