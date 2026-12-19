package app.retrowave.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.retrowave.player.audio.dsp.RetroPresets
import app.retrowave.player.audio.dsp.VisualizerFrameBuffer
import app.retrowave.player.audio.dsp.VisualizerSnapshot
import app.retrowave.player.ui.components.PersistentMiniPlayer
import app.retrowave.player.ui.screens.LibraryScreen
import app.retrowave.player.ui.screens.NowPlayingScreen
import app.retrowave.player.ui.screens.PlaylistsScreen
import app.retrowave.player.ui.screens.SettingsScreen
import app.retrowave.player.ui.screens.SoundStudioScreen
import app.retrowave.player.ui.screens.VisualizerScreen
import app.retrowave.player.ui.theme.LocalRetroPalette
import app.retrowave.player.ui.theme.RetroWaveTheme
import app.retrowave.player.util.AudioHardwareHelper
import app.retrowave.player.util.DiagnosticLogger
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

enum class RetroTab(val label: String, val icon: ImageVector) {
    DECK("Deck", Icons.Default.PlayArrow),
    LIBRARY("Library", Icons.Default.LibraryMusic),
    PLAYLISTS("Lists", Icons.Default.QueueMusic),
    STUDIO("Studio", Icons.Default.Tune),
    METERS("Meters", Icons.Default.GraphicEq),
    SETTINGS("Setup", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

    private lateinit var app: RetroWaveApp
    private val volumeRefreshTick = mutableStateOf(0)
    private val isResumed = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app = application as RetroWaveApp
        app.playbackController.connect()

        setContent {
            val prefs by app.playbackController.preferences.collectAsState()
            RetroWaveTheme(hardwareTheme = prefs.theme) {
                RetroWaveShell(
                    app = app,
                    volumeRefreshTick = volumeRefreshTick.value,
                    isResumed = isResumed.value
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            // Let system change STREAM_MUSIC volume, then refresh rotary knob display
            val handled = super.onKeyDown(keyCode, event)
            volumeRefreshTick.value++
            return handled
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        isResumed.value = true
        app.playbackController.connect()
        volumeRefreshTick.value++
        VisualizerFrameBuffer.setEnabled(true)
    }

    override fun onPause() {
        isResumed.value = false
        VisualizerFrameBuffer.setEnabled(false)
        super.onPause()
    }
}

@Composable
private fun RetroWaveShell(
    app: RetroWaveApp,
    volumeRefreshTick: Int,
    isResumed: Boolean
) {
    val controller = app.playbackController
    val context = LocalContext.current
    val palette = LocalRetroPalette.current

    val playback by controller.playbackState.collectAsState()
    val prefs by controller.preferences.collectAsState()
    val tracks by controller.tracks.collectAsState()
    val favorites by controller.favorites.collectAsState()
    val recentlyPlayed by controller.recentlyPlayed.collectAsState()
    val playlists by controller.playlists.collectAsState()
    val crossRefs by controller.playlistCrossRefs.collectAsState()
    val customPresets by controller.customPresets.collectAsState()
    val diagnostics by DiagnosticLogger.events.collectAsState()

    var currentTab by rememberSaveable { mutableStateOf(RetroTab.DECK) }
    var visSnapshot by remember { mutableStateOf(VisualizerSnapshot()) }
    val snackbarHostState = remember { SnackbarHostState() }

    val systemReducedMotion = remember(volumeRefreshTick) {
        AudioHardwareHelper.isSystemReducedMotion(context)
    }
    val effectiveReducedMotion = systemReducedMotion || prefs.reducedMotion

    var mediaVolume by remember { mutableFloatStateOf(AudioHardwareHelper.getMediaVolumeFraction(context)) }
    LaunchedEffect(volumeRefreshTick) {
        mediaVolume = AudioHardwareHelper.getMediaVolumeFraction(context)
    }

    LaunchedEffect(isResumed, playback.isPlaying, currentTab) {
        if (!isResumed || !playback.isPlaying || (currentTab != RetroTab.DECK && currentTab != RetroTab.METERS)) {
            visSnapshot = VisualizerSnapshot()
            return@LaunchedEffect
        }
        while (isActive) {
            visSnapshot = VisualizerFrameBuffer.read()
            delay(40L)
        }
    }

    LaunchedEffect(playback.infoBanner) {
        val msg = playback.infoBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        controller.clearInfo()
    }

    LaunchedEffect(playback.errorMessage) {
        val err = playback.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        controller.clearError()
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[audioPermission] == true) {
            controller.scanDeviceMusic()
        } else {
            DiagnosticLogger.log("Permissions", "Audio permission denied; use SAF Import fallback")
        }
    }

    val safImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            controller.importSafFiles(uris)
        }
    }

    fun requestScanWithPermission() {
        val hasAudioPerm = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPerm) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasNotif = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (!hasNotif) permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
            controller.scanDeviceMusic()
        } else {
            val perms = mutableListOf(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    fun launchSafPicker() {
        safImportLauncher.launch(arrayOf("audio/*"))
    }

    val currentTrack = remember(tracks, playback.currentTrackId) {
        tracks.firstOrNull { it.id == playback.currentTrackId }
    }
    val allPresets = remember(customPresets) { RetroPresets.BUILT_IN + customPresets }
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chassis)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        containerColor = palette.chassis,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().background(palette.chassis)) {
                // Persistent Mini Player — shown ONLY while actively playing on non-Deck tabs
                PersistentMiniPlayer(
                    visible = playback.isPlaying && currentTab != RetroTab.DECK,
                    track = currentTrack,
                    isPlaying = playback.isPlaying,
                    progress = progress,
                    reducedMotion = effectiveReducedMotion,
                    onTogglePlayPause = controller::togglePlayPause,
                    onOpenDeck = { currentTab = RetroTab.DECK }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panel)
                        .height(60.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RetroTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clickable { currentTab = tab },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) palette.accent else palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tab.label.uppercase(),
                                color = if (selected) palette.accent else palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                RetroTab.DECK -> NowPlayingScreen(
                    playback = playback,
                    prefs = prefs,
                    currentTrack = currentTrack,
                    recentlyPlayed = recentlyPlayed,
                    favorites = favorites,
                    allPresets = allPresets,
                    visSnapshot = visSnapshot,
                    mediaVolumeFraction = mediaVolume,
                    reducedMotion = effectiveReducedMotion,
                    roomAnimationsActive = isResumed && prefs.roomAnimationsEnabled && !effectiveReducedMotion,
                    onVolumeChange = { fraction ->
                        mediaVolume = fraction
                        AudioHardwareHelper.setMediaVolumeFraction(context, fraction)
                    },
                    onPlayTrack = { track, ctx -> controller.playTrack(track, ctx) },
                    onPlayPause = controller::togglePlayPause,
                    onStop = controller::stopPlayback,
                    onNext = controller::skipNext,
                    onPrev = controller::skipPrevious,
                    onSeek = controller::seekTo,
                    onToggleRepeat = controller::cycleRepeatMode,
                    onToggleShuffle = controller::toggleShuffle,
                    onToggleFavorite = { currentTrack?.let(controller::toggleFavorite) },
                    onSelectPreset = controller::selectPreset,
                    onIntensityChange = controller::setRetroIntensity,
                    onAtmosphereNoiseChange = { v ->
                        controller.updateDsp { it.copy(params = it.params.copy(analogAtmosphere = v)) }
                    },
                    onSelectAb = controller::setAbMode,
                    onToggleBypass = controller::toggleMasterDsp,
                    onOpenStudio = { currentTab = RetroTab.STUDIO },
                    onScanLibrary = ::requestScanWithPermission,
                    onImportFiles = ::launchSafPicker,
                    hasTracks = tracks.isNotEmpty()
                )
                RetroTab.LIBRARY -> LibraryScreen(
                    tracks = tracks,
                    recentlyPlayed = recentlyPlayed,
                    playlists = playlists,
                    currentTrackId = playback.currentTrackId,
                    isScanning = playback.isScanning,
                    onPlayTrack = { track, ctx -> controller.playTrack(track, ctx); currentTab = RetroTab.DECK },
                    onPlayNext = controller::playNext,
                    onAddToQueue = controller::addToQueue,
                    onToggleFavorite = controller::toggleFavorite,
                    onAddToPlaylist = controller::addTrackToPlaylist,
                    onDeleteTrack = controller::deleteTrack,
                    onScanDeviceMusic = ::requestScanWithPermission,
                    onImportSafFiles = ::launchSafPicker
                )
                RetroTab.PLAYLISTS -> PlaylistsScreen(
                    playlists = playlists,
                    crossRefs = crossRefs,
                    allTracks = tracks,
                    onCreatePlaylist = controller::createPlaylist,
                    onRenamePlaylist = controller::renamePlaylist,
                    onDeletePlaylist = controller::deletePlaylist,
                    onRemoveTrack = controller::removeTrackFromPlaylist,
                    onAddTrack = controller::addTrackToPlaylist,
                    onPlayTrack = { track, ctx -> controller.playTrack(track, ctx); currentTab = RetroTab.DECK }
                )
                RetroTab.STUDIO -> SoundStudioScreen(
                    dsp = prefs.dsp,
                    customPresets = customPresets,
                    hapticsEnabled = prefs.hapticsEnabled,
                    onSelectPreset = controller::selectPreset,
                    onUpdateDsp = controller::updateDsp,
                    onSetAb = controller::setAbMode,
                    onToggleBypass = controller::toggleMasterDsp,
                    onToggleAutoLevel = controller::toggleAutoLevelMatch,
                    onResetPreset = controller::resetActivePreset,
                    onSaveCustomPreset = controller::saveCustomPreset,
                    onRenameCustomPreset = controller::renameCustomPreset,
                    onDeleteCustomPreset = controller::deleteCustomPreset
                )
                RetroTab.METERS -> VisualizerScreen(
                    mode = prefs.visualizerMode,
                    snapshot = visSnapshot,
                    isPlaying = playback.isPlaying,
                    reducedMotion = effectiveReducedMotion,
                    formatInfo = playback.activeFormatInfo,
                    onSelectMode = controller::setVisualizerMode
                )
                RetroTab.SETTINGS -> SettingsScreen(
                    prefs = prefs,
                    playback = playback,
                    systemReducedMotion = systemReducedMotion,
                    diagnostics = diagnostics,
                    onSelectTheme = controller::setTheme,
                    onSelectRoomAtmosphere = controller::setRoomAtmosphere,
                    onRoomAnimationsChange = controller::setRoomAnimations,
                    onSpeedChange = controller::setPlaybackSpeed,
                    onGaplessChange = controller::setGapless,
                    onHapticsChange = controller::setHaptics,
                    onReducedMotionChange = controller::setReducedMotion,
                    onAutoLevelChange = controller::toggleAutoLevelMatch,
                    onResetDsp = controller::resetActivePreset,
                    onSleepTimer = controller::setSleepTimer,
                    onScanMusic = ::requestScanWithPermission,
                    onImportFiles = ::launchSafPicker,
                    onClearLogs = DiagnosticLogger::clear
                )
            }
        }
    }
}
