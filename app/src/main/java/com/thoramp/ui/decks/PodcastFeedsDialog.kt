package com.thoramp.ui.decks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.thoramp.data.PodcastFeedEntity
import com.thoramp.ui.components.WinampLedToggleButton
import com.thoramp.ui.components.WinampTextButton
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.ui.theme.winampChassis
import com.thoramp.ui.theme.winampRecessedLcd

/** Feed management: auto-refresh toggle, manual refresh and per-feed delete. */
@Composable
fun PodcastFeedsDialog(
    feeds: List<PodcastFeedEntity>,
    autoRefresh: Boolean,
    isRefreshing: Boolean,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onDeleteFeed: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val skin = LocalThorSkin.current.palette
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .winampChassis()
                .padding(3.dp)
        ) {
            WinampTitleBar(title = "MANAGE PODCASTS", active = true, onCloseClick = onDismiss)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (feeds.isEmpty()) {
                    Text(
                        text = "NO PODCAST FEEDS ADDED",
                        color = skin.LabelMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(feeds, key = { it.feedUrl }) { feed ->
                            FeedRow(feed = feed, onDelete = { onDeleteFeed(feed.feedUrl) })
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "AUTO-REFRESH (24H)",
                            color = skin.LabelLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Off by default. WorkManager only runs when enabled.",
                            color = skin.LabelMuted,
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    WinampLedToggleButton(
                        text = if (autoRefresh) "ON" else "OFF",
                        active = autoRefresh,
                        onClick = { onToggleAutoRefresh(!autoRefresh) },
                        height = 24.dp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isRefreshing) {
                        Text(
                            text = "REFRESHING…",
                            color = skin.LedAmber,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                    WinampTextButton(text = "REFRESH NOW", onClick = onRefresh)
                    WinampTextButton(text = "CLOSE", onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun FeedRow(feed: PodcastFeedEntity, onDelete: () -> Unit) {
    val skin = LocalThorSkin.current.palette
    var confirmDelete by remember(feed.feedUrl) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .winampRecessedLcd(bevelWidth = 1.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = feed.title,
                color = skin.LedGreen,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = feed.author.ifBlank { feed.feedUrl },
                color = skin.LabelMuted,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = if (confirmDelete) "SURE?" else "DEL",
            color = if (confirmDelete) skin.LedRed else skin.LabelMuted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .clickable {
                    if (confirmDelete) onDelete() else confirmDelete = true
                }
                .padding(4.dp)
        )
    }
}
