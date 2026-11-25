package com.thoramp.ui.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.ui.theme.winampRecessedLcd

/**
 * Classic Winamp neon-green uppercase scrolling LCD marquee strip.
 */
@Composable
fun WinampMarquee(
    text: String,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    Box(
        modifier = modifier
            .fillMaxWidth()
            .winampRecessedLcd()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text.uppercase(),
            color = skin.LedGreen,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    repeatDelayMillis = 1200,
                    velocity = 38.dp
                )
        )
    }
}
