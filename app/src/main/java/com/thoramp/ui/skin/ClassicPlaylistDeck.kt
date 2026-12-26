package com.thoramp.ui.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thoramp.data.PlaylistFilter
import com.thoramp.data.SourceType
import com.thoramp.data.Track
import com.thoramp.data.skin.SkinSprites
import com.thoramp.data.skin.SpriteRect
import com.thoramp.data.skin.WszAtlases
import com.thoramp.ui.decks.ClassicDropdown
import com.thoramp.ui.decks.ClassicMenuItem
import com.thoramp.ui.decks.PlaylistSortMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PLAYLIST_TOP = 20f
private val PLAYLIST_BOTTOM = 38f
private val PLAYLIST_LEFT = 12f
private val PLAYLIST_RIGHT = 20f

/**
 * Authentic resizable Winamp 2.x playlist editor.
 *
 * `pledit.bmp` is used as a 9-patch: fixed top corners/title, tiled topstrip,
 * tiled left/right rails, fixed bottom-left/right art with tiled filler. Buttons
 * are the skin's own ADD/REM/SEL/MISC/LIST sprites. The track list uses the
 * `pledit.txt` colors from the palette and a skin scrollbar handle.
 */
@Composable
fun ClassicPlaylistDeck(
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
    atlases: WszAtlases,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    val sheet = atlases.pledit ?: return
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showAddMenu by remember { mutableStateOf(false) }
    var showRemMenu by remember { mutableStateOf(false) }
    var showSelMenu by remember { mutableStateOf(false) }
    var showMiscMenu by remember { mutableStateOf(false) }
    var showListMenu by remember { mutableStateOf(false) }
    var pressedButton by remember { mutableStateOf<String?>(null) }

    val displayedTracks = remember(tracks, playlistFilter) {
        tracks.mapIndexed { index, track -> index to track }
            .filter { (_, track) ->
                when (playlistFilter) {
                    PlaylistFilter.ALL -> true
                    PlaylistFilter.LOCAL -> track.sourceType == SourceType.LOCAL
                    PlaylistFilter.RADIO -> track.sourceType == SourceType.RADIO
                    PlaylistFilter.PODCASTS -> track.sourceType == SourceType.PODCAST
                }
            }
    }

    LaunchedEffect(currentTrackIndex, displayedTracks.size, playlistFilter) {
        val position = displayedTracks.indexOfFirst { it.first == currentTrackIndex }
        if (position >= 0) {
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == position }
            if (!visible) listState.animateScrollToItem(position)
        }
    }

    val totalDuration = remember(tracks) { tracks.sumOf { it.durationMs.coerceAtLeast(0L) } }
    val currentIsLive = tracks.getOrNull(currentTrackIndex)?.isStream == true
    val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
    val scrollFraction = if (displayedTracks.size <= visibleCount) {
        0f
    } else {
        (listState.firstVisibleItemIndex.toFloat() / (displayedTracks.size - visibleCount).toFloat())
            .coerceIn(0f, 1f)
    }
    val filterHeight = 18f

    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val listTop = PLAYLIST_TOP + filterHeight
        val listBottom = h - PLAYLIST_BOTTOM
        val listHeight = (listBottom - listTop).coerceAtLeast(1f)

        Box(Modifier.fillMaxSize().background(skin.PlaylistBg)) {
            Canvas(Modifier.fillMaxSize()) {
                drawPlaylistChrome(sheet, w, h, scrollFraction, skin, density, pressedButton)
            }

            // Filter chips live inside the list centre, never over the skin rails.
            if (!isScanning && statusMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .offset(PLAYLIST_LEFT.dp, PLAYLIST_TOP.dp)
                        .size((w - PLAYLIST_LEFT - PLAYLIST_RIGHT).dp, filterHeight.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlaylistFilter.entries.forEach { filter ->
                        Text(
                            text = filter.name,
                            color = if (playlistFilter == filter) skin.LedGreenBright else skin.LabelMuted,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .clickable { onFilterChange(filter) }
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Track list inside the rails
            Box(
                modifier = Modifier
                    .offset(PLAYLIST_LEFT.dp, listTop.dp)
                    .size((w - PLAYLIST_LEFT - PLAYLIST_RIGHT).dp, listHeight.dp)
            ) {
                if (displayedTracks.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (tracks.isEmpty()) "NO TRACKS IN PLAYLIST" else "NO MATCHING TRACKS",
                            color = skin.PlaylistTrackGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Tap ADD below to load a folder or scan device music.",
                            color = skin.LabelMuted,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(
                            items = displayedTracks,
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
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${originalIndex + 1}. ${if (track.played) "✓ " else ""}${track.displayLabel}",
                                    color = if (isCurrent) skin.PlaylistCurrentWhite else skin.PlaylistTrackGreen,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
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
                                Text(
                                    text = "[${track.sourceType.name}]",
                                    color = when (track.sourceType) {
                                        SourceType.LOCAL -> skin.LabelMuted
                                        SourceType.RADIO -> skin.LedGreen
                                        SourceType.PODCAST -> skin.LedAmber
                                    },
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = track.formattedDuration,
                                    color = if (isCurrent) skin.PlaylistCurrentWhite else skin.PlaylistTrackGreen,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }

            // Scan / status line over the top of the list
            if (isScanning || !statusMessage.isNullOrBlank()) {
                Text(
                    text = if (isScanning) "SCANNING LOCAL STORAGE..." else statusMessage.orEmpty().uppercase(),
                    color = if (isScanning) skin.LedAmber else skin.LedGreen,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset((PLAYLIST_LEFT + 2f).dp, (PLAYLIST_TOP + 1f).dp)
                        .size((w - PLAYLIST_LEFT - PLAYLIST_RIGHT - 4f).dp, 11.dp)
                )
            }

            // Running time + transport live inside the skin's bottom-right art.
            Text(
                text = if (currentIsLive) {
                    "LIVE"
                } else {
                    "${Track.formatDuration(positionMs)}/${Track.formatDuration(totalDuration)}"
                },
                color = skin.LedGreen,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                modifier = Modifier
                    .offset((w - 143f).dp, (h - 29f).dp)
                    .size(64.dp, 11.dp)
            )

            // --- titlebar buttons -------------------------------------------
            ClassicTapArea(w - 11f, 3f, 9f, 9f, onClosePlaylist)
            ClassicTapArea(w - 21f, 3f, 9f, 9f, onClosePlaylist)

            // --- bottom action bar -------------------------------------------
            PlaylistMenuButton(
                x = 14f, y = h - 30f,
                expanded = showAddMenu,
                pressed = pressedButton == "add",
                onPressedChange = { pressedButton = if (it) "add" else null },
                onOpen = { showAddMenu = true },
                onDismiss = { showAddMenu = false }
            ) {
                ClassicMenuItem("ADD FOLDER (DEVICE / SD / USB-OTG)") { showAddMenu = false; onAddFolder() }
                ClassicMenuItem("ADD AUDIO FILES...") { showAddMenu = false; onAddFiles() }
                ClassicMenuItem("SCAN ALL DEVICE MUSIC") { showAddMenu = false; onScanDeviceMusic() }
                ClassicMenuItem("ADD STREAM URL…") { showAddMenu = false; onAddStream() }
                ClassicMenuItem("ADD PODCAST RSS…") { showAddMenu = false; onAddPodcast() }
            }
            PlaylistMenuButton(
                x = 43f, y = h - 30f,
                expanded = showRemMenu,
                pressed = pressedButton == "rem",
                onPressedChange = { pressedButton = if (it) "rem" else null },
                onOpen = { showRemMenu = true },
                onDismiss = { showRemMenu = false }
            ) {
                ClassicMenuItem("REMOVE SELECTED (${selectedIds.size})") { showRemMenu = false; onRemoveSelected() }
                ClassicMenuItem("CROP (KEEP SELECTED)") { showRemMenu = false; onCropSelected() }
                ClassicMenuItem("REMOVE ALL") { showRemMenu = false; onRemoveAll() }
                ClassicMenuItem("REMOVE DEAD / MISSING FILES") { showRemMenu = false; onRemoveDeadFiles() }
            }
            PlaylistMenuButton(
                x = 72f, y = h - 30f,
                expanded = showSelMenu,
                pressed = pressedButton == "sel",
                onPressedChange = { pressedButton = if (it) "sel" else null },
                onOpen = { showSelMenu = true },
                onDismiss = { showSelMenu = false }
            ) {
                ClassicMenuItem("SELECT ALL") { showSelMenu = false; onSelectAll() }
                ClassicMenuItem("SELECT ZERO") { showSelMenu = false; onSelectNone() }
                ClassicMenuItem("INVERT SELECTION") { showSelMenu = false; onInvertSelection() }
            }
            PlaylistMenuButton(
                x = 101f, y = h - 30f,
                expanded = showMiscMenu,
                pressed = pressedButton == "misc",
                onPressedChange = { pressedButton = if (it) "misc" else null },
                onOpen = { showMiscMenu = true },
                onDismiss = { showMiscMenu = false }
            ) {
                ClassicMenuItem("FILE INFO (TAGS)") { showMiscMenu = false; onShowTrackInfo() }
                ClassicMenuItem("REFRESH PODCASTS") { showMiscMenu = false; onRefreshPodcasts() }
                ClassicMenuItem("MANAGE PODCASTS") { showMiscMenu = false; onManagePodcasts() }
                ClassicMenuItem("MOVE SELECTED UP") { showMiscMenu = false; onMoveSelectedUp() }
                ClassicMenuItem("MOVE SELECTED DOWN") { showMiscMenu = false; onMoveSelectedDown() }
                ClassicMenuItem("SORT BY TITLE") { showMiscMenu = false; onSort(PlaylistSortMode.TITLE) }
                ClassicMenuItem("SORT BY ARTIST") { showMiscMenu = false; onSort(PlaylistSortMode.ARTIST) }
                ClassicMenuItem("SORT BY FILENAME") { showMiscMenu = false; onSort(PlaylistSortMode.FILENAME) }
                ClassicMenuItem("SORT BY FOLDER") { showMiscMenu = false; onSort(PlaylistSortMode.FOLDER) }
                ClassicMenuItem("REVERSE LIST") { showMiscMenu = false; onSort(PlaylistSortMode.REVERSE) }
                ClassicMenuItem("RANDOMIZE LIST") { showMiscMenu = false; onSort(PlaylistSortMode.RANDOMIZE) }
            }
            PlaylistMenuButton(
                x = w - 44f, y = h - 30f,
                expanded = showListMenu,
                pressed = pressedButton == "list",
                onPressedChange = { pressedButton = if (it) "list" else null },
                onOpen = { showListMenu = true },
                onDismiss = { showListMenu = false }
            ) {
                ClassicMenuItem("LOAD PLAYLIST (.M3U / .PLS)") { showListMenu = false; onLoadPlaylist() }
                ClassicMenuItem("SAVE PLAYLIST (.M3U8)") { showListMenu = false; onSavePlaylist() }
                ClassicMenuItem("NEW EMPTY PLAYLIST") { showListMenu = false; onRemoveAll() }
            }

            // Transport hit areas over the skin's bottom-right buttons
            val transportY = h - 16f
            val transportX = (w - 150f) + 3f
            ClassicTapArea(transportX, transportY, 10f, 10f, onPrev)
            ClassicTapArea(transportX + 10f, transportY, 10f, 10f, onPlay)
            ClassicTapArea(transportX + 20f, transportY, 10f, 10f, onPause)
            ClassicTapArea(transportX + 30f, transportY, 10f, 10f, onStop)
            ClassicTapArea(transportX + 40f, transportY, 10f, 10f, onNext)
            ClassicTapArea(transportX + 50f, transportY, 10f, 10f, onEject)

            // Scrollbar interaction rail
            Box(
                modifier = Modifier
                    .offset((w - PLAYLIST_RIGHT).dp, PLAYLIST_TOP.dp)
                    .size(PLAYLIST_RIGHT.dp, listHeight.dp)
                    .pointerInput(tracks.size, listHeight) {
                        detectDragGestures { change, _ ->
                            val fraction = (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                            val target = (fraction * (displayedTracks.size - 1).coerceAtLeast(0)).toInt()
                            scope.launch { listState.scrollToItem(target) }
                        }
                    }
            )
        }
    }
}

@Composable
private fun PlaylistMenuButton(
    x: Float,
    y: Float,
    expanded: Boolean,
    pressed: Boolean,
    onPressedChange: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(Modifier.offset(x.dp, y.dp).size(22.dp, 18.dp)) {
        ClassicPressArea(
            x = 0f, y = 0f, width = 22f, height = 18f,
            onPressedChange = onPressedChange,
            onClick = onOpen
        )
        ClassicDropdown(expanded = expanded, onDismiss = onDismiss, content = content)
    }
}

private fun DrawScope.drawPlaylistChrome(
    sheet: ImageBitmap,
    widthDp: Float,
    heightDp: Float,
    scrollFraction: Float,
    skin: SkinPalette,
    unit: Float,
    pressedButton: String?
) {
    val u = unit
    val w = widthDp
    val h = heightDp
    drawRect(skin.PlaylistBg)

    // Top bar: 25 corner | 100 title | tiled 25 | 25 corner
    val top = PLAYLIST_TOP
    blitPx(sheet, SkinSprites.PLAYLIST_TOP_LEFT, 0f, 0f, u)
    blitPx(sheet, SkinSprites.PLAYLIST_TITLE, 25f, 0f, u)
    var x = 125f
    val topRight = w - 25f
    while (x < topRight) {
        val tileWidth = 25f
        val drawWidth = (topRight - x).coerceAtMost(tileWidth)
        blitCropped(sheet, SkinSprites.PLAYLIST_TOP_TILE, x, 0f, drawWidth, top, u)
        x += tileWidth
    }
    blitPx(sheet, SkinSprites.PLAYLIST_TOP_RIGHT, topRight, 0f, u)

    // Side rails: stretch a single middle row so 29 px sprites do not seam.
    val middleBottom = h - PLAYLIST_BOTTOM
    val railHeight = (middleBottom - top).coerceAtLeast(1f)
    blitTiledVertically(sheet, SkinSprites.PLAYLIST_LEFT_TILE, 0f, top, PLAYLIST_LEFT, railHeight, u)
    blitTiledVertically(
        sheet, SkinSprites.PLAYLIST_RIGHT_TILE,
        w - PLAYLIST_RIGHT, top, PLAYLIST_RIGHT, railHeight, u
    )

    // Bottom bar
    val bottomY = middleBottom
    blitPx(sheet, SkinSprites.PLAYLIST_BOTTOM_LEFT, 0f, bottomY, u)
    var bx = 125f
    val bottomRightX = (w - 150f).coerceAtLeast(125f)
    while (bx < bottomRightX) {
        val tileWidth = 25f
        blitCropped(sheet, SkinSprites.PLAYLIST_BOTTOM_TILE, bx, bottomY, tileWidth, PLAYLIST_BOTTOM, u)
        bx += tileWidth
    }
    blitPx(sheet, SkinSprites.PLAYLIST_BOTTOM_RIGHT, bottomRightX, bottomY, u)

    // Window buttons
    blitPx(sheet, SkinSprites.PLAYLIST_SHADE, w - 21f, 3f, u)
    blitPx(sheet, SkinSprites.PLAYLIST_CLOSE, w - 11f, 3f, u)

    // Pressed button highlights
    val buttonY = h - 30f
    when (pressedButton) {
        "add" -> blitPx(sheet, SkinSprites.PLAYLIST_ADD_SELECTED, 14f, buttonY, u)
        "rem" -> blitPx(sheet, SkinSprites.PLAYLIST_REM_SELECTED, 43f, buttonY, u)
        "sel" -> blitPx(sheet, SkinSprites.PLAYLIST_SEL_SELECTED, 72f, buttonY, u)
        "misc" -> blitPx(sheet, SkinSprites.PLAYLIST_MISC_SELECTED, 101f, buttonY, u)
        "list" -> blitPx(sheet, SkinSprites.PLAYLIST_LIST_SELECTED, w - 44f, buttonY, u)
    }

    // Scrollbar handle
    val handleTravel = (middleBottom - top - 18f).coerceAtLeast(1f)
    val handleY = top + scrollFraction * handleTravel
    blitPx(sheet, SkinSprites.PLAYLIST_SCROLL_HANDLE, w - 15f, handleY, u)
}

private fun DrawScope.blitTiledVertically(
    sheet: ImageBitmap,
    rect: SpriteRect,
    x: Float,
    y: Float,
    drawWidth: Float,
    drawHeight: Float,
    unit: Float
) {
    val sourceY = rect.y + rect.height / 2
    if (rect.x + rect.width > sheet.width || sourceY >= sheet.height) return
    drawImage(
        image = sheet,
        srcOffset = IntOffset(rect.x, sourceY),
        srcSize = IntSize(rect.width, 1),
        dstOffset = IntOffset((x * unit).roundToInt(), (y * unit).roundToInt()),
        dstSize = IntSize(
            (drawWidth * unit).roundToInt().coerceAtLeast(1),
            (drawHeight * unit).roundToInt().coerceAtLeast(1)
        ),
        filterQuality = FilterQuality.None
    )
}

private fun DrawScope.blitPx(
    sheet: ImageBitmap,
    rect: SpriteRect,
    x: Float,
    y: Float,
    unit: Float
) {
    blitCropped(sheet, rect, x, y, rect.width.toFloat(), rect.height.toFloat(), unit)
}

private fun DrawScope.blitCropped(
    sheet: ImageBitmap,
    rect: SpriteRect,
    x: Float,
    y: Float,
    drawWidth: Float,
    drawHeight: Float,
    unit: Float
) {
    val srcWidth = drawWidth.roundToInt().coerceIn(1, rect.width)
    val srcHeight = drawHeight.roundToInt().coerceIn(1, rect.height)
    if (rect.x + srcWidth > sheet.width || rect.y + srcHeight > sheet.height) return
    drawImage(
        image = sheet,
        srcOffset = IntOffset(rect.x, rect.y),
        srcSize = IntSize(srcWidth, srcHeight),
        dstOffset = IntOffset((x * unit).roundToInt(), (y * unit).roundToInt()),
        dstSize = IntSize(
            (drawWidth * unit).roundToInt().coerceAtLeast(1),
            (drawHeight * unit).roundToInt().coerceAtLeast(1)
        ),
        filterQuality = FilterQuality.None
    )
}
