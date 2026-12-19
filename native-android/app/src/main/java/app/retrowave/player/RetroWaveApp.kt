package app.retrowave.player

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import app.retrowave.player.audio.controller.PlaybackController
import app.retrowave.player.audio.service.RetroPlaybackService
import app.retrowave.player.util.DiagnosticLogger

class RetroWaveApp : Application() {
    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        playbackController = PlaybackController(this)
        DiagnosticLogger.log("App", "RetroWaveApp initialized (minSdk=26 native Media3)")
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            RetroPlaybackService.NOTIFICATION_CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }
}
