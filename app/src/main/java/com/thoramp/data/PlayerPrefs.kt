package com.thoramp.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.thoramp.audio.EqPreset
import com.thoramp.audio.EqState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.thorDataStore: DataStore<Preferences> by preferencesDataStore(name = "thor_amp_prefs")

enum class VisualizerMode { SPECTRUM, OSCILLOSCOPE, OFF }
enum class RepeatMode { OFF, ALL, ONE }

data class SavedPlayerPrefs(
    val showEq: Boolean = true,
    val showPlaylist: Boolean = true,
    val windowShade: Boolean = false,
    val visualizerMode: VisualizerMode = VisualizerMode.SPECTRUM,
    val showRemainingTime: Boolean = false,
    val keepScreenOn: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val volume: Float = 0.85f,
    val eqState: EqState = EqState(),
    val lastTrackIndex: Int = 0,
    val lastPositionMs: Long = 0L,
    val singleTapToPlay: Boolean = true,
    val skinId: String = "classic-slate",
    val wifiOnlyStreams: Boolean = false,
    val podcastAutoRefresh: Boolean = false
)

class PlayerPrefs(private val context: Context) {

    private object Keys {
        val SHOW_EQ = booleanPreferencesKey("show_eq")
        val SHOW_PL = booleanPreferencesKey("show_pl")
        val WINDOW_SHADE = booleanPreferencesKey("window_shade")
        val VISUALIZER_MODE = intPreferencesKey("visualizer_mode")
        val SHOW_REMAINING = booleanPreferencesKey("show_remaining")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SHUFFLE = booleanPreferencesKey("shuffle")
        val REPEAT_MODE = intPreferencesKey("repeat_mode")
        val VOLUME = floatPreferencesKey("volume")
        val BALANCE = floatPreferencesKey("balance")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_AUTO = booleanPreferencesKey("eq_auto")
        val EQ_PREAMP = floatPreferencesKey("eq_preamp")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val EQ_PRESET_NAME = stringPreferencesKey("eq_preset_name")
        val LAST_TRACK_INDEX = intPreferencesKey("last_track_index")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val SINGLE_TAP_PLAY = booleanPreferencesKey("single_tap_play")
        val SKIN_ID = stringPreferencesKey("skin_id")
        val WIFI_ONLY_STREAMS = booleanPreferencesKey("wifi_only_streams")
        val PODCAST_AUTO_REFRESH = booleanPreferencesKey("podcast_auto_refresh")
    }

    val prefsFlow: Flow<SavedPlayerPrefs> = context.thorDataStore.data.map { p ->
        val rawBands = p[Keys.EQ_BANDS].orEmpty()
        val parsedBands = if (rawBands.isBlank()) {
            List(EqPreset.BAND_COUNT) { 0f }
        } else {
            val parts = rawBands.split(",").mapNotNull { it.trim().toFloatOrNull() }
            List(EqPreset.BAND_COUNT) { i -> parts.getOrElse(i) { 0f } }
        }
        SavedPlayerPrefs(
            showEq = p[Keys.SHOW_EQ] ?: true,
            showPlaylist = p[Keys.SHOW_PL] ?: true,
            windowShade = p[Keys.WINDOW_SHADE] ?: false,
            visualizerMode = VisualizerMode.entries.getOrElse(p[Keys.VISUALIZER_MODE] ?: 0) { VisualizerMode.SPECTRUM },
            showRemainingTime = p[Keys.SHOW_REMAINING] ?: false,
            keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: false,
            shuffleEnabled = p[Keys.SHUFFLE] ?: false,
            repeatMode = RepeatMode.entries.getOrElse(p[Keys.REPEAT_MODE] ?: 0) { RepeatMode.OFF },
            volume = (p[Keys.VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            eqState = EqState(
                enabled = p[Keys.EQ_ENABLED] ?: true,
                autoEnabled = p[Keys.EQ_AUTO] ?: false,
                preampDb = (p[Keys.EQ_PREAMP] ?: 0f).coerceIn(EqPreset.MIN_DB, EqPreset.MAX_DB),
                bandGainsDb = parsedBands,
                activePresetName = p[Keys.EQ_PRESET_NAME] ?: "Flat",
                balance = (p[Keys.BALANCE] ?: 0f).coerceIn(-1f, 1f)
            ),
            lastTrackIndex = p[Keys.LAST_TRACK_INDEX] ?: 0,
            lastPositionMs = p[Keys.LAST_POSITION_MS] ?: 0L,
            singleTapToPlay = p[Keys.SINGLE_TAP_PLAY] ?: true,
            skinId = p[Keys.SKIN_ID] ?: "classic-slate",
            wifiOnlyStreams = p[Keys.WIFI_ONLY_STREAMS] ?: false,
            podcastAutoRefresh = p[Keys.PODCAST_AUTO_REFRESH] ?: false
        )
    }

    suspend fun loadOnce(): SavedPlayerPrefs = prefsFlow.first()

    suspend fun saveUiFlags(
        showEq: Boolean? = null,
        showPlaylist: Boolean? = null,
        windowShade: Boolean? = null,
        visualizerMode: VisualizerMode? = null,
        showRemainingTime: Boolean? = null,
        keepScreenOn: Boolean? = null,
        singleTapToPlay: Boolean? = null
    ) {
        context.thorDataStore.edit { p ->
            showEq?.let { p[Keys.SHOW_EQ] = it }
            showPlaylist?.let { p[Keys.SHOW_PL] = it }
            windowShade?.let { p[Keys.WINDOW_SHADE] = it }
            visualizerMode?.let { p[Keys.VISUALIZER_MODE] = it.ordinal }
            showRemainingTime?.let { p[Keys.SHOW_REMAINING] = it }
            keepScreenOn?.let { p[Keys.KEEP_SCREEN_ON] = it }
            singleTapToPlay?.let { p[Keys.SINGLE_TAP_PLAY] = it }
        }
    }

    suspend fun savePlaybackFlags(
        shuffle: Boolean? = null,
        repeatMode: RepeatMode? = null,
        volume: Float? = null
    ) {
        context.thorDataStore.edit { p ->
            shuffle?.let { p[Keys.SHUFFLE] = it }
            repeatMode?.let { p[Keys.REPEAT_MODE] = it.ordinal }
            volume?.let { p[Keys.VOLUME] = it.coerceIn(0f, 1f) }
        }
    }

    suspend fun saveEqState(eq: EqState) {
        context.thorDataStore.edit { p ->
            p[Keys.EQ_ENABLED] = eq.enabled
            p[Keys.EQ_AUTO] = eq.autoEnabled
            p[Keys.EQ_PREAMP] = eq.preampDb
            p[Keys.EQ_BANDS] = eq.bandGainsDb.joinToString(",")
            p[Keys.EQ_PRESET_NAME] = eq.activePresetName
            p[Keys.BALANCE] = eq.balance
        }
    }

    suspend fun savePodcastAutoRefresh(enabled: Boolean) {
        context.thorDataStore.edit { p -> p[Keys.PODCAST_AUTO_REFRESH] = enabled }
    }

    suspend fun saveWifiOnlyStreams(enabled: Boolean) {
        context.thorDataStore.edit { p -> p[Keys.WIFI_ONLY_STREAMS] = enabled }
    }

    suspend fun saveSkinId(skinId: String) {
        context.thorDataStore.edit { p -> p[Keys.SKIN_ID] = skinId }
    }

    suspend fun savePosition(trackIndex: Int, positionMs: Long) {
        context.thorDataStore.edit { p ->
            p[Keys.LAST_TRACK_INDEX] = trackIndex.coerceAtLeast(0)
            p[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }
}
