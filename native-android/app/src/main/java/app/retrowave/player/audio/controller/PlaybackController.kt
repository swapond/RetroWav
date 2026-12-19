package app.retrowave.player.audio.controller

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.retrowave.player.audio.dsp.AbMode
import app.retrowave.player.audio.dsp.DspSettings
import app.retrowave.player.audio.dsp.HardwareTheme
import app.retrowave.player.audio.dsp.RepeatMode
import app.retrowave.player.audio.dsp.RetroParams
import app.retrowave.player.audio.dsp.RetroPreset
import app.retrowave.player.audio.dsp.RetroPresets
import app.retrowave.player.audio.dsp.RoomAtmosphere
import app.retrowave.player.audio.dsp.VisualizerMode
import app.retrowave.player.audio.service.DspEngineBridge
import app.retrowave.player.audio.service.RetroPlaybackService
import app.retrowave.player.data.db.CustomPresetEntity
import app.retrowave.player.data.db.PlaylistEntity
import app.retrowave.player.data.db.PlaylistTrackCrossRef
import app.retrowave.player.data.db.RetroWaveDatabase
import app.retrowave.player.data.db.TrackEntity
import app.retrowave.player.data.media.MediaStoreScanner
import app.retrowave.player.data.prefs.PlayerPreferences
import app.retrowave.player.data.prefs.PreferencesRepository
import app.retrowave.player.util.DiagnosticLogger
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

data class PlaybackUiState(
    val connected: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentTrackId: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queueIds: List<String> = emptyList(),
    val queueIndex: Int = -1,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1f,
    val sleepTimerMinutesLeft: Int = 0,
    val errorMessage: String? = null,
    val infoBanner: String? = null,
    val isScanning: Boolean = false,
    val activeFormatInfo: String = "Not available",
    val engineStateLabel: String = "IDLE",
    val audioSessionId: Int = 0,
    val serviceRunning: Boolean = false,
    val activeEffectsSummary: String = "Bypassed"
)

/**
 * Centralized singleton PlaybackController.
 * Every Compose screen interacts exclusively with this controller,
 * which communicates with [RetroPlaybackService] through a single MediaController.
 */
class PlaybackController(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val db = RetroWaveDatabase.getInstance(appContext)
    private val prefsRepo = PreferencesRepository(appContext)
    private val scanner = MediaStoreScanner(appContext)
    private val json = Json { ignoreUnknownKeys = true }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepJob: Job? = null
    private var resumeAttempted = false
    private var isConnecting = false

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    val preferences: StateFlow<PlayerPreferences> = prefsRepo.preferencesFlow
        .stateIn(scope, SharingStarted.Eagerly, PlayerPreferences())

    val tracks: StateFlow<List<TrackEntity>> = db.trackDao().observeAll()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val favorites: StateFlow<List<TrackEntity>> = db.trackDao().observeFavorites()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val recentlyPlayed: StateFlow<List<TrackEntity>> = db.trackDao().observeRecentlyPlayed()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = db.playlistDao().observePlaylists()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val playlistCrossRefs: StateFlow<List<PlaylistTrackCrossRef>> = db.playlistDao().observeAllCrossRefs()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val customPresets: StateFlow<List<RetroPreset>> = db.customPresetDao().observeAll()
        .map { list ->
            list.mapNotNull { entity ->
                runCatching {
                    val decoded = json.decodeFromString<RetroParams>(entity.paramsJson)
                    RetroPreset(
                        id = entity.id,
                        code = "★",
                        name = entity.name,
                        shortName = entity.name.take(12),
                        era = entity.era,
                        description = entity.description,
                        makeupDb = entity.makeupDb,
                        params = decoded,
                        isCustom = true
                    )
                }.getOrNull()
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        // Keep DSP bridge synchronized with persisted preferences on startup
        scope.launch {
            preferences.collect { prefs ->
                pushDspToEngine(prefs.dsp)
                mediaController?.let { mc ->
                    val targetRepeat = when (prefs.repeatMode) {
                        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                    }
                    if (mc.repeatMode != targetRepeat) mc.repeatMode = targetRepeat
                    if (mc.shuffleModeEnabled != prefs.shuffle) mc.shuffleModeEnabled = prefs.shuffle
                    if (mc.playbackParameters.speed != prefs.playbackSpeed) {
                        mc.setPlaybackSpeed(prefs.playbackSpeed)
                    }
                }
            }
        }
    }

    fun connect() {
        if (mediaController != null || isConnecting) return
        isConnecting = true
        val token = SessionToken(appContext, ComponentName(appContext, RetroPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future

        future.addListener(
            {
                isConnecting = false
                runCatching { future.get() }
                    .onSuccess { mc ->
                        mediaController = mc
                        attachControllerListener(mc)
                        syncFromController(mc)
                        applySavedSettingsToController(mc)
                        startProgressTicker()
                        attemptRestoreLastTrack(mc)
                        DiagnosticLogger.log("Controller", "Connected to RetroPlaybackService")
                    }
                    .onFailure { err ->
                        DiagnosticLogger.log("Controller", "Connection failed: ${err.message}", isError = true)
                        _playbackState.update { it.copy(errorMessage = "Unable to connect to audio service.") }
                    }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    private fun attachControllerListener(mc: MediaController) {
        mc.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                syncFromController(mc)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncFromController(mc)
                val id = mediaItem?.mediaId
                if (id != null) {
                    scope.launch {
                        db.trackDao().markPlayed(id, System.currentTimeMillis())
                        prefsRepo.saveResumeState(id, mc.currentPosition.coerceAtLeast(0L))
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val msg = "Track could not be played (${error.errorCodeName}). Skipping or pick another file."
                DiagnosticLogger.log("Controller", msg, isError = true)
                _playbackState.update { it.copy(errorMessage = msg, isPlaying = false) }
            }
        })
    }

    private fun applySavedSettingsToController(mc: MediaController) {
        val prefs = preferences.value
        mc.repeatMode = when (prefs.repeatMode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        mc.shuffleModeEnabled = prefs.shuffle
        mc.setPlaybackSpeed(prefs.playbackSpeed)
        pushDspToEngine(prefs.dsp)
    }

    private fun attemptRestoreLastTrack(mc: MediaController) {
        if (resumeAttempted || mc.mediaItemCount > 0) return
        resumeAttempted = true
        scope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            val allTracks = db.trackDao().getAllOnce()
            val target = allTracks.firstOrNull { it.id == prefs.lastTrackId } ?: return@launch
            val items = allTracks.map(::toMediaItem)
            val startIndex = allTracks.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
            mc.setMediaItems(items, startIndex, prefs.lastPositionMs.coerceAtLeast(0L))
            mc.prepare()
            mc.pause()
            syncFromController(mc)
            DiagnosticLogger.log("Controller", "Restored last track '${target.title}' at ${prefs.lastPositionMs}ms")
        }
    }

    private fun syncFromController(mc: MediaController) {
        val queueIds = (0 until mc.mediaItemCount).map { idx -> mc.getMediaItemAt(idx).mediaId }
        val repeat = when (mc.repeatMode) {
            Player.REPEAT_MODE_OFF -> RepeatMode.OFF
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.ALL
        }
        _playbackState.update {
            it.copy(
                connected = true,
                isPlaying = mc.isPlaying,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                currentTrackId = mc.currentMediaItem?.mediaId,
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                durationMs = mc.duration.takeIf { d -> d > 0L } ?: 0L,
                queueIds = queueIds,
                queueIndex = mc.currentMediaItemIndex,
                repeatMode = repeat,
                shuffleEnabled = mc.shuffleModeEnabled,
                playbackSpeed = mc.playbackParameters.speed,
                activeFormatInfo = DspEngineBridge.getFormatInfo(),
                engineStateLabel = DspEngineBridge.getEngineStateLabel(),
                audioSessionId = DspEngineBridge.getAudioSessionId(),
                serviceRunning = DspEngineBridge.isServiceRunning(),
                activeEffectsSummary = DspEngineBridge.getActiveEffectsSummary()
            )
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var tick = 0
            while (isActive) {
                val mc = mediaController
                if (mc != null && mc.isPlaying) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { d -> d > 0L } ?: 0L
                    _playbackState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            activeFormatInfo = DspEngineBridge.getFormatInfo(),
                            engineStateLabel = DspEngineBridge.getEngineStateLabel(),
                            audioSessionId = DspEngineBridge.getAudioSessionId(),
                            serviceRunning = DspEngineBridge.isServiceRunning(),
                            activeEffectsSummary = DspEngineBridge.getActiveEffectsSummary()
                        )
                    }
                    if (++tick % 10 == 0) {
                        prefsRepo.saveResumeState(mc.currentMediaItem?.mediaId, pos)
                    }
                }
                delay(250L)
            }
        }
    }

    private fun toMediaItem(track: TrackEntity): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .apply {
                track.albumArtUri?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(track.contentUri))
            .setMediaMetadata(meta)
            .build()
    }

    // ---- Transport Actions (idempotent on single ExoPlayer) ----

    fun playTrack(track: TrackEntity, queueContext: List<TrackEntity> = tracks.value) {
        val mc = mediaController ?: run { connect(); return }
        val activeQueue = if (queueContext.isNotEmpty()) queueContext else listOf(track)
        val index = activeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        mc.setMediaItems(activeQueue.map(::toMediaItem), index, 0L)
        mc.prepare()
        mc.play()
        _playbackState.update { it.copy(errorMessage = null) }
        scope.launch { db.trackDao().markPlayed(track.id, System.currentTimeMillis()) }
    }

    fun togglePlayPause() {
        val mc = mediaController ?: run { connect(); return }
        if (mc.mediaItemCount == 0) {
            val first = tracks.value.firstOrNull()
            if (first != null) playTrack(first, tracks.value)
            return
        }
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_IDLE) mc.prepare()
            if (mc.playbackState == Player.STATE_ENDED) mc.seekTo(0L)
            mc.play()
        }
    }

    fun stopPlayback() {
        val mc = mediaController ?: return
        mc.pause()
        mc.seekTo(0L)
        syncFromController(mc)
    }

    fun skipNext() {
        val mc = mediaController ?: return
        if (mc.hasNextMediaItem()) {
            mc.seekToNextMediaItem()
            mc.play()
        }
    }

    fun skipPrevious() {
        val mc = mediaController ?: return
        if (mc.currentPosition > 3500L) {
            mc.seekTo(0L)
        } else if (mc.hasPreviousMediaItem()) {
            mc.seekToPreviousMediaItem()
            mc.play()
        } else {
            mc.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val mc = mediaController ?: return
        val maxDur = mc.duration.takeIf { it > 0L } ?: positionMs
        val clamped = positionMs.coerceIn(0L, maxDur)
        mc.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun playNext(track: TrackEntity) {
        val mc = mediaController ?: return
        if (mc.mediaItemCount == 0) {
            playTrack(track, listOf(track))
            return
        }
        val insertIndex = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
        mc.addMediaItem(insertIndex, toMediaItem(track))
        showInfo("Queued next: ${track.title}")
    }

    fun addToQueue(track: TrackEntity) {
        val mc = mediaController ?: return
        if (mc.mediaItemCount == 0) {
            playTrack(track, listOf(track))
            return
        }
        mc.addMediaItem(toMediaItem(track))
        showInfo("Added to queue: ${track.title}")
    }

    // ---- Library & Playlists ----

    fun scanDeviceMusic() {
        if (_playbackState.value.isScanning) return
        scope.launch {
            _playbackState.update { it.copy(isScanning = true, errorMessage = null) }
            val scanned = scanner.scanDeviceMusic()
            if (scanned.isNotEmpty()) {
                db.trackDao().insertAllIgnore(scanned)
                showInfo("Library synced: ${scanned.size} track(s) found.")
            } else {
                showInfo("No local audio files found in MediaStore.")
            }
            _playbackState.update { it.copy(isScanning = false) }
        }
    }

    fun importSafFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            _playbackState.update { it.copy(isScanning = true, errorMessage = null) }
            val imported = scanner.importSafUris(uris)
            if (imported.isNotEmpty()) {
                db.trackDao().insertAllIgnore(imported)
                showInfo("Imported ${imported.size} audio file(s).")
            } else {
                showInfo("Could not import the selected file(s).")
            }
            _playbackState.update { it.copy(isScanning = false) }
        }
    }

    fun toggleFavorite(track: TrackEntity) {
        scope.launch { db.trackDao().setFavorite(track.id, !track.isFavorite) }
    }

    fun deleteTrack(track: TrackEntity) {
        scope.launch {
            db.trackDao().deleteById(track.id)
            showInfo("Removed ${track.title} from library.")
        }
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            db.playlistDao().upsertPlaylist(
                PlaylistEntity(
                    id = "pl_${UUID.randomUUID().toString().take(8)}",
                    name = trimmed,
                    createdAt = System.currentTimeMillis()
                )
            )
            showInfo("Created playlist \"$trimmed\".")
        }
    }

    fun renamePlaylist(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        scope.launch { db.playlistDao().renamePlaylist(id, trimmed) }
    }

    fun deletePlaylist(id: String) {
        scope.launch { db.playlistDao().deletePlaylist(id) }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        scope.launch {
            val nextPos = (db.playlistDao().maxPosition(playlistId) ?: -1) + 1
            db.playlistDao().insertCrossRef(PlaylistTrackCrossRef(playlistId, trackId, nextPos))
            showInfo("Added track to playlist.")
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        scope.launch { db.playlistDao().removeTrackFromPlaylist(playlistId, trackId) }
    }

    // ---- DSP Controls (Live Atomic Updates + DataStore Persist) ----

    private fun pushDspToEngine(dsp: DspSettings) {
        val preset = RetroPresets.findById(dsp.activePresetId, customPresets.value)
        val makeupDb = preset?.makeupDb ?: 0f
        DspEngineBridge.apply(dsp, makeupDb)
    }

    fun updateDsp(transform: (DspSettings) -> DspSettings) {
        val next = transform(preferences.value.dsp)
        pushDspToEngine(next)
        scope.launch { prefsRepo.saveDsp(next) }
    }

    fun selectPreset(preset: RetroPreset) {
        updateDsp {
            it.copy(
                activePresetId = preset.id,
                params = preset.params,
                abMode = AbMode.B,
                masterEnabled = true
            )
        }
    }

    fun setRetroIntensity(percent: Float) {
        updateDsp { it.copy(retroIntensity = percent.coerceIn(0f, 100f)) }
    }

    fun setAbMode(mode: AbMode) {
        updateDsp { it.copy(abMode = mode) }
    }

    fun toggleMasterDsp() {
        updateDsp { it.copy(masterEnabled = !it.masterEnabled) }
    }

    fun toggleAutoLevelMatch() {
        updateDsp { it.copy(autoLevelMatch = !it.autoLevelMatch) }
    }

    fun resetActivePreset() {
        val current = preferences.value.dsp
        val preset = RetroPresets.findById(current.activePresetId, customPresets.value) ?: RetroPresets.defaultPreset
        updateDsp { it.copy(params = preset.params, retroIntensity = 45f, masterEnabled = true, abMode = AbMode.B) }
        showInfo("Reset ${preset.shortName} to defaults (45%).")
    }

    fun saveCustomPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val dsp = preferences.value.dsp
        val entity = CustomPresetEntity(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            era = "Custom",
            description = "Saved from Custom Sound Studio",
            makeupDb = 1.6f,
            paramsJson = json.encodeToString(RetroParams.serializer(), dsp.params),
            createdAt = System.currentTimeMillis()
        )
        scope.launch {
            db.customPresetDao().upsert(entity)
            showInfo("Saved preset \"$trimmed\".")
        }
    }

    fun renameCustomPreset(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            db.customPresetDao().renameById(id, trimmed)
            showInfo("Renamed preset to \"$trimmed\".")
        }
    }

    fun deleteCustomPreset(id: String) {
        scope.launch { db.customPresetDao().deleteById(id) }
    }

    // ---- Preferences ----

    fun setTheme(theme: HardwareTheme) {
        scope.launch { prefsRepo.saveTheme(theme) }
    }

    fun setRoomAtmosphere(atmosphere: RoomAtmosphere) {
        scope.launch { prefsRepo.saveRoomAtmosphere(atmosphere) }
    }

    fun setRoomAnimations(enabled: Boolean) {
        scope.launch { prefsRepo.saveRoomAnimations(enabled) }
    }

    fun toggleMasterNoise() {
        updateDsp {
            it.copy(params = it.params.copy(masterNoiseEnabled = !it.params.masterNoiseEnabled))
        }
    }

    fun cycleRepeatMode() {
        val next = when (preferences.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        scope.launch { prefsRepo.saveRepeat(next) }
    }

    fun toggleShuffle() {
        val next = !preferences.value.shuffle
        scope.launch { prefsRepo.saveShuffle(next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        scope.launch { prefsRepo.saveSpeed(clamped) }
    }

    fun setGapless(enabled: Boolean) {
        scope.launch { prefsRepo.saveGapless(enabled) }
    }

    fun setHaptics(enabled: Boolean) {
        scope.launch { prefsRepo.saveHaptics(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        scope.launch { prefsRepo.saveReducedMotion(enabled) }
    }

    fun setVisualizerMode(mode: VisualizerMode) {
        scope.launch { prefsRepo.saveVisualizerMode(mode) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _playbackState.update { it.copy(sleepTimerMinutesLeft = 0) }
            showInfo("Sleep timer off.")
            return
        }
        _playbackState.update { it.copy(sleepTimerMinutesLeft = minutes) }
        showInfo("Sleep timer set for $minutes min.")
        sleepJob = scope.launch {
            var secsLeft = minutes * 60
            while (secsLeft > 0 && isActive) {
                delay(1000L)
                secsLeft--
                val mins = (secsLeft + 59) / 60
                if (mins != _playbackState.value.sleepTimerMinutesLeft) {
                    _playbackState.update { it.copy(sleepTimerMinutesLeft = mins) }
                }
            }
            if (isActive) {
                mediaController?.pause()
                _playbackState.update { it.copy(sleepTimerMinutesLeft = 0) }
                DiagnosticLogger.log("SleepTimer", "Timer expired; playback paused")
            }
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    fun clearInfo() {
        _playbackState.update { it.copy(infoBanner = null) }
    }

    private fun showInfo(msg: String) {
        _playbackState.update { it.copy(infoBanner = msg) }
        scope.launch {
            delay(2800L)
            _playbackState.update { if (it.infoBanner == msg) it.copy(infoBanner = null) else it }
        }
    }

    fun releaseController() {
        progressJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }
}
