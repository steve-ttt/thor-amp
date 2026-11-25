package com.thoramp.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.thoramp.data.skin.WszAtlases
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

/**
 * Hosts a fixed-design-size skin composition (275×116 design units) and scales it
 * uniformly to the available width, preserving the original Winamp aspect ratio.
 * Gestures are still delivered correctly because [graphicsLayer] transforms hit testing.
 */
@Composable
fun ClassicSurface(
    designWidth: Float = 275f,
    designHeight: Float = 116f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(modifier) {
        val widthScale = maxWidth.value / designWidth
        val heightScale = if (maxHeight.value.isFinite()) maxHeight.value / designHeight else Float.MAX_VALUE
        val scale = min(widthScale, heightScale).coerceIn(0.25f, 16f)

        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size((designWidth * scale).dp, (designHeight * scale).dp)
                    .clipToBounds()
            ) {
                Box(
                    modifier = Modifier
                        .requiredSize(designWidth.dp, designHeight.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) {
                    content()
                }
            }
        }
    }
}

/** Loads the sprite sheets for an imported skin off the main thread. */
@Composable
fun rememberWszAtlases(skin: ThorSkin): WszAtlases? {
    val dir = skin.assetDir
    if (skin.origin != SkinOrigin.IMPORTED_WSZ || dir == null) return null
    val state = produceState<WszAtlases?>(initialValue = null, key1 = dir) {
        value = null
        value = withContext(Dispatchers.IO) { WszAtlases.load(File(dir)) }
    }
    return state.value
}

/** Invisible design-unit hit target. */
@Composable
internal fun ClassicTapArea(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .offset(x.dp, y.dp)
            .size(width.dp, height.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    )
}

/** Tap target that reports press state so the deck can draw the sprite's pressed frame. */
@Composable
internal fun ClassicPressArea(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    onPressedChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .offset(x.dp, y.dp)
            .size(width.dp, height.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressedChange(true)
                        tryAwaitRelease()
                        onPressedChange(false)
                    },
                    onTap = { onClick() }
                )
            }
    )
}

/** Vertical drag/tap target expressed in design units (top = 0, bottom = 1). */
@Composable
internal fun ClassicVerticalDragArea(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    onFraction: (Float) -> Unit
) {
    var lastFraction = 0f
    Box(
        modifier = Modifier
            .offset(x.dp, y.dp)
            .size(width.dp, height.dp)
            .pointerInput(height) {
                val h = size.height.toFloat().coerceAtLeast(1f)
                detectTapGestures { position ->
                    lastFraction = (position.y / h).coerceIn(0f, 1f)
                    onFraction(lastFraction)
                }
            }
            .pointerInput(height) {
                val h = size.height.toFloat().coerceAtLeast(1f)
                detectDragGestures(
                    onDragStart = { position ->
                        lastFraction = (position.y / h).coerceIn(0f, 1f)
                        onFraction(lastFraction)
                    },
                    onDrag = { change, _ ->
                        lastFraction = (change.position.y / h).coerceIn(0f, 1f)
                        onFraction(lastFraction)
                    }
                )
            }
    )
}

/**
 * Horizontal drag/tap target expressed in design units.
 * [onFraction] fires continuously; [onFinish] fires on release (used for seeking).
 */
@Composable
internal fun ClassicDragArea(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    onFraction: (Float) -> Unit,
    onFinish: ((Float) -> Unit)? = null
) {
    var lastFraction = 0f
    Box(
        modifier = Modifier
            .offset(x.dp, y.dp)
            .size(width.dp, height.dp)
            .pointerInput(width) {
                val w = size.width.toFloat().coerceAtLeast(1f)
                detectTapGestures { position ->
                    lastFraction = (position.x / w).coerceIn(0f, 1f)
                    onFraction(lastFraction)
                    onFinish?.invoke(lastFraction)
                }
            }
            .pointerInput(width) {
                val w = size.width.toFloat().coerceAtLeast(1f)
                detectDragGestures(
                    onDragStart = { position ->
                        lastFraction = (position.x / w).coerceIn(0f, 1f)
                        onFraction(lastFraction)
                    },
                    onDrag = { change, _ ->
                        lastFraction = (change.position.x / w).coerceIn(0f, 1f)
                        onFraction(lastFraction)
                    },
                    onDragEnd = { onFinish?.invoke(lastFraction) }
                )
            }
    )
}
