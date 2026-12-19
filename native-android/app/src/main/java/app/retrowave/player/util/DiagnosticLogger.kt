package app.retrowave.player.util

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagnosticEvent(
    val timestampMs: Long,
    val tag: String,
    val message: String,
    val isError: Boolean = false
) {
    fun formattedTime(): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.US)
        return sdf.format(Date(timestampMs))
    }
}

/**
 * Lightweight bounded in-memory ring logger for debugging playback lifecycle,
 * audio focus changes, DSP format negotiation, and errors.
 */
object DiagnosticLogger {
    private const val MAX_EVENTS = 120
    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    @Synchronized
    fun log(tag: String, message: String, isError: Boolean = false) {
        if (isError) {
            Log.e("RetroWave/$tag", message)
        } else {
            Log.d("RetroWave/$tag", message)
        }
        val next = (_events.value + DiagnosticEvent(System.currentTimeMillis(), tag, message, isError))
            .takeLast(MAX_EVENTS)
        _events.value = next
    }

    @Synchronized
    fun clear() {
        _events.value = emptyList()
    }
}
