package com.thoramp.ui.decks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thoramp.ui.skin.ClassicPlaylistDeck
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.data.PlaylistFilter
import com.thoramp.data.SourceType
import com.thoramp.data.Track
import com.thoramp.data.skin.WszAtlases
import com.thoramp.ui.components.TransportGlyph
import com.thoramp.ui.components.WinampLedToggleButton
import com.thoramp.ui.components.WinampTextButton
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.components.WinampTransportButton
import coil.compose.AsyncImage
import com.thoramp.ui.theme.winampChassis
import com.thoramp.ui.theme.winampRecessedLcd

enum class PlaylistSortMode { TITLE, ARTIST, FILENAME, FOLDER, REVERSE, RANDOMIZE }

/**
 * Classic Winamp 2.x Playlist Editor:
 *  - Pitch-black list with white active track, green queued tracks, electric blue selection
 *  - Gold beveled vertical scrollbar track
 *  - Classic ADD / REM / SEL / MISC / LIST OPTS action bar + mini transport & duration LCD
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistDeck(
    tracks: List<Track>,
    currentTrackIndex: Int,
    selectedIds: Set<String>,
    positionMs: Long,
    isScanning: Boolean,
    singleTapToPlay: Boolean,
    statusMessage: String?,
    onTrackClick: (Int, Track) -> Unit,
    onTrackDoubleClick: (Int, Track) -> Unit,
    onTrackLongClick: (Track) -> Unit,
    onAddFolder: () -> Unit,
    onAddFiles: () -> Unit,
    onScanDeviceMusic: () -> Unit,
    onRemoveSelected: () -> Unit,
    onCropSelected: () -> Unit,
    onRemoveAll: () -> Unit,
    onRemoveDeadFiles: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    onInvertSelection: () -> Unit,
    onSort: (PlaylistSortMode) -> Unit,
    onMoveSelectedUp: () -> Unit,
    onMoveSelectedDown: () -> Unit,
    onShowTrackInfo: () -> Unit,
    onLoadPlaylist: () -> Unit,
    onSavePlaylist: () -> Unit,
    onPrev: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onEject: () -> Unit,
    onClosePlaylist: () -> Unit,
    onAddStream: () -> Unit,
    onAddPodcast: () -> Unit,
    onRefreshPodcasts: () -> Unit,
    playlistFilter: PlaylistFilter,
    onFilterChange: (PlaylistFilter) -> Unit,
    downloadingIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onDownloadEpisode: (Track) -> Unit,
    onManagePodcasts: () -> Unit,
    modifier: Modifier = Modifier,
    atlases: WszAtlases? = null
) {
    if (atlases?.pledit != null) {
        ClassicPlaylistDeck(
            tracks = tracks,
            currentTrackIndex = currentTrackIndex,
            selectedIds = selectedIds,
            positionMs = positionMs,
            isScanning = isScanning,
            singleTapToPlay = singleTapToPlay,
            statusMessage = statusMessage,
            onTrackClick = onTrackClick,
            onTrackDoubleClick = onTrackDoubleClick,
            onTrackLongClick = onTrackLongClick,
            onAddFolder = onAddFolder,
            onAddFiles = onAddFiles,
            onScanDeviceMusic = onScanDeviceMusic,
            onRemoveSelected = onRemoveSelected,
            onCropSelected = onCropSelected,
            onRemoveAll = onRemoveAll,
            onRemoveDeadFiles = onRemoveDeadFiles,
            onSelectAll = onSelectAll,
            onSelectNone = onSelectNone,
            onInvertSelection = onInvertSelection,
            onSort = onSort,
            onMoveSelectedUp = onMoveSelectedUp,
            onMoveSelectedDown = onMoveSelectedDown,
            onShowTrackInfo = onShowTrackInfo,
            onLoadPlaylist = onLoadPlaylist,
            onSavePlaylist = onSavePlaylist,
            onPrev = onPrev,
            onPlay = onPlay,
            onPause = onPause,
            onStop = onStop,
            onNext = onNext,
            onEject = onEject,
            onClosePlaylist = onClosePlaylist,
            onAddStream = onAddStream,
            onAddPodcast = onAddPodcast,
            onRefreshPodcasts = onRefreshPodcasts,
            playlistFilter = playlistFilter,
            onFilterChange = onFilterChange,
            downloadingIds = downloadingIds,
            downloadProgress = downloadProgress,
            onDownloadEpisode = onDownloadEpisode,
            onManagePodcasts = onManagePodcasts,
            atlases = atlases,
            modifier = modifier
        )
        return
    }

    val skin = LocalThorSkin.current.palette
    var showAddMenu by remember { mutableStateOf(false) }
    var showRemMenu by remember { mutableStateOf(false) }
    var showSelMenu by remember { mutableStateOf(false) }
    var showMiscMenu by remember { mutableStateOf(false) }
    var showListOptsMenu by remember { mutableStateOf(false) }
    var showJumpFilter by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }

    val listState = rememberLazyListState()

    // Keep track of original indices even when Jump-to-File filter is active
    val displayedEntries = remember(tracks, filterQuery, playlistFilter) {
        val query = filterQuery.trim().lowercase()
        tracks.mapIndexedNotNull { idx, track ->
            val matchesFilter = when (playlistFilter) {
                PlaylistFilter.ALL -> true
                PlaylistFilter.LOCAL -> track.sourceType == SourceType.LOCAL
                PlaylistFilter.RADIO -> track.sourceType == SourceType.RADIO
                PlaylistFilter.PODCASTS -> track.sourceType == SourceType.PODCAST
            }
            val matchesQuery = query.isBlank() ||
                track.displayLabel.lowercase().contains(query) ||
                track.fileName.lowercase().contains(query) ||
                track.album.lowercase().contains(query)
            if (matchesFilter && matchesQuery) idx to track else null
        }
    }

    // Auto-scroll gently to currently playing track when index changes
    LaunchedEffect(currentTrackIndex) {
        if (currentTrackIndex in tracks.indices && filterQuery.isBlank()) {
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == currentTrackIndex }
            if (!visible) {
                listState.animateScrollToItem(currentTrackIndex)
            }
        }
    }

    val totalDurationMs = remember(tracks) { tracks.sumOf { it.durationMs.coerceAtLeast(0L) } }
    val currentIsLive = tracks.getOrNull(currentTrackIndex)?.isStream == true
    val selectedDurationMs = remember(tracks, selectedIds, currentTrackIndex) {
        if (selectedIds.isNotEmpty()) {
            tracks.filter { it.id in selectedIds }.sumOf { it.durationMs.coerceAtLeast(0L) }
        } else {
            tracks.getOrNull(currentTrackIndex)?.durationMs ?: 0L
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .winampChassis()
            .padding(2.dp)
    ) {
        WinampTitleBar(
            title = "THOR-AMP PLAYLIST",
            active = true,
            onCloseClick = onClosePlaylist
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Optional classic "Jump to File" filter strip
            if (showJumpFilter) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    BasicTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = skin.LedGreen,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(skin.LedGreenBright),
                        modifier = Modifier
                            .weight(1f)
                            .winampRecessedLcd()
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        decorationBox = { inner ->
                            if (filterQuery.isEmpty()) {
                                Text(
                                    text = "JUMP TO FILE: type title, artist, album...",
                                    color = skin.LabelMuted,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            inner()
                        }
                    )
                    WinampTextButton(
                        text = "CLR",
                        onClick = {
                            filterQuery = ""
                            showJumpFilter = false
                        },
                        height = 24.dp,
                        fontSize = 9.sp
                    )
                }
            }

            // Source filter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlaylistFilter.entries.forEach { filter ->
                    WinampLedToggleButton(
                        text = filter.name,
                        active = playlistFilter == filter,
                        onClick = { onFilterChange(filter) },
                        height = 22.dp,
                        fontSize = 7.5.sp
                    )
                }
            }

            // Status banner when scanning USB-OTG / folders or exporting M3U8
            if (isScanning || !statusMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .winampRecessedLcd(bevelWidth = 1.dp)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isScanning) "SCANNING LOCAL STORAGE..." else statusMessage.orEmpty().uppercase(),
                        color = if (isScanning) skin.LedAmber else skin.LedGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // MAIN BLACK PLAYLIST WELL + GOLD VERTICAL SCROLLBAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .winampRecessedLcd(background = skin.PlaylistBg)
                        .padding(3.dp)
                ) {
                    if (displayedEntries.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (tracks.isEmpty()) "NO TRACKS IN PLAYLIST" else "NO MATCHING TRACKS",
                                color = skin.PlaylistTrackGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (tracks.isEmpty()) {
                                    "Tap ADD below to load a folder (Internal, SD, USB-OTG HDD) or scan device music."
                                } else {
                                    "Clear the Jump-to-File filter to view all ${tracks.size} tracks."
                                },
                                color = skin.LabelMuted,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(
                                items = displayedEntries,
                                key = { _, pair -> pair.second.id }
                            ) { _, (originalIndex, track) ->
                                val isCurrent = originalIndex == currentTrackIndex
                                val isSelected = track.id in selectedIds

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isSelected) skin.PlaylistSelectedBg else skin.PlaylistBg
                                        )
                                        .combinedClickable(
                                            onClick = { onTrackClick(originalIndex, track) },
                                            onDoubleClick = { onTrackDoubleClick(originalIndex, track) },
                                            onLongClick = { onTrackLongClick(track) }
                                        )
                                        .padding(horizontal = 5.dp, vertical = 4.5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (track.sourceType == SourceType.PODCAST &&
                                        track.artworkUrl.isNotBlank()
                                    ) {
                                        AsyncImage(
                                            model = track.artworkUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                    }
                                    Text(
                                        text = "${originalIndex + 1}. ${if (track.played) "✓ " else ""}${track.displayLabel}",
                                        color = if (isCurrent) skin.PlaylistCurrentWhite else skin.PlaylistTrackGreen,
                                        fontSize = 12.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    if (track.sourceType == SourceType.PODCAST) {
                                        val downloading = track.id in downloadingIds
                                        val progress = downloadProgress[track.id] ?: 0f
                                        val label = when {
                                            track.downloadedPath.isNotBlank() -> "✓"
                                            downloading -> "${(progress * 100).toInt()}%"
                                            else -> "DL"
                                        }
                                        Text(
                                            text = label,
                                            color = when {
                                                track.downloadedPath.isNotBlank() -> skin.PlaylistTrackGreen
                                                downloading -> skin.LedAmber
                                                else -> skin.LabelMuted
                                            },
                                            fontSize = 7.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier
                                                .clickable { onDownloadEpisode(track) }
                                                .padding(horizontal = 2.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    SourceBadge(track)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = track.formattedDuration,
                                        color = if (isCurrent) skin.PlaylistCurrentWhite else skin.PlaylistTrackGreen,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }

                // Classic Winamp Gold Vertical Scrollbar Track
                ClassicPlaylistScrollbar(
                    totalItems = displayedEntries.size,
                    firstVisible = listState.firstVisibleItemIndex,
                    visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1),
                    modifier = Modifier.width(12.dp).fillMaxHeight()
                )
            }

            // CLASSIC BOTTOM TOOLBAR: ADD | REM | SEL | MISC | LCD + MINI TRANSPORT | LIST OPTS
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // ADD menu
                Box {
                    WinampTextButton("ADD", onClick = { showAddMenu = true }, height = 34.dp, fontSize = 9.5.sp)
                    ClassicDropdown(expanded = showAddMenu, onDismiss = { showAddMenu = false }) {
                        ClassicMenuItem("ADD FOLDER (DEVICE / SD / USB-OTG)") { showAddMenu = false; onAddFolder() }
                        ClassicMenuItem("ADD AUDIO FILES...") { showAddMenu = false; onAddFiles() }
                        ClassicMenuItem("SCAN ALL DEVICE MUSIC") { showAddMenu = false; onScanDeviceMusic() }
                        ClassicMenuItem("ADD STREAM URL…") { showAddMenu = false; onAddStream() }
                        ClassicMenuItem("ADD PODCAST RSS…") { showAddMenu = false; onAddPodcast() }
                    }
                }

                // REM menu
                Box {
                    WinampTextButton("REM", onClick = { showRemMenu = true }, height = 34.dp, fontSize = 9.5.sp)
                    ClassicDropdown(expanded = showRemMenu, onDismiss = { showRemMenu = false }) {
                        ClassicMenuItem("REMOVE SELECTED (${selectedIds.size})") { showRemMenu = false; onRemoveSelected() }
                        ClassicMenuItem("CROP (KEEP SELECTED)") { showRemMenu = false; onCropSelected() }
                        ClassicMenuItem("REMOVE ALL") { showRemMenu = false; onRemoveAll() }
                        ClassicMenuItem("REMOVE DEAD / MISSING FILES") { showRemMenu = false; onRemoveDeadFiles() }
                    }
                }

                // SEL menu
                Box {
                    WinampTextButton("SEL", onClick = { showSelMenu = true }, height = 34.dp, fontSize = 9.5.sp)
                    ClassicDropdown(expanded = showSelMenu, onDismiss = { showSelMenu = false }) {
                        ClassicMenuItem("SELECT ALL") { showSelMenu = false; onSelectAll() }
                        ClassicMenuItem("SELECT ZERO") { showSelMenu = false; onSelectNone() }
                        ClassicMenuItem("INVERT SELECTION") { showSelMenu = false; onInvertSelection() }
                    }
                }

                // MISC menu
                Box {
                    WinampTextButton("MISC", onClick = { showMiscMenu = true }, height = 34.dp, fontSize = 9.5.sp)
                    ClassicDropdown(expanded = showMiscMenu, onDismiss = { showMiscMenu = false }) {
                        ClassicMenuItem("JUMP TO FILE / FILTER") { showMiscMenu = false; showJumpFilter = !showJumpFilter }
                        ClassicMenuItem("REFRESH PODCASTS") { showMiscMenu = false; onRefreshPodcasts() }
                        ClassicMenuItem("MANAGE PODCASTS") { showMiscMenu = false; onManagePodcasts() }
                        ClassicMenuItem("FILE INFO (TAGS)") { showMiscMenu = false; onShowTrackInfo() }
                        ClassicMenuItem("MOVE SELECTED UP") { showMiscMenu = false; onMoveSelectedUp() }
                        ClassicMenuItem("MOVE SELECTED DOWN") { showMiscMenu = false; onMoveSelectedDown() }
                        ClassicMenuItem("SORT BY TITLE") { showMiscMenu = false; onSort(PlaylistSortMode.TITLE) }
                        ClassicMenuItem("SORT BY ARTIST") { showMiscMenu = false; onSort(PlaylistSortMode.ARTIST) }
                        ClassicMenuItem("SORT BY FILENAME") { showMiscMenu = false; onSort(PlaylistSortMode.FILENAME) }
                        ClassicMenuItem("SORT BY FOLDER") { showMiscMenu = false; onSort(PlaylistSortMode.FOLDER) }
                        ClassicMenuItem("REVERSE LIST") { showMiscMenu = false; onSort(PlaylistSortMode.REVERSE) }
                        ClassicMenuItem("RANDOMIZE LIST") { showMiscMenu = false; onSort(PlaylistSortMode.RANDOMIZE) }
                    }
                }

                // Center mini LCD readout + mini transport controls (just like Winamp 2.x!)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .winampRecessedLcd(bevelWidth = 1.dp)
                            .padding(horizontal = 4.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = if (currentIsLive) {
                                "LIVE"
                            } else {
                                "${Track.formatDuration(selectedDurationMs)}/${Track.formatDuration(totalDurationMs)}"
                            },
                            color = skin.LedGreen,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                    ) {
                        WinampTransportButton(TransportGlyph.PREV, onPrev, height = 16.dp, modifier = Modifier.weight(1f))
                        WinampTransportButton(TransportGlyph.PLAY, onPlay, height = 16.dp, modifier = Modifier.weight(1f))
                        WinampTransportButton(TransportGlyph.PAUSE, onPause, height = 16.dp, modifier = Modifier.weight(1f))
                        WinampTransportButton(TransportGlyph.STOP, onStop, height = 16.dp, modifier = Modifier.weight(1f))
                        WinampTransportButton(TransportGlyph.NEXT, onNext, height = 16.dp, modifier = Modifier.weight(1f))
                        WinampTransportButton(TransportGlyph.EJECT, onEject, height = 16.dp, modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .winampRecessedLcd(bevelWidth = 1.dp)
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (currentIsLive) "LIVE" else Track.formatLedTimer(positionMs),
                                color = skin.LedGreen,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // LIST OPTS menu
                Box {
                    WinampTextButton("LIST", onClick = { showListOptsMenu = true }, height = 34.dp, fontSize = 9.5.sp)
                    ClassicDropdown(expanded = showListOptsMenu, onDismiss = { showListOptsMenu = false }) {
                        ClassicMenuItem("LOAD PLAYLIST (.M3U / .PLS)") { showListOptsMenu = false; onLoadPlaylist() }
                        ClassicMenuItem("SAVE PLAYLIST (.M3U8)") { showListOptsMenu = false; onSavePlaylist() }
                        ClassicMenuItem("NEW EMPTY PLAYLIST") { showListOptsMenu = false; onRemoveAll() }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassicPlaylistScrollbar(
    totalItems: Int,
    firstVisible: Int,
    visibleCount: Int,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Recessed scrollbar trough
        drawRect(color = Color(0xFF131722), topLeft = Offset.Zero, size = size)
        drawLine(skin.ChassisBorderDark, Offset(0f, 0f), Offset(0f, h), 1.5f)
        drawLine(skin.ChassisBorderLight.copy(alpha = 0.5f), Offset(w - 1f, 0f), Offset(w - 1f, h), 1f)

        val thumbMinH = 26.dp.toPx().coerceAtMost(h * 0.5f)
        val thumbH = if (totalItems <= visibleCount || totalItems == 0) {
            thumbMinH
        } else {
            (h * (visibleCount.toFloat() / totalItems.toFloat())).coerceIn(thumbMinH, h * 0.85f)
        }
        val maxScroll = (totalItems - visibleCount).coerceAtLeast(1)
        val progress = (firstVisible.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
        val thumbY = progress * (h - thumbH).coerceAtLeast(0f)

        // Gold beveled scrollbar thumb
        drawRect(
            brush = Brush.horizontalGradient(listOf(skin.GoldHighlight, skin.GoldMid, skin.GoldShadow)),
            topLeft = Offset(1.5f, thumbY),
            size = Size((w - 3f).coerceAtLeast(2f), thumbH)
        )
        drawLine(Color(0xFFFFF4C8), Offset(1.5f, thumbY), Offset(w - 1.5f, thumbY), 1.2f)
        drawLine(skin.ChassisBorderDark, Offset(1.5f, thumbY + thumbH), Offset(w - 1.5f, thumbY + thumbH), 1.2f)
    }
}

@Composable
internal fun ClassicDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val skin = LocalThorSkin.current.palette
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .background(skin.ChassisMid)
            .winampChassis()
    ) {
        content()
    }
}

@Composable
internal fun ClassicMenuItem(label: String, onClick: () -> Unit) {
    val skin = LocalThorSkin.current.palette
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                color = skin.LedGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        },
        onClick = onClick
    )
}


@Composable
private fun SourceBadge(track: Track) {
    val skin = LocalThorSkin.current.palette
    val (label, color) = when (track.sourceType) {
        SourceType.LOCAL -> "LOCAL" to skin.LabelMuted
        SourceType.RADIO -> "RADIO" to skin.LedGreen
        SourceType.PODCAST -> "PODCAST" to skin.LedAmber
    }
    Text(
        text = "[$label]",
        color = color,
        fontSize = 7.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace
    )
}
