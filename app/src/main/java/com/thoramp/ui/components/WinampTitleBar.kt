package com.thoramp.ui.components

import com.thoramp.ui.skin.LocalThorSkin
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Classic Winamp 2.x metallic titlebar with dual gold/amber horizontal grip bars,
 * bold spaced title ("THOR-AMP", "THOR-AMP EQUALIZER", "THOR-AMP PLAYLIST"),
 * and micro window controls on the right.
 */
@Composable
fun WinampTitleBar(
    title: String,
    active: Boolean = true,
    showLeftBolt: Boolean = false,
    onShadeClick: (() -> Unit)? = null,
    onCloseClick: (() -> Unit)? = null,
    onLeftClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF303650), Color(0xFF1D2133), Color(0xFF141724))
                )
            )
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showLeftBolt) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .let { if (onLeftClick != null) it.clickable(onClick = onLeftClick) else it },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.62f, 0f)
                        lineTo(size.width * 0.15f, size.height * 0.56f)
                        lineTo(size.width * 0.48f, size.height * 0.56f)
                        lineTo(size.width * 0.34f, size.height)
                        lineTo(size.width * 0.85f, size.height * 0.42f)
                        lineTo(size.width * 0.52f, size.height * 0.42f)
                        close()
                    }
                    drawPath(path, color = skin.ThorGold)
                }
            }
            Spacer(Modifier.width(4.dp))
        }

        GoldGripBar(active = active, modifier = Modifier.weight(1f))

        Text(
            text = title,
            color = if (active) skin.TitleText else skin.TitleTextInactive,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.4.sp,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        GoldGripBar(active = active, modifier = Modifier.weight(1f))

        if (onShadeClick != null || onCloseClick != null) {
            Spacer(Modifier.width(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onShadeClick != null) {
                    TitleMiniButton(symbol = "—", onClick = onShadeClick)
                }
                if (onCloseClick != null) {
                    TitleMiniButton(symbol = "×", onClick = onCloseClick)
                }
            }
        }
    }
}

@Composable
private fun GoldGripBar(active: Boolean, modifier: Modifier = Modifier) {
    val skin = LocalThorSkin.current.palette
    Canvas(modifier = modifier.height(8.dp)) {
        val topBar = if (active) skin.GoldHighlight else Color(0xFF7B8296)
        val midBar = if (active) skin.GoldMid else Color(0xFF565C70)
        val shadow = if (active) skin.GoldShadow else Color(0xFF282C3B)

        val h = size.height
        // Top beveled bar
        drawRect(color = topBar, topLeft = Offset(0f, 0f), size = Size(size.width, h * 0.28f))
        drawRect(color = midBar, topLeft = Offset(0f, h * 0.28f), size = Size(size.width, h * 0.22f))
        drawRect(color = shadow, topLeft = Offset(0f, h * 0.50f), size = Size(size.width, h * 0.14f))
        // Second lower metallic groove
        drawRect(color = midBar.copy(alpha = 0.85f), topLeft = Offset(0f, h * 0.72f), size = Size(size.width, h * 0.16f))
        drawRect(color = shadow, topLeft = Offset(0f, h * 0.88f), size = Size(size.width, h * 0.12f))
    }
}

@Composable
private fun TitleMiniButton(symbol: String, onClick: () -> Unit) {
    val skin = LocalThorSkin.current.palette
    Box(
        modifier = Modifier
            .size(16.dp)
            .background(
                Brush.verticalGradient(listOf(skin.GoldHighlight, skin.GoldMid, skin.GoldShadow))
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = skin.ChassisBorderDark,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 10.sp
        )
    }
}
