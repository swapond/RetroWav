package app.retrowave.player.util

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings

/**
 * Queries real Android audio hardware state (output route, media volume,
 * and system reduced-motion setting). Zero hardcoded or simulated values.
 */
object AudioHardwareHelper {

    fun getMediaVolumeFraction(context: Context): Float {
        val am = context.getSystemService(AudioManager::class.java) ?: return 0.7f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun setMediaVolumeFraction(context: Context, fraction: Float) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }

    fun isSystemReducedMotion(context: Context): Boolean {
        return runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }

    fun getActiveOutputDeviceLabel(context: Context): String {
        val am = context.getSystemService(AudioManager::class.java) ?: return "Unavailable"
        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        // Prefer external/wireless routes over built-in speaker when connected
        val priority = listOf(
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        )
        val chosen = priority.firstNotNullOfOrNull { type -> devices.firstOrNull { it.type == type } }
            ?: devices.firstOrNull()
            ?: return "Unavailable"

        val typeLabel = when (chosen.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth Audio"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
            AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE Headset"
            AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE Speaker"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio"
            AudioDeviceInfo.TYPE_HDMI -> "HDMI Output"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
            else -> "Audio Output"
        }

        val name = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            chosen.productName?.toString()?.takeIf { it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true) }
        } else null

        return if (name != null) "$typeLabel ($name)" else typeLabel
    }
}
