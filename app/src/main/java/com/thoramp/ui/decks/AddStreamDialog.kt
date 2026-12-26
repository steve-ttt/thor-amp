package com.thoramp.ui.decks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.thoramp.ui.components.WinampLedToggleButton
import com.thoramp.ui.components.WinampTextButton
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.ui.theme.winampChassis
import com.thoramp.ui.theme.winampRecessedLcd

/**
 * HTTPS stream / radio URL importer. PLS, M3U, HLS and direct audio URLs are
 * resolved by the ViewModel, which also starts playback on success.
 */
@Composable
fun AddStreamDialog(
    isResolving: Boolean,
    error: String?,
    wifiOnly: Boolean,
    onToggleWifiOnly: (Boolean) -> Unit,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val skin = LocalThorSkin.current.palette
    var url by remember { mutableStateOf("") }

    Dialog(onDismissRequest = { if (!isResolving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .winampChassis()
                .padding(3.dp)
        ) {
            WinampTitleBar(
                title = "ADD STREAM URL",
                active = true,
                onCloseClick = { if (!isResolving) onDismiss() }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "PASTE AN HTTPS RADIO OR STREAM URL",
                    color = skin.LabelLight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .winampRecessedLcd(bevelWidth = 1.dp)
                        .padding(8.dp)
                ) {
                    if (url.isEmpty()) {
                        Text(
                            text = "https://radio.example.com/stream.pls",
                            color = skin.LabelMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    BasicTextField(
                        value = url,
                        onValueChange = { url = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = skin.LedGreen,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(skin.LedGreenBright),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "PLS · M3U · M3U8/HLS · direct MP3/AAC/OGG. HTTPS only.",
                    color = skin.LabelMuted,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WinampLedToggleButton(
                        text = "WI-FI ONLY",
                        active = wifiOnly,
                        onClick = { onToggleWifiOnly(!wifiOnly) },
                        height = 24.dp,
                        fontSize = 8.5.sp
                    )
                    Text(
                        text = if (wifiOnly) {
                            "Stations only start on Wi-Fi/Ethernet."
                        } else {
                            "Mobile data allowed for streams."
                        },
                        color = skin.LabelMuted,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                if (isResolving) {
                    Text(
                        text = "RESOLVING STREAM…",
                        color = skin.LedAmber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                error?.let {
                    Text(
                        text = it.uppercase(),
                        color = skin.LedRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, androidx.compose.ui.Alignment.End),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    WinampTextButton(
                        text = if (isResolving) "RESOLVING…" else "ADD STREAM",
                        onClick = { if (!isResolving && url.isNotBlank()) onAdd(url) }
                    )
                    WinampTextButton(
                        text = "CANCEL",
                        onClick = { if (!isResolving) onDismiss() }
                    )
                }
            }
        }
    }
}
