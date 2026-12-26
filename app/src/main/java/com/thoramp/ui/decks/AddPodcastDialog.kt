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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.thoramp.ui.components.WinampTextButton
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.ui.theme.winampChassis
import com.thoramp.ui.theme.winampRecessedLcd

/** Adds an RSS 2.0 podcast feed; episodes are appended to the playlist. */
@Composable
fun AddPodcastDialog(
    isImporting: Boolean,
    error: String?,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val skin = LocalThorSkin.current.palette
    var url by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(submitted, isImporting, error) {
        if (submitted && !isImporting && error == null) onDismiss()
    }

    Dialog(onDismissRequest = { if (!isImporting) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .winampChassis()
                .padding(3.dp)
        ) {
            WinampTitleBar(
                title = "ADD PODCAST (RSS)",
                active = true,
                onCloseClick = { if (!isImporting) onDismiss() }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "PASTE AN HTTPS PODCAST RSS FEED URL",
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
                            text = "https://example.com/podcast/feed.xml",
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
                    text = "RSS 2.0 + iTunes · HTTPS enclosures only · episodes append to the playlist.",
                    color = skin.LabelMuted,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace
                )

                if (isImporting) {
                    Text(
                        text = "FETCHING FEED…",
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WinampTextButton(
                        text = if (isImporting) "FETCHING…" else "ADD PODCAST",
                        onClick = {
                            if (!isImporting && url.isNotBlank()) {
                                submitted = true
                                onAdd(url)
                            }
                        }
                    )
                    WinampTextButton(
                        text = "CANCEL",
                        onClick = { if (!isImporting) onDismiss() }
                    )
                }
            }
        }
    }
}
