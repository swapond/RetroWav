package app.retrowave.player.audio.dsp

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class VisualizerSnapshot(
    val leftRms: Float = 0f,
    val rightRms: Float = 0f,
    val leftPeak: Float = 0f,
    val rightPeak: Float = 0f,
    val waveform: FloatArray = FloatArray(64),
    val bands: FloatArray = FloatArray(16)
) {
    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
}

/**
 * Lock-free audio-to-UI visualizer bridge. The audio processor only fills
 * snapshots when [enabled] is true (UI in foreground), keeping screen-off
 * CPU usage near zero.
 */
object VisualizerFrameBuffer {
    private val enabled = AtomicBoolean(false)
    private val snapshot = AtomicReference(VisualizerSnapshot())

    fun setEnabled(active: Boolean) {
        enabled.set(active)
        if (!active) {
            snapshot.set(VisualizerSnapshot())
        }
    }

    fun isEnabled(): Boolean = enabled.get()

    fun publish(
        leftRms: Float,
        rightRms: Float,
        leftPeak: Float,
        rightPeak: Float,
        waveform: FloatArray,
        bands: FloatArray
    ) {
        if (!enabled.get()) return
        snapshot.set(
            VisualizerSnapshot(
                leftRms = leftRms,
                rightRms = rightRms,
                leftPeak = leftPeak,
                rightPeak = rightPeak,
                waveform = waveform.copyOf(),
                bands = bands.copyOf()
            )
        )
    }

    fun read(): VisualizerSnapshot = snapshot.get()
}
