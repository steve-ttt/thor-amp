package com.thoramp.state

import android.app.Application
import android.content.ComponentName
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.thoramp.audio.AudioStreamInfo
import com.thoramp.audio.EqPreset
import com.thoramp.audio.EqState
import com.thoramp.audio.ThorDspBus
import com.thoramp.audio.ThorPlaybackService
import com.thoramp.audio.VisualizerSnapshot
import com.thoramp.data.CustomEqPresetEntity
import com.thoramp.data.LocalFileScanner
import com.thoramp.data.PlaylistFilter
import com.thoramp.data.PodcastFeedEntity
import com.thoramp.data.PlayerPrefs
import com.thoramp.data.PlaylistCodec
import com.thoramp.data.RepeatMode
import com.thoramp.data.ThorDatabase
import com.thoramp.data.SourceType
import com.thoramp.data.Track
import com.thoramp.data.podcast.ParsedEpisode
import com.thoramp.data.stream.HttpTextFetcher
import com.thoramp.data.stream.UrlPolicy
import com.thoramp.data.VisualizerMode
import com.thoramp.data.stream.IcyMetadataReader
import com.thoramp.data.stream.StreamResolver
import com.thoramp.data.skin.SkinRepository
import com.thoramp.ui.decks.MainDeckState
import com.thoramp.ui.decks.PlaylistSortMode
import com.thoramp.ui.skin.BuiltInSkins
import com.thoramp.ui.skin.ThorSkin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlinx.coroutines.withContext

data class ThorUiState(
    val tracks: List<Track> = emptyList(),
    val currentTrackIndex: Int = -1,
    val selectedIds: Set<String> = emptySet(),
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val showEq: Boolean = true,
    val showPlaylist: Boolean = true,
    val windowShade: Boolean = false,
    val showRemainingTime: Boolean = false,
    val keepScreenOn: Boolean = false,
    val singleTapToPlay: Boolean = true,
    val visualizerMode: VisualizerMode = VisualizerMode.SPECTRUM,
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val showPresetsDialog: Boolean = false,
    val trackInfoTarget: Track? = null,
    val showAboutDialog: Boolean = false,
    val showSkinsDialog: Boolean = false,
    val isImportingSkin: Boolean = false,
    val showAddStreamDialog: Boolean = false,
    val isResolvingStream: Boolean = false,
    val streamError: String? = null,
    val nowPlaying: String = "",
    val isBuffering: Boolean = false,
    val playbackError: String? = null,
    val wifiOnlyStreams: Boolean = false,
    val showAddPodcastDialog: Boolean = false,
    val isImportingPodcast: Boolean = false,
    val podcastError: String? = null,
    val playlistFilter: PlaylistFilter = PlaylistFilter.ALL,
    val downloadingIds: Set<String> = emptySet(),
    val downloadProgress: Map<String, Float> = emptyMap(),
    val showManagePodcastsDialog: Boolean = false,
    val podcastAutoRefresh: Boolean = false
) {
    val currentTrack: Track?
        get() = tracks.getOrNull(currentTrackIndex)

    fun toMainDeckState(eqState: EqState, streamInfo: AudioStreamInfo): MainDeckState = MainDeckState(
        currentTrack = currentTrack,
        currentTrackIndex = currentTrackIndex,
        isPlaying = isPlaying,
        isPaused = isPaused,
        positionMs = positionMs,
        durationMs = durationMs,
        volume = volume,
        balance = eqState.balance,
        shuffleEnabled = shuffleEnabled,
        repeatMode = repeatMode,
        showEq = showEq,
        showPlaylist = showPlaylist,
        windowShade = windowShade,
        showRemainingTime = showRemainingTime,
        keepScreenOn = keepScreenOn,
        singleTapToPlay = singleTapToPlay,
        visualizerMode = visualizerMode,
        streamInfo = streamInfo,
        isLive = currentTrack?.isStream == true,
        nowPlaying = nowPlaying,
        isBuffering = isBuffering,
        playbackError = playbackError,
        wifiOnlyStreams = wifiOnlyStreams
    )
}

private data class ImportedPlaylist(
    val tracks: List<Track>,
    val skippedHttp: Int
)

class ThorViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val db = ThorDatabase.getInstance(appContext)
    private val dao = db.thorDao()
    private val prefs = PlayerPrefs(appContext)

    private val _uiState = MutableStateFlow(ThorUiState())
    val uiState: StateFlow<ThorUiState> = _uiState.asStateFlow()

    val eqState: StateFlow<EqState> = ThorDspBus.eqState
    val visualizer: StateFlow<VisualizerSnapshot> = ThorDspBus.visualizer
    val streamInfo: StateFlow<AudioStreamInfo> = ThorDspBus.streamInfo

    private val skinRepository = SkinRepository(appContext)
    private val streamResolver = StreamResolver()
    private val feedFetcher = HttpTextFetcher()
    private val podcastParser = com.thoramp.data.podcast.PodcastFeedParser
    private val downloader = com.thoramp.data.podcast.PodcastDownloader(appContext)
    private val completedPlayed = mutableSetOf<String>()

    val podcastFeeds: StateFlow<List<PodcastFeedEntity>> = dao.observePodcastFeeds()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val _activeSkin = MutableStateFlow(BuiltInSkins.ClassicSlate)
    val activeSkin: StateFlow<ThorSkin> = _activeSkin.asStateFlow()
    private val _skins = MutableStateFlow(BuiltInSkins.all)
    val skins: StateFlow<List<ThorSkin>> = _skins.asStateFlow()

    val customPresets: StateFlow<List<EqPreset>> = dao.observeCustomPresets()
        .map { list -> list.map { it.toEqPreset() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var controller: MediaController? = null
    private var lastSavedPosTick = 0L
    private var icyJob: Job? = null
    private var icyTrackId: String? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                _uiState.update { it.copy(playbackError = null, isBuffering = false) }
            }
            syncFromPlayer()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _uiState.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    playbackError = if (playbackState == Player.STATE_READY) null else it.playbackError
                )
            }
            syncFromPlayer()
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    playbackError = error.message?.take(140) ?: "Playback error"
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = fromExoRepeat(repeatMode)) }
        }
    }

    init {
        viewModelScope.launch {
            restoreOfflineState()
            connectMediaController()
            startPositionTicker()
        }
    }

    private suspend fun restoreOfflineState() {
        val saved = prefs.loadOnce()
        val loadedTracks = withContext(Dispatchers.IO) { dao.getQueueOnce().map { it.toTrack() } }
        val repaired = loadedTracks.map { track ->
            when {
                track.downloadedPath.isNotBlank() && !File(track.downloadedPath).isFile ->
                    track.copy(downloadedPath = "")
                
                // Podcast episodes can be HTTPS but are seekable, not live radio.
                track.parentId.isNotBlank() &&
                    (track.sourceType != SourceType.PODCAST || track.isStream) -> track.copy(
                    isStream = false,
                    sourceType = SourceType.PODCAST,
                    folderName = "Podcast"
                )
                // Legacy self-heal: a plain HTTPS row from before sourceType existed is radio.
                !track.isStream &&
                    track.sourceType == SourceType.LOCAL &&
                    track.uri.startsWith("https://", ignoreCase = true) -> track.copy(
                    isStream = true,
                    sourceType = SourceType.RADIO,
                    folderName = "Radio",
                    mimeType = if (track.mimeType.isBlank() &&
                        track.uri.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
                    ) {
                        "application/x-mpegURL"
                    } else {
                        track.mimeType
                    }
                )
                else -> track
            }
        }
        if (repaired != loadedTracks) {
            withContext(Dispatchers.IO) { dao.replaceQueue(repaired) }
        }
        val savedTracks = repaired

        ThorDspBus.setEqState(saved.eqState)
        val installedSkins = skinRepository.loadInstalled()
        _skins.value = BuiltInSkins.all + installedSkins
        _activeSkin.value = _skins.value.firstOrNull { it.id == saved.skinId }
            ?: BuiltInSkins.ClassicSlate
        _uiState.update {
            it.copy(
                tracks = savedTracks,
                currentTrackIndex = saved.lastTrackIndex.takeIf { idx -> idx in savedTracks.indices }
                    ?: if (savedTracks.isNotEmpty()) 0 else -1,
                positionMs = if (savedTracks.getOrNull(saved.lastTrackIndex)?.isStream == true) {
                    0L
                } else {
                    saved.lastPositionMs
                },
                durationMs = savedTracks.getOrNull(saved.lastTrackIndex)?.durationMs ?: 0L,
                volume = saved.volume,
                shuffleEnabled = saved.shuffleEnabled,
                repeatMode = saved.repeatMode,
                showEq = saved.showEq,
                showPlaylist = saved.showPlaylist,
                windowShade = saved.windowShade,
                showRemainingTime = saved.showRemainingTime,
                keepScreenOn = saved.keepScreenOn,
                singleTapToPlay = saved.singleTapToPlay,
                visualizerMode = saved.visualizerMode,
                wifiOnlyStreams = saved.wifiOnlyStreams,
                podcastAutoRefresh = saved.podcastAutoRefresh
            )
        }
        com.thoramp.data.podcast.PodcastRefreshScheduler.setEnabled(appContext, saved.podcastAutoRefresh)
    }

    private suspend fun connectMediaController() {
        val token = SessionToken(appContext, ComponentName(appContext, ThorPlaybackService::class.java))
        val mediaController = runCatching {
            MediaController.Builder(appContext, token).buildAsync().await()
        }.getOrNull() ?: return

        controller = mediaController
        mediaController.addListener(playerListener)

        val state = _uiState.value
        mediaController.volume = state.volume
        mediaController.shuffleModeEnabled = state.shuffleEnabled
        mediaController.repeatMode = toExoRepeat(state.repeatMode)

        // If service already has items (returning from background), sync from service;
        // otherwise push our persisted Room queue to the player.
        if (mediaController.mediaItemCount == 0 && state.tracks.isNotEmpty()) {
            val startIdx = state.currentTrackIndex.coerceIn(0, state.tracks.lastIndex)
            mediaController.setMediaItems(
                state.tracks.map { it.toMediaItem() },
                startIdx,
                state.positionMs
            )
            mediaController.prepare()
        }
        syncFromPlayer()
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (isActive) {
                val c = controller
                if (c != null && c.mediaItemCount > 0) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    val idx = c.currentMediaItemIndex
                    val now = System.currentTimeMillis()
                    if (c.isPlaying && now - lastSavedPosTick > 4000L) {
                        lastSavedPosTick = now
                        prefs.savePosition(idx, pos)
                    }
                    // Avoid waking Compose/recomposition with UI-only position updates in background.
                    if (ThorDspBus.uiActive.value) {
                        val dur = c.duration.takeIf { it > 0L }
                            ?: _uiState.value.currentTrack?.durationMs
                            ?: 0L
                        _uiState.update {
                            it.copy(
                                positionMs = pos,
                                durationMs = dur,
                                currentTrackIndex = if (idx in it.tracks.indices) idx else it.currentTrackIndex,
                                isPlaying = c.isPlaying,
                                isPaused = !c.isPlaying && c.playbackState == Player.STATE_READY && pos > 0L
                            )
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun syncFromPlayer() {
        val c = controller ?: return
        val idx = c.currentMediaItemIndex
        val pos = c.currentPosition.coerceAtLeast(0L)
        val dur = c.duration.takeIf { it > 0L }
            ?: _uiState.value.tracks.getOrNull(idx)?.durationMs
            ?: 0L
        _uiState.update { state ->
            state.copy(
                currentTrackIndex = if (idx in state.tracks.indices) idx else state.currentTrackIndex,
                isPlaying = c.isPlaying,
                isPaused = !c.isPlaying && c.playbackState == Player.STATE_READY && pos > 0L,
                positionMs = pos,
                durationMs = dur,
                shuffleEnabled = c.shuffleModeEnabled,
                repeatMode = fromExoRepeat(c.repeatMode),
                nowPlaying = if (state.tracks.getOrNull(idx)?.isStream == true) {
                    state.nowPlaying
                } else {
                    ""
                }
            )
        }
        val current = _uiState.value.tracks.getOrNull(idx)
        if (current != null && current.sourceType == SourceType.PODCAST && !current.played) {
            val finished = c.playbackState == Player.STATE_ENDED ||
                (dur > 0L && pos >= dur - 30_000L && pos >= 60_000L)
            if (finished && completedPlayed.add(current.id)) {
                markPlayed(current.id)
            }
        }
        updateIcyPolling()
    }

    private fun markPlayed(trackId: String) {
        val updated = _uiState.value.tracks.map {
            if (it.id == trackId) it.copy(played = true) else it
        }
        _uiState.update { it.copy(tracks = updated) }
        persistQueueAsync(updated)
    }

    private fun updateTrack(trackId: String, transform: (Track) -> Track) {
        val updated = _uiState.value.tracks.map {
            if (it.id == trackId) transform(it) else it
        }
        _uiState.update { it.copy(tracks = updated) }
        persistQueueAsync(updated)
    }

    fun downloadEpisode(track: Track) {
        if (track.sourceType != SourceType.PODCAST) return
        if (track.downloadedPath.isNotBlank()) {
            removeDownload(track)
            return
        }
        if (track.id in _uiState.value.downloadingIds) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadingIds = it.downloadingIds + track.id,
                    downloadProgress = it.downloadProgress + (track.id to 0f)
                )
            }
            val result = downloader.download(track.uri) { progress ->
                _uiState.update {
                    it.copy(downloadProgress = it.downloadProgress + (track.id to progress))
                }
            }
            result
                .onSuccess { file ->
                    updateTrack(track.id) { it.copy(downloadedPath = file.absolutePath) }
                    flashStatus("Downloaded: ${track.title}")
                }
                .onFailure {
                    flashStatus("Download failed: ${it.message ?: "unknown error"}")
                }
            _uiState.update {
                it.copy(
                    downloadingIds = it.downloadingIds - track.id,
                    downloadProgress = it.downloadProgress - track.id
                )
            }
        }
    }

    fun removeDownload(track: Track) {
        downloader.delete(track.downloadedPath)
        updateTrack(track.id) { it.copy(downloadedPath = "") }
        flashStatus("Removed download: ${track.title}")
    }

    fun setShowManagePodcastsDialog(show: Boolean) {
        _uiState.update { it.copy(showManagePodcastsDialog = show) }
    }

    fun setPodcastAutoRefresh(enabled: Boolean) {
        _uiState.update { it.copy(podcastAutoRefresh = enabled) }
        viewModelScope.launch { prefs.savePodcastAutoRefresh(enabled) }
        com.thoramp.data.podcast.PodcastRefreshScheduler.setEnabled(appContext, enabled)
        flashStatus(if (enabled) "Podcast auto-refresh: every 24h" else "Podcast auto-refresh: OFF")
    }

    fun deletePodcastFeed(feedUrl: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val currentId = state.currentTrack?.id
            val removed = state.tracks.filter { it.parentId == feedUrl }
            removed.forEach { if (it.downloadedPath.isNotBlank()) downloader.delete(it.downloadedPath) }
            val remaining = state.tracks.filterNot { it.parentId == feedUrl }
            val newIndex = remaining.indexOfFirst { it.id == currentId }
            val currentRemoved = currentId != null && newIndex < 0
            _uiState.update {
                it.copy(
                    tracks = remaining,
                    currentTrackIndex = if (currentRemoved) -1 else newIndex,
                    selectedIds = it.selectedIds - removed.map { track -> track.id }.toSet()
                )
            }
            if (currentRemoved) {
                controller?.stop()
                controller?.clearMediaItems()
            }
            persistQueueAsync(remaining)
            withContext(Dispatchers.IO) { dao.deletePodcastFeed(feedUrl) }
            flashStatus("Deleted podcast feed and ${removed.size} episodes")
        }
    }

    private fun ParsedEpisode.toPodcastTrack(
        feedUrl: String,
        feedTitle: String,
        feedArtwork: String
    ): Track = Track(
        uri = audioUrl,
        title = title,
        artist = feedTitle,
        album = feedTitle,
        durationMs = durationMs,
        mimeType = mimeType,
        folderName = "Podcast",
        isStream = false,
        artworkUrl = artworkUrl.ifBlank { feedArtwork },
        sourceType = SourceType.PODCAST,
        parentId = feedUrl,
        publishedAt = publishedAt
    )

    private fun updateIcyPolling() {
        val state = _uiState.value
        val track = state.currentTrack
        if (!state.isPlaying || track?.isStream != true) {
            icyJob?.cancel()
            icyJob = null
            icyTrackId = null
            return
        }
        if (icyJob?.isActive == true && icyTrackId == track.id) return
        icyJob?.cancel()
        icyTrackId = track.id
        icyJob = viewModelScope.launch {
            while (isActive) {
                val title = IcyMetadataReader.fetchTitle(track.uri)
                if (title != null) {
                    _uiState.update {
                        if (it.currentTrack?.id == track.id) it.copy(nowPlaying = title) else it
                    }
                }
                delay(30_000)
            }
        }
    }

    private fun isOnWifiOrEthernet(): Boolean {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun streamAllowed(): Boolean =
        !_uiState.value.wifiOnlyStreams || isOnWifiOrEthernet()

    // --- Transport Controls ---

    fun play() {
        val c = controller ?: return
        val state = _uiState.value
        if (state.tracks.isEmpty()) {
            flashStatus("Playlist empty — tap ADD or EJECT to load music")
            return
        }
        if (state.currentTrack?.isStream == true && !streamAllowed()) {
            flashStatus("Wi-Fi only is ON — connect to Wi-Fi or change it in About")
            return
        }
        if (c.mediaItemCount == 0) {
            val start = state.currentTrackIndex.coerceIn(0, state.tracks.lastIndex)
            c.setMediaItems(state.tracks.map { it.toMediaItem() }, start, state.positionMs)
            c.prepare()
        } else if (c.playbackState == Player.STATE_IDLE || c.playbackState == Player.STATE_ENDED) {
            c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0, 0L)
        }
        c.play()
    }

    fun pause() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
            saveCurrentPositionAsync()
        } else if (c.playbackState == Player.STATE_READY) {
            c.play()
        }
    }

    fun stop() {
        val c = controller ?: return
        c.pause()
        c.seekTo(0L)
        ThorDspBus.clearVisualizer()
        _uiState.update { it.copy(isPlaying = false, isPaused = false, positionMs = 0L) }
        saveCurrentPositionAsync()
    }

    fun next() {
        val c = controller ?: return
        if (c.hasNextMediaItem()) {
            c.seekToNextMediaItem()
            c.play()
        } else if (_uiState.value.tracks.isNotEmpty()) {
            c.seekTo(0, 0L)
            c.play()
        }
    }

    fun previous() {
        val c = controller ?: return
        if (c.currentPosition > 3000L) {
            c.seekTo(0L)
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
            c.play()
        } else if (_uiState.value.tracks.isNotEmpty()) {
            c.seekTo(_uiState.value.tracks.lastIndex, 0L)
            c.play()
        }
    }

    fun playTrackAt(index: Int) {
        val state = _uiState.value
        if (index !in state.tracks.indices) return
        val c = controller ?: return
        // Always rebuild so a newly downloaded episode switches to its local file.
        c.setMediaItems(state.tracks.map { it.toMediaItem() }, index, 0L)
        c.prepare()
        c.play()
        _uiState.update {
            it.copy(
                currentTrackIndex = index,
                durationMs = state.tracks[index].durationMs,
                positionMs = 0L
            )
        }
    }

    fun seekToFraction(fraction: Float) {
        val c = controller ?: return
        val dur = c.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
        if (dur <= 0L) return
        val target = (dur * fraction.coerceIn(0f, 1f)).toLong()
        c.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        controller?.volume = v
        _uiState.update { it.copy(volume = v) }
        viewModelScope.launch { prefs.savePlaybackFlags(volume = v) }
    }

    fun setBalance(balance: Float) {
        val b = balance.coerceIn(-1f, 1f)
        ThorDspBus.updateEqState { it.copy(balance = b) }
        viewModelScope.launch { prefs.saveEqState(ThorDspBus.eqState.value) }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        controller?.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
        viewModelScope.launch { prefs.savePlaybackFlags(shuffle = next) }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        controller?.repeatMode = toExoRepeat(next)
        _uiState.update { it.copy(repeatMode = next) }
        viewModelScope.launch { prefs.savePlaybackFlags(repeatMode = next) }
    }

    // --- UI & Clutterbar Toggles ---

    fun toggleShowEq() {
        val next = !_uiState.value.showEq
        _uiState.update { it.copy(showEq = next) }
        viewModelScope.launch { prefs.saveUiFlags(showEq = next) }
    }

    fun toggleShowPlaylist() {
        val next = !_uiState.value.showPlaylist
        _uiState.update { it.copy(showPlaylist = next) }
        viewModelScope.launch { prefs.saveUiFlags(showPlaylist = next) }
    }

    fun toggleWindowShade() {
        val next = !_uiState.value.windowShade
        _uiState.update { it.copy(windowShade = next) }
        viewModelScope.launch { prefs.saveUiFlags(windowShade = next) }
    }

    fun toggleTimeMode() {
        val next = !_uiState.value.showRemainingTime
        _uiState.update { it.copy(showRemainingTime = next) }
        viewModelScope.launch { prefs.saveUiFlags(showRemainingTime = next) }
    }

    fun cycleVisualizerMode() {
        val next = when (_uiState.value.visualizerMode) {
            VisualizerMode.SPECTRUM -> VisualizerMode.OSCILLOSCOPE
            VisualizerMode.OSCILLOSCOPE -> VisualizerMode.OFF
            VisualizerMode.OFF -> VisualizerMode.SPECTRUM
        }
        _uiState.update { it.copy(visualizerMode = next) }
        viewModelScope.launch { prefs.saveUiFlags(visualizerMode = next) }
    }

    fun toggleKeepScreenOn() {
        val next = !_uiState.value.keepScreenOn
        _uiState.update { it.copy(keepScreenOn = next) }
        viewModelScope.launch { prefs.saveUiFlags(keepScreenOn = next) }
        flashStatus(if (next) "Keep screen on: ENABLED" else "Keep screen on: OFF")
    }

    fun toggleSingleTapToPlay() {
        val next = !_uiState.value.singleTapToPlay
        _uiState.update { it.copy(singleTapToPlay = next) }
        viewModelScope.launch { prefs.saveUiFlags(singleTapToPlay = next) }
        flashStatus(if (next) "Playlist: 1-tap play" else "Playlist: Classic 2-tap play")
    }

    // --- Equalizer Controls ---

    fun toggleEqEnabled() {
        ThorDspBus.updateEqState { it.copy(enabled = !it.enabled) }
        viewModelScope.launch { prefs.saveEqState(ThorDspBus.eqState.value) }
    }

    fun toggleEqAuto() {
        ThorDspBus.updateEqState { it.copy(autoEnabled = !it.autoEnabled) }
        viewModelScope.launch { prefs.saveEqState(ThorDspBus.eqState.value) }
    }

    fun updatePreamp(db: Float) {
        val clamped = db.coerceIn(EqPreset.MIN_DB, EqPreset.MAX_DB)
        ThorDspBus.updateEqState { it.copy(preampDb = clamped, activePresetName = "Custom") }
        viewModelScope.launch { prefs.saveEqState(ThorDspBus.eqState.value) }
    }

    fun updateEqBand(bandIndex: Int, db: Float) {
        if (bandIndex !in 0 until EqPreset.BAND_COUNT) return
        val clamped = db.coerceIn(EqPreset.MIN_DB, EqPreset.MAX_DB)
        ThorDspBus.updateEqState { cur ->
            val mutable = cur.bandGainsDb.toMutableList()
            mutable[bandIndex] = clamped
            cur.copy(bandGainsDb = mutable, activePresetName = "Custom")
        }
        viewModelScope.launch { prefs.saveEqState(ThorDspBus.eqState.value) }
    }

    fun applyEqPreset(preset: EqPreset) {
        ThorDspBus.updateEqState { cur ->
            cur.copy(
                enabled = true,
                preampDb = preset.preampDb,
                bandGainsDb = preset.bandGainsDb,
                activePresetName = preset.name
            )
        }
        viewModelScope.launch { prefs.saveEqState(ThorDspBus.eqState.value) }
        flashStatus("EQ PRESET: ${preset.name}")
    }

    fun saveCustomEqPreset(name: String) {
        val cur = ThorDspBus.eqState.value
        val preset = EqPreset(name = name, preampDb = cur.preampDb, bandGainsDb = cur.bandGainsDb, isBuiltIn = false)
        ThorDspBus.updateEqState { it.copy(activePresetName = name) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertCustomPreset(CustomEqPresetEntity.fromEqPreset(preset))
            prefs.saveEqState(ThorDspBus.eqState.value)
        }
        flashStatus("SAVED EQ PRESET: $name")
    }

    fun deleteCustomEqPreset(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteCustomPreset(name)
        }
        flashStatus("DELETED EQ PRESET: $name")
    }

    // --- Local File Scanning & Playlist Management ---

    fun addFolderTree(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val found = LocalFileScanner.scanFolderTree(appContext, treeUri)
            _uiState.update { it.copy(isScanning = false) }
            if (found.isEmpty()) {
                flashStatus("No supported audio files found in folder")
            } else {
                appendTracks(found)
                flashStatus("Added ${found.size} tracks from folder")
            }
        }
    }

    fun addSingleFiles(uris: List<Uri>, autoPlayFirst: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val found = LocalFileScanner.scanSingleFiles(appContext, uris)
            _uiState.update { it.copy(isScanning = false) }
            if (found.isNotEmpty()) {
                val startIdx = _uiState.value.tracks.size
                appendTracks(found)
                if (autoPlayFirst) playTrackAt(startIdx)
                flashStatus("Added ${found.size} audio file(s)")
            }
        }
    }

    fun scanDeviceMediaStore() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val found = LocalFileScanner.scanDeviceMediaStore(appContext)
            _uiState.update { it.copy(isScanning = false) }
            if (found.isEmpty()) {
                flashStatus("No audio found via MediaStore — try ADD FOLDER")
            } else {
                appendTracks(found)
                flashStatus("Loaded ${found.size} device audio tracks")
            }
        }
    }

    private fun appendTracks(newTracks: List<Track>) {
        val current = _uiState.value.tracks
        val combined = current + newTracks
        val wasEmpty = current.isEmpty()
        _uiState.update {
            it.copy(
                tracks = combined,
                currentTrackIndex = if (wasEmpty && combined.isNotEmpty()) 0 else it.currentTrackIndex
            )
        }
        val c = controller
        if (c != null) {
            if (wasEmpty) {
                c.setMediaItems(combined.map { it.toMediaItem() }, 0, 0L)
                c.prepare()
            } else {
                c.addMediaItems(newTracks.map { it.toMediaItem() })
            }
        }
        persistQueueAsync(combined)
    }

    // --- Playlist Selection, Editing, Sorting, M3U Import/Export ---

    fun onPlaylistTrackClick(index: Int, track: Track) {
        if (_uiState.value.singleTapToPlay) {
            playTrackAt(index)
        } else {
            _uiState.update { it.copy(selectedIds = setOf(track.id)) }
        }
    }

    fun onPlaylistTrackDoubleClick(index: Int, @Suppress("UNUSED_PARAMETER") track: Track) {
        playTrackAt(index)
    }

    fun onPlaylistTrackLongClick(track: Track) {
        _uiState.update { cur ->
            val next = if (track.id in cur.selectedIds) cur.selectedIds - track.id else cur.selectedIds + track.id
            cur.copy(selectedIds = next)
        }
    }

    fun selectAll() {
        _uiState.update { cur -> cur.copy(selectedIds = cur.tracks.map { it.id }.toSet()) }
    }

    fun selectNone() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun invertSelection() {
        _uiState.update { cur ->
            val allIds = cur.tracks.map { it.id }.toSet()
            cur.copy(selectedIds = allIds - cur.selectedIds)
        }
    }

    fun removeSelected() {
        val state = _uiState.value
        if (state.selectedIds.isEmpty()) {
            flashStatus("Long-press tracks to select before removing")
            return
        }
        val remaining = state.tracks.filterNot { it.id in state.selectedIds }
        replacePlaylistPreservingCurrent(remaining)
        flashStatus("Removed ${state.tracks.size - remaining.size} track(s)")
    }

    fun cropSelected() {
        val state = _uiState.value
        if (state.selectedIds.isEmpty()) {
            flashStatus("Long-press tracks to select before cropping")
            return
        }
        val kept = state.tracks.filter { it.id in state.selectedIds }
        replacePlaylistPreservingCurrent(kept)
        flashStatus("Cropped playlist to ${kept.size} track(s)")
    }

    fun clearPlaylist() {
        controller?.stop()
        controller?.clearMediaItems()
        ThorDspBus.clearVisualizer()
        _uiState.update {
            it.copy(
                tracks = emptyList(),
                currentTrackIndex = -1,
                selectedIds = emptySet(),
                isPlaying = false,
                isPaused = false,
                positionMs = 0L,
                durationMs = 0L
            )
        }
        persistQueueAsync(emptyList())
        flashStatus("Playlist cleared")
    }

    fun removeDeadFiles() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val current = _uiState.value.tracks
            val alive = current.filter { LocalFileScanner.isUriReadable(appContext, it.uri) }
            _uiState.update { it.copy(isScanning = false) }
            val removedCount = current.size - alive.size
            if (removedCount > 0) {
                replacePlaylistPreservingCurrent(alive)
                flashStatus("Removed $removedCount missing file(s)")
            } else {
                flashStatus("All ${current.size} tracks verified readable")
            }
        }
    }

    fun sortPlaylist(mode: PlaylistSortMode) {
        val cur = _uiState.value.tracks
        if (cur.size < 2) return
        val sorted = when (mode) {
            PlaylistSortMode.TITLE -> cur.sortedBy { it.title.lowercase() }
            PlaylistSortMode.ARTIST -> cur.sortedBy { "${it.artist.lowercase()}|${it.title.lowercase()}" }
            PlaylistSortMode.FILENAME -> cur.sortedBy { it.fileName.lowercase() }
            PlaylistSortMode.FOLDER -> cur.sortedBy { "${it.folderName.lowercase()}|${it.fileName.lowercase()}" }
            PlaylistSortMode.REVERSE -> cur.reversed()
            PlaylistSortMode.RANDOMIZE -> cur.shuffled()
        }
        replacePlaylistPreservingCurrent(sorted)
        flashStatus("Sorted playlist (${mode.name})")
    }

    fun moveSelectedUp() {
        val state = _uiState.value
        if (state.selectedIds.isEmpty() || state.tracks.size < 2) return
        val list = state.tracks.toMutableList()
        var moved = false
        for (i in 1 until list.size) {
            if (list[i].id in state.selectedIds && list[i - 1].id !in state.selectedIds) {
                val tmp = list[i - 1]; list[i - 1] = list[i]; list[i] = tmp
                moved = true
            }
        }
        if (moved) replacePlaylistPreservingCurrent(list, keepSelection = true)
    }

    fun moveSelectedDown() {
        val state = _uiState.value
        if (state.selectedIds.isEmpty() || state.tracks.size < 2) return
        val list = state.tracks.toMutableList()
        var moved = false
        for (i in list.lastIndex - 1 downTo 0) {
            if (list[i].id in state.selectedIds && list[i + 1].id !in state.selectedIds) {
                val tmp = list[i + 1]; list[i + 1] = list[i]; list[i] = tmp
                moved = true
            }
        }
        if (moved) replacePlaylistPreservingCurrent(list, keepSelection = true)
    }

    fun importPlaylistFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val imported = withContext(Dispatchers.IO) {
                val text = runCatching {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull() ?: return@withContext ImportedPlaylist(emptyList(), 0)
                val entries = PlaylistCodec.parseAuto(text, uri.lastPathSegment)
                var skippedHttp = 0
                val tracks = entries.mapNotNull { entry ->
                    val parsedUri = if (entry.uriOrPath.contains("://")) {
                        entry.uriOrPath
                    } else {
                        "file://${entry.uriOrPath}"
                    }
                    if (parsedUri.startsWith("http://", ignoreCase = true)) {
                        skippedHttp++
                        return@mapNotNull null
                    }
                    val isStream = parsedUri.startsWith("https://", ignoreCase = true)
                    val isHls = parsedUri.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
                    val parts = entry.displayTitle.split(" - ", limit = 2)
                    val artist = if (parts.size == 2) parts[0].trim() else ""
                    val title = if (parts.size == 2) parts[1].trim() else entry.displayTitle.ifBlank {
                        entry.uriOrPath.substringAfterLast('/')
                    }
                    Track(
                        uri = parsedUri,
                        title = title,
                        artist = artist,
                        fileName = entry.uriOrPath.substringAfterLast('/'),
                        durationMs = entry.durationSeconds * 1000L,
                        mimeType = if (isHls) "application/x-mpegURL" else "",
                        folderName = if (isStream) "Radio" else "",
                        isStream = isStream,
                        sourceType = if (isStream) SourceType.RADIO else SourceType.LOCAL
                    )
                }
                ImportedPlaylist(tracks, skippedHttp)
            }
            _uiState.update { it.copy(isScanning = false) }
            if (imported.tracks.isEmpty()) {
                flashStatus("Playlist file was empty or unreadable")
            } else {
                appendTracks(imported.tracks)
                val suffix = if (imported.skippedHttp > 0) {
                    " (skipped ${imported.skippedHttp} HTTP-only)"
                } else ""
                flashStatus("Imported ${imported.tracks.size} tracks from playlist$suffix")
            }
        }
    }

    fun exportPlaylistFile(uri: Uri) {
        val tracks = _uiState.value.tracks
        if (tracks.isEmpty()) {
            flashStatus("Nothing to save — playlist is empty")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val content = PlaylistCodec.writeM3u8(tracks)
            val ok = runCatching {
                appContext.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(content) }
                true
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                flashStatus(if (ok) "Saved ${tracks.size} tracks to .m3u8" else "Failed to write playlist file")
            }
        }
    }

    private fun replacePlaylistPreservingCurrent(newTracks: List<Track>, keepSelection: Boolean = false) {
        val curTrack = _uiState.value.currentTrack
        val wasPlaying = _uiState.value.isPlaying
        val posMs = controller?.currentPosition ?: _uiState.value.positionMs

        val newIdx = if (curTrack != null) {
            newTracks.indexOfFirst { it.id == curTrack.id }.takeIf { it >= 0 }
                ?: if (newTracks.isNotEmpty()) 0 else -1
        } else if (newTracks.isNotEmpty()) 0 else -1

        _uiState.update {
            it.copy(
                tracks = newTracks,
                currentTrackIndex = newIdx,
                selectedIds = if (keepSelection) it.selectedIds.intersect(newTracks.map { t -> t.id }.toSet()) else emptySet()
            )
        }

        val c = controller
        if (c != null) {
            if (newTracks.isEmpty()) {
                c.stop()
                c.clearMediaItems()
            } else {
                val safeIdx = newIdx.coerceIn(0, newTracks.lastIndex)
                val resumePos = if (curTrack != null && newTracks.getOrNull(safeIdx)?.id == curTrack.id) posMs else 0L
                c.setMediaItems(newTracks.map { it.toMediaItem() }, safeIdx, resumePos)
                c.prepare()
                if (wasPlaying) c.play()
            }
        }
        persistQueueAsync(newTracks)
    }

    // --- Dialog Controls ---

    fun setShowPresetsDialog(show: Boolean) {
        _uiState.update { it.copy(showPresetsDialog = show) }
    }

    fun openTrackInfo() {
        val state = _uiState.value
        val target = state.tracks.firstOrNull { it.id in state.selectedIds } ?: state.currentTrack
        if (target != null) {
            _uiState.update { it.copy(trackInfoTarget = target) }
        } else {
            flashStatus("No track selected")
        }
    }

    fun dismissTrackInfo() {
        _uiState.update { it.copy(trackInfoTarget = null) }
    }

    fun setShowAboutDialog(show: Boolean) {
        _uiState.update { it.copy(showAboutDialog = show) }
    }

    fun setShowSkinsDialog(show: Boolean) {
        _uiState.update { it.copy(showSkinsDialog = show) }
    }

    fun setShowAddStreamDialog(show: Boolean) {
        _uiState.update { it.copy(showAddStreamDialog = show, streamError = null) }
    }

    fun setShowAddPodcastDialog(show: Boolean) {
        _uiState.update { it.copy(showAddPodcastDialog = show, podcastError = null) }
    }

    fun setPlaylistFilter(filter: PlaylistFilter) {
        _uiState.update { it.copy(playlistFilter = filter) }
    }

    fun addPodcastFeed(url: String) {
        if (_uiState.value.isImportingPodcast) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingPodcast = true, podcastError = null) }
            val result = runCatching {
                val validated = UrlPolicy.requireHttps(url)
                val fetched = feedFetcher.fetchFeed(validated)
                val parsed = withContext(Dispatchers.IO) {
                    podcastParser.parse(fetched.body, validated)
                }
                val episodes = parsed.episodes.map { episode ->
                    episode.toPodcastTrack(validated, parsed.title, parsed.artworkUrl)
                }
                val feed = PodcastFeedEntity(
                    feedUrl = validated,
                    title = parsed.title,
                    author = parsed.author,
                    artworkUrl = parsed.artworkUrl,
                    description = parsed.description,
                    etag = fetched.etag,
                    lastModified = fetched.lastModified,
                    lastFetched = System.currentTimeMillis()
                )
                withContext(Dispatchers.IO) { dao.upsertPodcastFeed(feed) }
                parsed.title to episodes
            }
            _uiState.update { it.copy(isImportingPodcast = false) }
            result
                .onSuccess { (title, episodes) ->
                    val existing = _uiState.value.tracks.map { it.uri }.toSet()
                    val newTracks = episodes.filter { it.uri !in existing }
                    if (newTracks.isNotEmpty()) appendTracks(newTracks)
                    _uiState.update { it.copy(showAddPodcastDialog = false) }
                    flashStatus("Added ${newTracks.size} episodes from $title")
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(podcastError = error.message ?: "Could not load that podcast feed")
                    }
                }
        }
    }

    fun refreshPodcastFeeds() {
        viewModelScope.launch {
            val feeds = withContext(Dispatchers.IO) { dao.getPodcastFeeds() }
            if (feeds.isEmpty()) {
                flashStatus("No podcast feeds to refresh")
                return@launch
            }
            _uiState.update { it.copy(isScanning = true) }
            var added = 0
            var failed = 0
            for (feed in feeds) {
                val result = runCatching {
                    // Manual refresh intentionally bypasses validators so a feed that was
                    // previously truncated/updated is fully re-read. The background
                    // worker still uses ETag/Last-Modified.
                    val fetched = feedFetcher.fetchFeed(feed.feedUrl)
                    if (fetched.notModified) return@runCatching 0
                    val parsed = withContext(Dispatchers.IO) {
                        podcastParser.parse(fetched.body, feed.feedUrl)
                    }
                    val existing = _uiState.value.tracks.map { it.uri }.toSet()
                    val newTracks = parsed.episodes.map { episode ->
                        episode.toPodcastTrack(feed.feedUrl, parsed.title, parsed.artworkUrl)
                    }.filter { it.uri !in existing }
                    if (newTracks.isNotEmpty()) appendTracks(newTracks)
                    withContext(Dispatchers.IO) {
                        dao.upsertPodcastFeed(
                            feed.copy(
                                title = parsed.title,
                                author = parsed.author,
                                artworkUrl = parsed.artworkUrl,
                                description = parsed.description,
                                etag = fetched.etag,
                                lastModified = fetched.lastModified,
                                lastFetched = System.currentTimeMillis()
                            )
                        )
                    }
                    newTracks.size
                }
                result.onSuccess { added += it }
                result.onFailure { failed++ }
            }
            _uiState.update { it.copy(isScanning = false) }
            flashStatus(
                if (failed > 0) {
                    "Podcast refresh: $added new, $failed failed"
                } else {
                    "Podcast refresh: $added new episodes"
                }
            )
        }
    }


    fun setWifiOnlyStreams(enabled: Boolean) {
        _uiState.update { it.copy(wifiOnlyStreams = enabled) }
        viewModelScope.launch { prefs.saveWifiOnlyStreams(enabled) }
        flashStatus(if (enabled) "Streams: Wi-Fi only ON" else "Streams: mobile data allowed")
    }

    fun retryStream() {
        val c = controller ?: return
        if (!streamAllowed()) {
            flashStatus("Wi-Fi only is ON — connect to Wi-Fi or change it in About")
            return
        }
        val state = _uiState.value
        val index = state.currentTrackIndex
        if (index !in state.tracks.indices) return
        _uiState.update { it.copy(playbackError = null, isBuffering = true) }
        // Rebuild the queue entry so ExoPlayer leaves its error state cleanly.
        c.stop()
        c.setMediaItems(state.tracks.map { it.toMediaItem() }, index, 0L)
        c.prepare()
        c.play()
    }

    fun addStream(url: String, autoPlay: Boolean = true) {
        if (_uiState.value.isResolvingStream) return
        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingStream = true, streamError = null) }
            val result = runCatching { streamResolver.resolve(url) }
            _uiState.update { it.copy(isResolvingStream = false) }
            result
                .onSuccess { stream ->
                    val track = Track(
                        uri = stream.url,
                        title = stream.title,
                        artist = "",
                        durationMs = 0L,
                        mimeType = stream.mimeType,
                        folderName = "Radio",
                        isStream = true,
                        sourceType = SourceType.RADIO
                    )
                    val startIndex = _uiState.value.tracks.size
                    appendTracks(listOf(track))
                    val allowPlay = streamAllowed()
                    if (autoPlay && allowPlay) {
                        playTrackAt(startIndex)
                    }
                    _uiState.update { it.copy(showAddStreamDialog = false) }
                    flashStatus(
                        if (autoPlay && !allowPlay) {
                            "Station saved — Wi-Fi only is ON"
                        } else {
                            "Added stream: ${stream.title}"
                        }
                    )
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(streamError = error.message ?: "Could not resolve that stream")
                    }
                }
        }
    }

    fun selectSkin(skinId: String) {
        val skin = _skins.value.firstOrNull { it.id == skinId } ?: BuiltInSkins.ClassicSlate
        _activeSkin.value = skin
        viewModelScope.launch { prefs.saveSkinId(skin.id) }
        flashStatus("Skin applied: ${skin.name}")
    }

    fun importSkin(uri: Uri) {
        if (_uiState.value.isImportingSkin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingSkin = true) }
            flashStatus("Importing skin…")
            val result = skinRepository.install(uri)
            _uiState.update { it.copy(isImportingSkin = false) }
            result
                .onSuccess { skin ->
                    _skins.value = BuiltInSkins.all + skinRepository.loadInstalled()
                    _activeSkin.value = skin
                    prefs.saveSkinId(skin.id)
                    flashStatus("Skin imported: ${skin.name}")
                }
                .onFailure { error ->
                    flashStatus("Skin import failed: ${error.message ?: "unknown error"}")
                }
        }
    }

    fun deleteSkin(skinId: String) {
        viewModelScope.launch {
            val deleted = skinRepository.delete(skinId)
            _skins.value = BuiltInSkins.all + skinRepository.loadInstalled()
            if (_activeSkin.value.id == skinId) {
                _activeSkin.value = BuiltInSkins.ClassicSlate
                prefs.saveSkinId(BuiltInSkins.ClassicSlate.id)
            }
            flashStatus(if (deleted) "Skin removed" else "Could not remove skin")
        }
    }

    // --- Helpers ---

    private fun persistQueueAsync(tracks: List<Track>) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.replaceQueue(tracks)
        }
    }

    private fun saveCurrentPositionAsync() {
        val c = controller ?: return
        val idx = c.currentMediaItemIndex.coerceAtLeast(0)
        val pos = c.currentPosition.coerceAtLeast(0L)
        viewModelScope.launch { prefs.savePosition(idx, pos) }
    }

    private fun flashStatus(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
        viewModelScope.launch {
            delay(3000L)
            _uiState.update { if (it.statusMessage == msg) it.copy(statusMessage = null) else it }
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val playUri = downloadedPath
            .takeIf { it.isNotBlank() && File(it).isFile }
            ?.let { File(it).toUri() }
            ?: uri.toUri()
        return MediaItem.Builder()
        .setMediaId(id)
        .setUri(playUri)
        .apply { if (mimeType.isNotBlank()) setMimeType(mimeType) }
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .apply { if (artworkUrl.isNotBlank()) setArtworkUri(artworkUrl.toUri()) }
                .build()
        )
        .build()
    }

    private fun toExoRepeat(mode: RepeatMode): Int = when (mode) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun fromExoRepeat(mode: Int): RepeatMode = when (mode) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    override fun onCleared() {
        icyJob?.cancel()
        saveCurrentPositionAsync()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
        super.onCleared()
    }
}
