package com.thoramp.ui.decks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.thoramp.audio.EqPreset
import com.thoramp.ui.components.WinampTextButton
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.theme.ThorColors
import com.thoramp.ui.theme.winampChassis
import com.thoramp.ui.theme.winampRecessedLcd

/**
 * Classic Winamp-styled EQ Presets dialog supporting built-in presets,
 * saving current curve as a custom preset, and deleting custom presets.
 */
@Composable
fun EqPresetsDialog(
    activePresetName: String,
    customPresets: List<EqPreset>,
    onSelectPreset: (EqPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var saveName by remember { mutableStateOf("") }
    val allPresets = remember(customPresets) { customPresets + EqPreset.BUILT_IN_PRESETS }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .winampChassis()
                .padding(3.dp)
        ) {
            WinampTitleBar(
                title = "EQ PRESETS",
                active = true,
                onCloseClick = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Save Current EQ Curve row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BasicTextField(
                        value = saveName,
                        onValueChange = { saveName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = ThorColors.LedGreen,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(ThorColors.LedGreenBright),
                        modifier = Modifier
                            .weight(1f)
                            .winampRecessedLcd()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        decorationBox = { inner ->
                            if (saveName.isEmpty()) {
                                Text(
                                    text = "Custom preset name...",
                                    color = ThorColors.LabelMuted,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            inner()
                        }
                    )
                    WinampTextButton(
                        text = "SAVE",
                        onClick = {
                            val trimmed = saveName.trim()
                            if (trimmed.isNotEmpty()) {
                                onSaveCustomPreset(trimmed)
                                saveName = ""
                            }
                        },
                        height = 28.dp
                    )
                }

                // Preset list in classic recessed black well
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .winampRecessedLcd()
                        .padding(3.dp)
                ) {
                    items(allPresets, key = { "${it.isBuiltIn}:${it.name}" }) { preset ->
                        val isActive = preset.name.equals(activePresetName, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isActive) ThorColors.PlaylistSelectedBg else ThorColors.PlaylistBg)
                                .clickable {
                                    onSelectPreset(preset)
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (preset.isBuiltIn) preset.name else "★ ${preset.name}",
                                color = if (isActive) ThorColors.PlaylistCurrentWhite else ThorColors.PlaylistTrackGreen,
                                fontSize = 12.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = FontFamily.Monospace
                            )
                            if (!preset.isBuiltIn) {
                                Text(
                                    text = "[DEL]",
                                    color = ThorColors.LedRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .clickable { onDeleteCustomPreset(preset.name) }
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    WinampTextButton(text = "RESET FLAT", onClick = {
                        onSelectPreset(EqPreset.FLAT)
                        onDismiss()
                    })
                    Spacer(Modifier.height(0.dp).padding(horizontal = 4.dp))
                    WinampTextButton(text = "CLOSE", onClick = onDismiss)
                }
            }
        }
    }
}
