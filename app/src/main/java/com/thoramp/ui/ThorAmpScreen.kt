package com.thoramp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.ui.skin.SkinsDialog
import com.thoramp.ui.skin.rememberWszAtlases
import com.thoramp.state.ThorViewModel
import com.thoramp.ui.decks.AboutPrivacyDialog
import com.thoramp.ui.decks.AddPodcastDialog
import com.thoramp.ui.decks.AddStreamDialog
import com.thoramp.ui.decks.EqPresetsDialog
import com.thoramp.ui.decks.EqualizerDeck
import com.thoramp.ui.decks.MainDeck
import com.thoramp.ui.decks.PlaylistDeck
import com.thoramp.ui.decks.PodcastFeedsDialog
import com.thoramp.ui.decks.TrackInfoDialog

/**
 * Responsive classic Winamp 3-deck layout:
 *  - Portrait phones: Iconic vertical stack (Main -> Equalizer -> Playlist filling remaining height)
 *  - Landscape / Tablets: Side-by-side docked Winamp layout (Main + EQ on left, Playlist on right)
 */
@Composable
fun ThorAmpScreen(
    viewModel: ThorViewModel,
    onPickFolder: () -> Unit,
    onPickFiles: () -> Unit,
    onScanDeviceMusic: () -> Unit,
    onLoadPlaylist: () -> Unit,
    onSavePlaylist: () -> Unit,
    onImportSkin: () -> Unit
) {
    val skin = LocalThorSkin.current.palette
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val eq by viewModel.eqState.collectAsStateWithLifecycle()
    val visualizer by viewModel.visualizer.collectAsStateWithLifecycle()
    val streamInfo by viewModel.streamInfo.collectAsStateWithLifecycle()
    val customPresets by viewModel.customPresets.collectAsStateWithLifecycle()
    val skins by viewModel.skins.collectAsStateWithLifecycle()
    val activeSkin by viewModel.activeSkin.collectAsStateWithLifecycle()
    val atlases = rememberWszAtlases(activeSkin)
    val podcastFeeds by viewModel.podcastFeeds.collectAsStateWithLifecycle()

    val mainDeckState = ui.toMainDeckState(eq, streamInfo)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(skin.AppBackdrop)
            .safeDrawingPadding()
            .padding(4.dp)
    ) {
        val isWide = maxWidth >= 640.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MainDeck(
                        state = mainDeckState,
                        visualizer = visualizer,
                        onPrev = viewModel::previous,
                        onPlay = viewModel::play,
                        onPause = viewModel::pause,
                        onStop = viewModel::stop,
                        onNext = viewModel::next,
                        onEject = onPickFolder,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleEq = viewModel::toggleShowEq,
                        onTogglePlaylist = viewModel::toggleShowPlaylist,
                        onToggleWindowShade = viewModel::toggleWindowShade,
                        onToggleTimeMode = viewModel::toggleTimeMode,
                        onCycleVisualizer = viewModel::cycleVisualizerMode,
                        onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                        onToggleSingleTap = viewModel::toggleSingleTapToPlay,
                        onVolumeChange = viewModel::setVolume,
                        onBalanceChange = viewModel::setBalance,
                        onSeekFinish = viewModel::seekToFraction,
                        onOpenTrackInfo = viewModel::openTrackInfo,
                        onOpenAbout = { viewModel.setShowAboutDialog(true) },
                        onRetryStream = viewModel::retryStream,
                        atlases = atlases
                    )

                    if (ui.showEq) {
                        EqualizerDeck(
                            eqState = eq,
                            onToggleEnabled = viewModel::toggleEqEnabled,
                            onToggleAuto = viewModel::toggleEqAuto,
                            onPreampChange = viewModel::updatePreamp,
                            onBandChange = viewModel::updateEqBand,
                            onOpenPresets = { viewModel.setShowPresetsDialog(true) },
                            onCloseEq = viewModel::toggleShowEq,
                            atlases = atlases
                        )
                    }
                }

                if (ui.showPlaylist) {
                    PlaylistDeck(
                        tracks = ui.tracks,
                        currentTrackIndex = ui.currentTrackIndex,
                        selectedIds = ui.selectedIds,
                        positionMs = ui.positionMs,
                        isScanning = ui.isScanning,
                        singleTapToPlay = ui.singleTapToPlay,
                        statusMessage = ui.statusMessage,
                        onTrackClick = viewModel::onPlaylistTrackClick,
                        onTrackDoubleClick = viewModel::onPlaylistTrackDoubleClick,
                        onTrackLongClick = viewModel::onPlaylistTrackLongClick,
                        onAddFolder = onPickFolder,
                        onAddFiles = onPickFiles,
                        onAddStream = { viewModel.setShowAddStreamDialog(true) },
                        onAddPodcast = { viewModel.setShowAddPodcastDialog(true) },
                        onRefreshPodcasts = viewModel::refreshPodcastFeeds,
                        playlistFilter = ui.playlistFilter,
                        onFilterChange = viewModel::setPlaylistFilter,
                        downloadingIds = ui.downloadingIds,
                        downloadProgress = ui.downloadProgress,
                        onDownloadEpisode = viewModel::downloadEpisode,
                        onManagePodcasts = { viewModel.setShowManagePodcastsDialog(true) },
                        onScanDeviceMusic = onScanDeviceMusic,
                        onRemoveSelected = viewModel::removeSelected,
                        onCropSelected = viewModel::cropSelected,
                        onRemoveAll = viewModel::clearPlaylist,
                        onRemoveDeadFiles = viewModel::removeDeadFiles,
                        onSelectAll = viewModel::selectAll,
                        onSelectNone = viewModel::selectNone,
                        onInvertSelection = viewModel::invertSelection,
                        onSort = viewModel::sortPlaylist,
                        onMoveSelectedUp = viewModel::moveSelectedUp,
                        onMoveSelectedDown = viewModel::moveSelectedDown,
                        onShowTrackInfo = viewModel::openTrackInfo,
                        onLoadPlaylist = onLoadPlaylist,
                        onSavePlaylist = onSavePlaylist,
                        onPrev = viewModel::previous,
                        onPlay = viewModel::play,
                        onPause = viewModel::pause,
                        onStop = viewModel::stop,
                        onNext = viewModel::next,
                        onEject = onPickFolder,
                        onClosePlaylist = viewModel::toggleShowPlaylist,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        atlases = atlases
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                MainDeck(
                    state = mainDeckState,
                    visualizer = visualizer,
                    onPrev = viewModel::previous,
                    onPlay = viewModel::play,
                    onPause = viewModel::pause,
                    onStop = viewModel::stop,
                    onNext = viewModel::next,
                    onEject = onPickFolder,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleEq = viewModel::toggleShowEq,
                    onTogglePlaylist = viewModel::toggleShowPlaylist,
                    onToggleWindowShade = viewModel::toggleWindowShade,
                    onToggleTimeMode = viewModel::toggleTimeMode,
                    onCycleVisualizer = viewModel::cycleVisualizerMode,
                    onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                    onToggleSingleTap = viewModel::toggleSingleTapToPlay,
                    onVolumeChange = viewModel::setVolume,
                    onBalanceChange = viewModel::setBalance,
                    onSeekFinish = viewModel::seekToFraction,
                    onOpenTrackInfo = viewModel::openTrackInfo,
                    onOpenAbout = { viewModel.setShowAboutDialog(true) },
                    onRetryStream = viewModel::retryStream,
                    atlases = atlases
                )

                if (ui.showEq) {
                    EqualizerDeck(
                        eqState = eq,
                        onToggleEnabled = viewModel::toggleEqEnabled,
                        onToggleAuto = viewModel::toggleEqAuto,
                        onPreampChange = viewModel::updatePreamp,
                        onBandChange = viewModel::updateEqBand,
                        onOpenPresets = { viewModel.setShowPresetsDialog(true) },
                        onCloseEq = viewModel::toggleShowEq,
                        atlases = atlases
                    )
                }

                if (ui.showPlaylist) {
                    PlaylistDeck(
                        tracks = ui.tracks,
                        currentTrackIndex = ui.currentTrackIndex,
                        selectedIds = ui.selectedIds,
                        positionMs = ui.positionMs,
                        isScanning = ui.isScanning,
                        singleTapToPlay = ui.singleTapToPlay,
                        statusMessage = ui.statusMessage,
                        onTrackClick = viewModel::onPlaylistTrackClick,
                        onTrackDoubleClick = viewModel::onPlaylistTrackDoubleClick,
                        onTrackLongClick = viewModel::onPlaylistTrackLongClick,
                        onAddFolder = onPickFolder,
                        onAddFiles = onPickFiles,
                        onAddStream = { viewModel.setShowAddStreamDialog(true) },
                        onAddPodcast = { viewModel.setShowAddPodcastDialog(true) },
                        onRefreshPodcasts = viewModel::refreshPodcastFeeds,
                        playlistFilter = ui.playlistFilter,
                        onFilterChange = viewModel::setPlaylistFilter,
                        downloadingIds = ui.downloadingIds,
                        downloadProgress = ui.downloadProgress,
                        onDownloadEpisode = viewModel::downloadEpisode,
                        onManagePodcasts = { viewModel.setShowManagePodcastsDialog(true) },
                        onScanDeviceMusic = onScanDeviceMusic,
                        onRemoveSelected = viewModel::removeSelected,
                        onCropSelected = viewModel::cropSelected,
                        onRemoveAll = viewModel::clearPlaylist,
                        onRemoveDeadFiles = viewModel::removeDeadFiles,
                        onSelectAll = viewModel::selectAll,
                        onSelectNone = viewModel::selectNone,
                        onInvertSelection = viewModel::invertSelection,
                        onSort = viewModel::sortPlaylist,
                        onMoveSelectedUp = viewModel::moveSelectedUp,
                        onMoveSelectedDown = viewModel::moveSelectedDown,
                        onShowTrackInfo = viewModel::openTrackInfo,
                        onLoadPlaylist = onLoadPlaylist,
                        onSavePlaylist = onSavePlaylist,
                        onPrev = viewModel::previous,
                        onPlay = viewModel::play,
                        onPause = viewModel::pause,
                        onStop = viewModel::stop,
                        onNext = viewModel::next,
                        onEject = onPickFolder,
                        onClosePlaylist = viewModel::toggleShowPlaylist,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        atlases = atlases
                    )
                }
            }
        }
    }

    if (ui.showPresetsDialog) {
        EqPresetsDialog(
            activePresetName = eq.activePresetName,
            customPresets = customPresets,
            onSelectPreset = viewModel::applyEqPreset,
            onSaveCustomPreset = viewModel::saveCustomEqPreset,
            onDeleteCustomPreset = viewModel::deleteCustomEqPreset,
            onDismiss = { viewModel.setShowPresetsDialog(false) }
        )
    }

    ui.trackInfoTarget?.let { target ->
        TrackInfoDialog(
            track = target,
            streamInfo = streamInfo,
            onDismiss = viewModel::dismissTrackInfo
        )
    }

    if (ui.showAboutDialog) {
        AboutPrivacyDialog(
            singleTapToPlay = ui.singleTapToPlay,
            keepScreenOn = ui.keepScreenOn,
            onToggleSingleTap = viewModel::toggleSingleTapToPlay,
            onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
            wifiOnlyStreams = ui.wifiOnlyStreams,
            onToggleWifiOnly = viewModel::setWifiOnlyStreams,
            onOpenSkins = {
                viewModel.setShowAboutDialog(false)
                viewModel.setShowSkinsDialog(true)
            },
            onDismiss = { viewModel.setShowAboutDialog(false) }
        )
    }

    if (ui.showAddStreamDialog) {
        AddStreamDialog(
            isResolving = ui.isResolvingStream,
            error = ui.streamError,
            wifiOnly = ui.wifiOnlyStreams,
            onToggleWifiOnly = viewModel::setWifiOnlyStreams,
            onAdd = viewModel::addStream,
            onDismiss = { viewModel.setShowAddStreamDialog(false) }
        )
    }

    if (ui.showAddPodcastDialog) {
        AddPodcastDialog(
            isImporting = ui.isImportingPodcast,
            error = ui.podcastError,
            onAdd = viewModel::addPodcastFeed,
            onDismiss = { viewModel.setShowAddPodcastDialog(false) }
        )
    }

    if (ui.showManagePodcastsDialog) {
        PodcastFeedsDialog(
            feeds = podcastFeeds,
            autoRefresh = ui.podcastAutoRefresh,
            isRefreshing = ui.isScanning,
            onToggleAutoRefresh = viewModel::setPodcastAutoRefresh,
            onRefresh = viewModel::refreshPodcastFeeds,
            onDeleteFeed = viewModel::deletePodcastFeed,
            onDismiss = { viewModel.setShowManagePodcastsDialog(false) }
        )
    }

    if (ui.showSkinsDialog) {
        SkinsDialog(
            skins = skins,
            activeSkinId = activeSkin.id,
            isImporting = ui.isImportingSkin,
            onApply = viewModel::selectSkin,
            onImport = onImportSkin,
            onDelete = viewModel::deleteSkin,
            onDismiss = { viewModel.setShowSkinsDialog(false) }
        )
    }
}
