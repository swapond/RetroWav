package app.retrowave.player.audio.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.retrowave.player.MainActivity
import app.retrowave.player.R
import app.retrowave.player.audio.dsp.RetroAudioProcessor
import app.retrowave.player.data.prefs.PreferencesRepository
import app.retrowave.player.util.DiagnosticLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Single source of truth for audio playback in RETRO.WAVE.
 *
 * Owns the ONLY ExoPlayer instance in the entire application process,
 * attaches the real-time [RetroAudioProcessor] inside the AudioSink,
 * manages Audio Focus, Bluetooth/Aux becoming-noisy pauses, wake locks,
 * and persistent lock-screen/notification controls via Media3 MediaSession.
 */
@OptIn(UnstableApi::class)
class RetroPlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var audioProcessor: RetroAudioProcessor? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var prefsRepo: PreferencesRepository

    override fun onCreate() {
        super.onCreate()
        prefsRepo = PreferencesRepository(applicationContext)
        DiagnosticLogger.log("Service", "RetroPlaybackService onCreate")

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.notification_channel_name)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_tape)
            }
        setMediaNotificationProvider(notificationProvider)

        val dspProcessor = RetroAudioProcessor()
        audioProcessor = dspProcessor
        DspEngineBridge.attach(dspProcessor)

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(dspProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSkipSilenceEnabled(false)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val label = when (playbackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> "UNKNOWN($playbackState)"
                }
                DspEngineBridge.setEngineState(label)
                DiagnosticLogger.log("Player", "State -> $label")
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                DspEngineBridge.setAudioSessionId(audioSessionId)
                DiagnosticLogger.log("Audio", "AudioSession ID -> $audioSessionId")
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                DspEngineBridge.setPlaybackActive(isPlaying)
                DspEngineBridge.setEngineState(if (isPlaying) "PLAYING" else "READY/PAUSED")
                DiagnosticLogger.log("Player", if (isPlaying) "Playing" else "Paused/Stopped")
                if (!isPlaying) {
                    persistResumePosition(exoPlayer)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val title = mediaItem?.mediaMetadata?.title ?: mediaItem?.mediaId ?: "none"
                DiagnosticLogger.log("Player", "Track -> $title (reason=$reason)")
                persistResumePosition(exoPlayer)
            }

            override fun onTracksChanged(tracks: Tracks) {
                DiagnosticLogger.log("Format", "Active DSP: ${dspProcessor.getActiveFormatInfo()}")
            }

            override fun onPlayerError(error: PlaybackException) {
                DspEngineBridge.setEngineState("ERROR (${error.errorCodeName})")
                DiagnosticLogger.log(
                    "Error",
                    "Playback error (${error.errorCodeName}): ${error.message}",
                    isError = true
                )
            }
        })
        DspEngineBridge.setAudioSessionId(exoPlayer.audioSessionId)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setId("retrowave_primary_session")
            .setSessionActivity(openAppIntent)
            .build()

        player = exoPlayer
        DiagnosticLogger.log("Service", "Single ExoPlayer & MediaSession initialized")
    }

    private fun persistResumePosition(exoPlayer: ExoPlayer) {
        val trackId = exoPlayer.currentMediaItem?.mediaId
        val posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        serviceScope.launch {
            prefsRepo.saveResumeState(trackId, posMs)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = player
        if (p != null) {
            persistResumePosition(p)
            if (!p.playWhenReady || p.mediaItemCount == 0 || p.playbackState == Player.STATE_ENDED) {
                DiagnosticLogger.log("Service", "Task removed while idle; stopping service")
                stopSelf()
            } else {
                DiagnosticLogger.log("Service", "Task removed while playing; continuing background playback")
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        DiagnosticLogger.log("Service", "RetroPlaybackService onDestroy")
        player?.let { persistResumePosition(it) }
        audioProcessor?.let { DspEngineBridge.detach(it) }
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        audioProcessor = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "retrowave_playback_channel"
    }
}
