package com.thoramp.ui.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.thoramp.ui.components.WinampTextButton
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.theme.winampChassis

/**
 * Winamp-style skin picker: built-in palette previews, real `main.bmp` thumbnails for
 * imported `.wsz` skins, apply on tap, import/delete actions.
 */
@Composable
fun SkinsDialog(
    skins: List<ThorSkin>,
    activeSkinId: String,
    isImporting: Boolean,
    onApply: (String) -> Unit,
    onImport: () -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val skin = LocalThorSkin.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .winampChassis()
                .padding(3.dp)
        ) {
            WinampTitleBar(title = "THOR-AMP SKINS", active = true, onCloseClick = onDismiss)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "CHOOSE A SKIN — APPLIES INSTANTLY, STORED ON-DEVICE",
                    color = skin.palette.LabelLight,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(skins, key = { it.id }) { item ->
                        SkinCard(
                            skin = item,
                            active = item.id == activeSkinId,
                            onClick = { onApply(item.id) },
                            onDelete = if (item.origin == SkinOrigin.IMPORTED_WSZ) {
                                { onDelete(item.id) }
                            } else null
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WinampTextButton(
                        text = if (isImporting) "IMPORTING…" else "IMPORT .WSZ",
                        onClick = { if (!isImporting) onImport() }
                    )
                    WinampTextButton(text = "CLOSE", onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun SkinCard(
    skin: ThorSkin,
    active: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var confirmDelete by remember(skin.id) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) skin.palette.LedGreenBright else skin.palette.ChassisBorderDark,
                shape = RoundedCornerShape(2.dp)
            )
            .background(skin.palette.ChassisBottom)
            .clickable(onClick = onClick)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (skin.preview != null) {
            Image(
                bitmap = skin.preview,
                contentDescription = skin.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .background(skin.palette.LcdBlack)
            )
        } else {
            SkinPreview(palette = skin.palette)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = skin.name.uppercase(),
                    color = skin.palette.LabelLight,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
                Text(
                    text = if (active) "ACTIVE" else skin.origin.name.replace('_', ' '),
                    color = if (active) skin.palette.LedGreenBright else skin.palette.LabelMuted,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
            if (onDelete != null) {
                Text(
                    text = if (confirmDelete) "SURE?" else "DEL",
                    color = if (confirmDelete) skin.palette.LedRed else skin.palette.LabelMuted,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .clickable {
                            if (confirmDelete) onDelete() else confirmDelete = true
                        }
                )
            }
            if (active) {
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .width(6.dp)
                        .height(6.dp)
                        .background(skin.palette.LedGreenBright)
                )
            }
        }
    }
}

/**
 * Miniature 4:3-ish deck mock drawn entirely from the palette, so a skin is
 * previewed with its own chassis, LCD, LEDs, buttons and heat ramp.
 */
@Composable
private fun SkinPreview(palette: SkinPalette) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(86.dp)
    ) {
        val w = size.width
        val h = size.height

        // Chassis
        drawRect(
            brush = Brush.verticalGradient(
                listOf(palette.ChassisTop, palette.ChassisMid, palette.ChassisBottom)
            )
        )
        drawRect(palette.ChassisBorderDark, topLeft = Offset(0f, 0f), size = Size(w, 1.5f))
        drawRect(palette.ChassisBorderLight, topLeft = Offset(0f, h - 1.5f), size = Size(w, 1.5f))

        // Titlebar with dual gold grips
        val titleH = h * 0.15f
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF303650), Color(0xFF1D2133), Color(0xFF141724))
            ),
            topLeft = Offset(2f, 2f),
            size = Size(w - 4f, titleH)
        )
        val gripY = 2f + titleH * 0.32f
        drawRect(palette.GoldHighlight, Offset(w * 0.06f, gripY), Size(w * 0.22f, titleH * 0.16f))
        drawRect(palette.GoldMid, Offset(w * 0.06f, gripY + titleH * 0.18f), Size(w * 0.22f, titleH * 0.12f))
        drawRect(palette.GoldHighlight, Offset(w * 0.72f, gripY), Size(w * 0.22f, titleH * 0.16f))
        drawRect(palette.GoldMid, Offset(w * 0.72f, gripY + titleH * 0.18f), Size(w * 0.22f, titleH * 0.12f))

        // Left LCD well: clock + spectrum
        val lcdX = w * 0.05f
        val lcdY = titleH + 7f
        val lcdW = w * 0.44f
        val lcdH = h * 0.34f
        drawRect(palette.LcdBlack, Offset(lcdX, lcdY), Size(lcdW, lcdH))
        drawRect(palette.LcdBevelBottomRight, Offset(lcdX, lcdY + lcdH - 1f), Size(lcdW, 1f))
        drawRect(palette.LcdBevelTopLeft, Offset(lcdX, lcdY), Size(lcdW, 1f))

        // Clock digits
        val digitW = lcdW * 0.10f
        val digitH = lcdH * 0.28f
        for (i in 0 until 4) {
            drawRect(
                color = if (i % 2 == 0) palette.LedGreen else palette.LedGreenBright,
                topLeft = Offset(lcdX + lcdW * 0.14f + i * digitW * 1.25f, lcdY + lcdH * 0.10f),
                size = Size(digitW * 0.7f, digitH)
            )
        }
        // Spectrum bars
        val bars = 9
        val barW = lcdW * 0.055f
        for (i in 0 until bars) {
            val frac = ((i * 7 + 3) % 9) / 9f
            val bh = lcdH * 0.42f * (0.35f + frac * 0.65f)
            drawRect(
                color = palette.heatColorForFraction(frac),
                topLeft = Offset(lcdX + lcdW * 0.08f + i * barW * 1.35f, lcdY + lcdH * 0.93f - bh),
                size = Size(barW, bh)
            )
        }

        // Right side: marquee + volume
        val rightX = w * 0.53f
        val rightW = w * 0.42f
        drawRect(palette.LcdBlack, Offset(rightX, lcdY), Size(rightW, lcdH * 0.34f))
        drawRect(palette.LedGreen, Offset(rightX + 4f, lcdY + lcdH * 0.13f), Size(rightW * 0.7f, lcdH * 0.10f))

        val trackY = lcdY + lcdH * 0.62f
        drawRect(palette.LcdBlack, Offset(rightX, trackY), Size(rightW, 4f))
        drawRect(palette.ButtonFaceTop, Offset(rightX, trackY), Size(rightW * 0.35f, 4f))
        drawRect(
            brush = Brush.verticalGradient(listOf(palette.GoldHighlight, palette.GoldMid, palette.GoldShadow)),
            topLeft = Offset(rightX + rightW * 0.32f, trackY - 2f),
            size = Size(5f, 8f)
        )

        // Seek groove
        val seekY = titleH + 10f + lcdH + 6f
        drawRect(palette.LcdBlack, Offset(w * 0.05f, seekY), Size(w * 0.9f, 3f))
        drawRect(
            brush = Brush.verticalGradient(listOf(palette.GoldHighlight, palette.GoldMid, palette.GoldShadow)),
            topLeft = Offset(w * 0.05f + w * 0.9f * 0.28f, seekY - 2f),
            size = Size(5f, 7f)
        )

        // Transport row
        val btnY = seekY + 9f
        val btnH = (h - btnY - 6f).coerceAtLeast(10f)
        val btnW = w * 0.10f
        for (i in 0 until 5) {
            val bx = w * 0.06f + i * (btnW + 2f)
            drawRect(
                brush = Brush.verticalGradient(listOf(palette.ButtonFaceTop, palette.ButtonFaceBottom)),
                topLeft = Offset(bx, btnY),
                size = Size(btnW, btnH)
            )
            drawRect(palette.ButtonShadow, Offset(bx, btnY + btnH - 1f), Size(btnW, 1f))
            val cx = bx + btnW / 2f
            val cy = btnY + btnH / 2f
            drawRect(
                color = palette.ButtonGlyph,
                topLeft = Offset(cx - btnW * 0.12f, cy - btnH * 0.22f),
                size = Size(btnW * 0.24f, btnH * 0.44f)
            )
        }

        // EQ / PL toggles
        drawRect(palette.LedGreenBright, Offset(w * 0.70f, btnY + btnH * 0.22f), Size(w * 0.06f, btnH * 0.56f))
        drawRect(palette.LedGreenBright, Offset(w * 0.78f, btnY + btnH * 0.22f), Size(w * 0.06f, btnH * 0.56f))
        drawRect(palette.LedOff, Offset(w * 0.86f, btnY + btnH * 0.22f), Size(w * 0.06f, btnH * 0.56f))
    }
}
