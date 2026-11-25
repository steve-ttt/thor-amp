package com.thoramp.ui.decks

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thoramp.ui.skin.ClassicEqDeck
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.audio.EqPreset
import com.thoramp.audio.EqState
import com.thoramp.data.skin.WszAtlases
import com.thoramp.ui.components.WinampLedToggleButton
import com.thoramp.ui.components.WinampTextButton
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.components.WinampVerticalEqSlider
import com.thoramp.ui.theme.winampChassis
import com.thoramp.ui.theme.winampRecessedLcd

/**
 * Classic Winamp 2.x 10-band Graphic Equalizer Deck:
 *  - ON / AUTO LED toggles
 *  - Live heat-colored spline frequency curve
 *  - PRESETS modal trigger
 *  - PREAMP + 10 faders (60, 170, 310, 600, 1K, 3K, 6K, 12K, 14K, 16K Hz)
 */
@Composable
fun EqualizerDeck(
    eqState: EqState,
    onToggleEnabled: () -> Unit,
    onToggleAuto: () -> Unit,
    onPreampChange: (Float) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onOpenPresets: () -> Unit,
    onCloseEq: () -> Unit,
    modifier: Modifier = Modifier,
    atlases: WszAtlases? = null
) {
    if (atlases?.eqmain != null) {
        ClassicEqDeck(
            eqState = eqState,
            atlases = atlases,
            onToggleEnabled = onToggleEnabled,
            onToggleAuto = onToggleAuto,
            onPreampChange = onPreampChange,
            onBandChange = onBandChange,
            onOpenPresets = onOpenPresets,
            onCloseEq = onCloseEq,
            modifier = modifier
        )
        return
    }
    val skin = LocalThorSkin.current.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .winampChassis()
            .padding(2.dp)
    ) {
        WinampTitleBar(
            title = "THOR-AMP EQUALIZER",
            active = eqState.enabled,
            onCloseClick = onCloseEq
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top bar: ON | AUTO | Spline Graph | PRESETS
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                WinampLedToggleButton(
                    text = "ON",
                    active = eqState.enabled,
                    onClick = onToggleEnabled,
                    height = 24.dp,
                    fontSize = 9.sp
                )
                WinampLedToggleButton(
                    text = "AUTO",
                    active = eqState.autoEnabled,
                    onClick = onToggleAuto,
                    height = 24.dp,
                    fontSize = 9.sp
                )

                // Recessed Live Spline Curve
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .winampRecessedLcd(bevelWidth = 1.dp)
                ) {
                    EqSplineCanvas(
                        gainsDb = eqState.bandGainsDb,
                        preampDb = eqState.preampDb,
                        enabled = eqState.enabled,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                WinampTextButton(
                    text = "PRESETS",
                    onClick = onOpenPresets,
                    height = 24.dp,
                    fontSize = 9.sp
                )
            }

            // Fader Bank: PREAMP | Scale | 10 Frequency Bands
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Preamp Column
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(38.dp).fillMaxHeight()
                ) {
                    WinampVerticalEqSlider(
                        gainDb = eqState.preampDb,
                        onGainChange = onPreampChange,
                        onResetZero = { onPreampChange(0f) },
                        modifier = Modifier
                            .width(26.dp)
                            .weight(1f)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "PREAMP",
                        color = skin.LabelLight,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }

                // Scale ticks: +12 dB / +0 dB / -12 dB
                Column(
                    modifier = Modifier
                        .width(36.dp)
                        .fillMaxHeight()
                        .padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("+12dB", color = skin.GoldHighlight, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                    Text(" 0dB", color = skin.GoldHighlight, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                    Text("-12dB", color = skin.GoldHighlight, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                }

                // 10 Classic Winamp Bands
                Row(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (i in 0 until EqPreset.BAND_COUNT) {
                        val gain = eqState.bandGainsDb.getOrElse(i) { 0f }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                            WinampVerticalEqSlider(
                                gainDb = gain,
                                onGainChange = { onBandChange(i, it) },
                                onResetZero = { onBandChange(i, 0f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = EqPreset.BAND_LABELS[i],
                                color = skin.LabelLight,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqSplineCanvas(
    gainsDb: List<Float>,
    preampDb: Float,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    Canvas(modifier = modifier.padding(horizontal = 3.dp, vertical = 3.dp)) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Subtle dark grid + 0dB center line
        drawLine(
            color = Color(0xFF1A2838),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1f
        )
        // Preamp offset line (subtle dashed marker)
        val preampFrac = ((preampDb + 12f) / 24f).coerceIn(0f, 1f)
        val preampY = (1f - preampFrac) * h
        drawLine(
            color = Color(0xFF28485A),
            start = Offset(0f, preampY),
            end = Offset(w, preampY),
            strokeWidth = 0.8f
        )

        if (gainsDb.size < 2) return@Canvas

        // Sample smooth Catmull-Rom spline across the 10 EQ bands
        val samples = 48
        val stepX = w / (samples - 1)
        var prevX = 0f
        var prevY = midY

        for (s in 0 until samples) {
            val tTotal = s.toFloat() / (samples - 1) * (gainsDb.size - 1)
            val i1 = tTotal.toInt().coerceIn(0, gainsDb.size - 2)
            val frac = tTotal - i1
            val p0 = gainsDb[(i1 - 1).coerceAtLeast(0)]
            val p1 = gainsDb[i1]
            val p2 = gainsDb[(i1 + 1).coerceAtMost(gainsDb.size - 1)]
            val p3 = gainsDb[(i1 + 2).coerceAtMost(gainsDb.size - 1)]

            val interpDb = catmullRom(p0, p1, p2, p3, frac).coerceIn(-12f, 12f)
            val norm = (interpDb + 12f) / 24f
            val x = s * stepX
            val y = ((1f - norm) * h).coerceIn(1f, h - 1f)

            if (s > 0) {
                val color = if (enabled) {
                    skin.heatColorForFraction(norm)
                } else {
                    skin.LabelMuted.copy(alpha = 0.5f)
                }
                drawLine(
                    color = color,
                    start = Offset(prevX, prevY),
                    end = Offset(x, y),
                    strokeWidth = 1.8.dp.toPx()
                )
            }
            prevX = x
            prevY = y
        }
    }
}

private fun catmullRom(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val t2 = t * t
    val t3 = t2 * t
    return 0.5f * (
        (2f * p1) +
            (-p0 + p2) * t +
            (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
            (-p0 + 3f * p1 - 3f * p2 + p3) * t3
        )
}
