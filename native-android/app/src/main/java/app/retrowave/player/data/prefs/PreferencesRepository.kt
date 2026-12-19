package app.retrowave.player.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.retrowave.player.audio.dsp.AbMode
import app.retrowave.player.audio.dsp.DspSettings
import app.retrowave.player.audio.dsp.HardwareTheme
import app.retrowave.player.audio.dsp.RepeatMode
import app.retrowave.player.audio.dsp.RetroParams
import app.retrowave.player.audio.dsp.RetroPresets
import app.retrowave.player.audio.dsp.RoomAtmosphere
import app.retrowave.player.audio.dsp.VisualizerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.retroDataStore: DataStore<Preferences> by preferencesDataStore(name = "retrowave_prefs")

data class PlayerPreferences(
    val theme: HardwareTheme = HardwareTheme.WALKMAN,
    val roomAtmosphere: RoomAtmosphere = RoomAtmosphere.WARM_EVENING,
    val roomAnimationsEnabled: Boolean = true,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffle: Boolean = false,
    val playbackSpeed: Float = 1f,
    val gapless: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val visualizerMode: VisualizerMode = VisualizerMode.VU,
    val lastTrackId: String? = null,
    val lastPositionMs: Long = 0L,
    val dsp: DspSettings = DspSettings()
)

class PreferencesRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val ROOM_ATMOSPHERE = stringPreferencesKey("room_atmosphere")
        val ROOM_ANIMATIONS = booleanPreferencesKey("room_animations_enabled")
        val REPEAT = stringPreferencesKey("repeat")
        val SHUFFLE = booleanPreferencesKey("shuffle")
        val SPEED = floatPreferencesKey("playback_speed")
        val GAPLESS = booleanPreferencesKey("gapless")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val VIS_MODE = stringPreferencesKey("visualizer_mode")
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")

        val DSP_ENABLED = booleanPreferencesKey("dsp_enabled")
        val DSP_AB = stringPreferencesKey("dsp_ab")
        val DSP_PRESET_ID = stringPreferencesKey("dsp_preset_id")
        val DSP_INTENSITY = floatPreferencesKey("dsp_intensity")
        val DSP_AUTO_LEVEL = booleanPreferencesKey("dsp_auto_level")
        val DSP_PARAMS_JSON = stringPreferencesKey("dsp_params_json")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.retroDataStore.data.map { prefs ->
        val decodedParams = prefs[Keys.DSP_PARAMS_JSON]?.let { raw ->
            runCatching { json.decodeFromString<RetroParams>(raw) }.getOrNull()
        } ?: RetroPresets.defaultPreset.params

        PlayerPreferences(
            theme = HardwareTheme.fromId(prefs[Keys.THEME] ?: HardwareTheme.WALKMAN.id),
            roomAtmosphere = RoomAtmosphere.fromId(prefs[Keys.ROOM_ATMOSPHERE] ?: RoomAtmosphere.WARM_EVENING.id),
            roomAnimationsEnabled = prefs[Keys.ROOM_ANIMATIONS] ?: true,
            repeatMode = runCatching { RepeatMode.valueOf(prefs[Keys.REPEAT] ?: "ALL") }.getOrDefault(RepeatMode.ALL),
            shuffle = prefs[Keys.SHUFFLE] ?: false,
            playbackSpeed = (prefs[Keys.SPEED] ?: 1f).coerceIn(0.5f, 2.0f),
            gapless = prefs[Keys.GAPLESS] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            visualizerMode = runCatching { VisualizerMode.valueOf(prefs[Keys.VIS_MODE] ?: "VU") }.getOrDefault(VisualizerMode.VU),
            lastTrackId = prefs[Keys.LAST_TRACK_ID],
            lastPositionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
            dsp = DspSettings(
                masterEnabled = prefs[Keys.DSP_ENABLED] ?: true,
                abMode = runCatching { AbMode.valueOf(prefs[Keys.DSP_AB] ?: "B") }.getOrDefault(AbMode.B),
                activePresetId = prefs[Keys.DSP_PRESET_ID] ?: RetroPresets.DEFAULT_PRESET_ID,
                retroIntensity = (prefs[Keys.DSP_INTENSITY] ?: 45f).coerceIn(0f, 100f),
                params = decodedParams,
                autoLevelMatch = prefs[Keys.DSP_AUTO_LEVEL] ?: true
            )
        )
    }

    suspend fun saveTheme(theme: HardwareTheme) {
        context.retroDataStore.edit { it[Keys.THEME] = theme.id }
    }

    suspend fun saveRoomAtmosphere(atmosphere: RoomAtmosphere) {
        context.retroDataStore.edit { it[Keys.ROOM_ATMOSPHERE] = atmosphere.id }
    }

    suspend fun saveRoomAnimations(enabled: Boolean) {
        context.retroDataStore.edit { it[Keys.ROOM_ANIMATIONS] = enabled }
    }

    suspend fun saveRepeat(repeat: RepeatMode) {
        context.retroDataStore.edit { it[Keys.REPEAT] = repeat.name }
    }

    suspend fun saveShuffle(shuffle: Boolean) {
        context.retroDataStore.edit { it[Keys.SHUFFLE] = shuffle }
    }

    suspend fun saveSpeed(speed: Float) {
        context.retroDataStore.edit { it[Keys.SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun saveGapless(gapless: Boolean) {
        context.retroDataStore.edit { it[Keys.GAPLESS] = gapless }
    }

    suspend fun saveHaptics(enabled: Boolean) {
        context.retroDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun saveReducedMotion(enabled: Boolean) {
        context.retroDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun saveVisualizerMode(mode: VisualizerMode) {
        context.retroDataStore.edit { it[Keys.VIS_MODE] = mode.name }
    }

    suspend fun saveResumeState(trackId: String?, positionMs: Long) {
        context.retroDataStore.edit {
            if (trackId != null) {
                it[Keys.LAST_TRACK_ID] = trackId
            }
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun saveDsp(dsp: DspSettings) {
        val encoded = json.encodeToString(RetroParams.serializer(), dsp.params)
        context.retroDataStore.edit {
            it[Keys.DSP_ENABLED] = dsp.masterEnabled
            it[Keys.DSP_AB] = dsp.abMode.name
            it[Keys.DSP_PRESET_ID] = dsp.activePresetId
            it[Keys.DSP_INTENSITY] = dsp.retroIntensity.coerceIn(0f, 100f)
            it[Keys.DSP_AUTO_LEVEL] = dsp.autoLevelMatch
            it[Keys.DSP_PARAMS_JSON] = encoded
        }
    }
}
