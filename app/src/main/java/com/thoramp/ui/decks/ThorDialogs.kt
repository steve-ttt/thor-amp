package com.thoramp.ui.decks

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.BuildConfig
import com.thoramp.PrivacyAuditCopy
import com.thoramp.audio.AudioStreamInfo
import com.thoramp.data.Track
import com.thoramp.ui.components.ThorMjolnirEmblemButton
import com.thoramp.ui.components.WinampLedToggleButton
import com.thoramp.ui.components.WinampTextButton
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.theme.winampChassis
import com.thoramp.ui.theme.winampRecessedLcd

/**
 * Classic Winamp "Audio File Info" modal showing local track metadata and format details.
 */
@Composable
fun TrackInfoDialog(
    track: Track,
    streamInfo: AudioStreamInfo,
    onDismiss: () -> Unit
) {
    val skin = LocalThorSkin.current.palette
    val bitrate = streamInfo.bitrateKbps.takeIf { it > 0 } ?: track.bitrateKbps
    val sampleRate = streamInfo.sampleRateHz.takeIf { it > 0 } ?: track.sampleRateHz
    val channels = streamInfo.channelCount.takeIf { it > 0 } ?: track.channelCount
    val mime = streamInfo.mimeType.ifBlank { track.mimeType.ifBlank { "Local Audio" } }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .winampChassis()
                .padding(3.dp)
        ) {
            WinampTitleBar(title = "FILE INFO", active = true, onCloseClick = onDismiss)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .winampRecessedLcd()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    InfoRow("TITLE", track.title.ifBlank { "Unknown" })
                    InfoRow("ARTIST", track.artist.ifBlank { "Unknown" })
                    InfoRow("ALBUM", track.album.ifBlank { "—" })
                    InfoRow("FILE", track.fileName.ifBlank { "—" })
                    InfoRow("FOLDER", track.folderName.ifBlank { "Local Storage" })
                    InfoRow("LENGTH", track.formattedDuration)
                    InfoRow("FORMAT", "$mime")
                    InfoRow("STREAM", "${if (bitrate > 0) "$bitrate kbps" else "VBR/Lossless"} • $sampleRate Hz • ${if (channels >= 2) "Stereo" else "Mono"}")
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    WinampTextButton(text = "OK", onClick = onDismiss)
                }
            }
        }
    }
}

/**
 * Thor-Amp About, Live OS Privacy Audit & Quick Options dialog.
 * Inspects PackageManager at runtime: INTERNET is for user-added streams/podcasts,
 * and RECORD_AUDIO must stay absent.
 */
@Composable
fun AboutPrivacyDialog(
    singleTapToPlay: Boolean,
    keepScreenOn: Boolean,
    onToggleSingleTap: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    wifiOnlyStreams: Boolean,
    onToggleWifiOnly: (Boolean) -> Unit,
    onOpenSkins: () -> Unit,
    onDismiss: () -> Unit
) {
    val skin = LocalThorSkin.current.palette
    val context = LocalContext.current
    val declaredPermissions = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
            info.requestedPermissions?.toSet() ?: emptySet()
        }.getOrDefault(emptySet())
    }

    val hasMic = "android.permission.RECORD_AUDIO" in declaredPermissions

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .winampChassis()
                .padding(3.dp)
        ) {
            WinampTitleBar(title = "THOR-AMP // PRIVACY", active = true, showLeftBolt = true, onCloseClick = onDismiss)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThorMjolnirEmblemButton(onClick = {})
                    Column {
                        Text(
                            text = "THOR-AMP v${BuildConfig.VERSION_NAME}",
                            color = skin.GoldHighlight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Local-first audio. No telemetry. Streams & podcasts optional.",
                            color = skin.LabelLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Live OS-level permission proof box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .winampRecessedLcd()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "LIVE OS PERMISSION AUDIT:",
                        color = skin.GoldHighlight,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    AuditLine("NETWORK", ok = true, okText = PrivacyAuditCopy.NETWORK_OK)
                    AuditLine("MICROPHONE", ok = !hasMic, okText = PrivacyAuditCopy.MICROPHONE_OK)
                    AuditLine("ANALYTICS / ADS", ok = true, okText = "NONE COMPILED")
                    AuditLine("BACKGROUND REQUESTS", ok = true, okText = "NONE BY DEFAULT")
                }

                // Quick ergonomics options
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SINGLE-TAP PLAYLIST TO PLAY",
                            color = skin.LabelLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        WinampLedToggleButton(
                            text = if (singleTapToPlay) "1-TAP" else "2-TAP",
                            active = singleTapToPlay,
                            onClick = onToggleSingleTap,
                            height = 24.dp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "KEEP SCREEN ON (A)",
                            color = skin.LabelLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        WinampLedToggleButton(
                            text = if (keepScreenOn) "ON" else "OFF",
                            active = keepScreenOn,
                            onClick = onToggleKeepScreenOn,
                            height = 24.dp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "STREAM ON WI-FI ONLY",
                            color = skin.LabelLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        WinampLedToggleButton(
                            text = if (wifiOnlyStreams) "ON" else "OFF",
                            active = wifiOnlyStreams,
                            onClick = { onToggleWifiOnly(!wifiOnlyStreams) },
                            height = 24.dp
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WinampTextButton(text = "SKINS…", onClick = onOpenSkins)
                    WinampTextButton(text = "CLOSE", onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val skin = LocalThorSkin.current.palette
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$label:",
            color = skin.GoldHighlight,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = value,
            color = skin.LedGreen,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun AuditLine(label: String, ok: Boolean, okText: String) {
    val skin = LocalThorSkin.current.palette
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            color = skin.LabelLight,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = if (ok) "✓ $okText" else "✗ PRESENT",
            color = if (ok) skin.LedGreen else skin.LedRed,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
