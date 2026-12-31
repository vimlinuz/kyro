package io.github.vimlinuz.kyro

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.withTranslation
import kotlin.math.abs
import kotlin.math.roundToInt

internal class Alphabet(
    val side: String = "Both",
    heightPercent: Int = railHeight.default,
) {
    val heightFraction = heightPercent.coerceIn(railHeight.range) / 100f
    var left by mutableStateOf(side == "Left")
    var held by mutableStateOf(false)
    var last = 0f
    var fraction by mutableStateOf<Float?>(null)

    fun track(
        y: Float,
        height: Int,
        insetTop: Int = 0,
        insetBottom: Int = 0,
    ) {
        // Match the centered canvas, including pixel rounding. Keep the full edge usable for starting a swipe.
        val contentHeight = (height - insetTop - insetBottom).coerceAtLeast(1)
        val span = (contentHeight * heightFraction).roundToInt().coerceAtLeast(1)
        val top = insetTop + ((contentHeight - span) / 2f).roundToInt()
        last = ((y - top) / span).coerceIn(0f, 1f)
        fraction = last
        held = true
    }

    // The wave follows every pixel. Quantize only the list debounce to ignore small tremors.
    fun scrubPosition(count: Int): Int? = fraction?.let { (it * count * 8).toInt() }

    fun index(count: Int): Int? = fraction?.takeIf { count > 0 }?.let { (it * count).toInt().coerceIn(0, count - 1) }
}

// Keep the same pointer receiver alive when the drawer replaces Home mid-drag.
@Composable
internal fun Modifier.browseEdges(
    page: Page,
    alphabet: Alphabet,
    open: () -> Unit,
): Modifier {
    val screen by rememberUpdatedState(page)
    val insets = launcherInsets()
    val layoutDirection = LocalLayoutDirection.current
    return pointerInput(alphabet, insets, layoutDirection) {
        awaitEachGesture {
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            val home = screen == Page.Home
            if (!home && screen != Page.Drawer) return@awaitEachGesture
            val left = down.position.x < insets.getLeft(this, layoutDirection) + 48.dp.toPx()
            if (!left && down.position.x < size.width - insets.getRight(this, layoutDirection) - 48.dp.toPx()) return@awaitEachGesture
            if (alphabet.side == "Off" || (alphabet.side == "Left" && !left) || (alphabet.side == "Right" && left)) return@awaitEachGesture
            val onRail = !home && left == alphabet.left
            if (onRail) {
                down.consume()
                alphabet.track(down.position.y, size.height, insets.getTop(this), insets.getBottom(this))
            }
            var released = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.singleOrNull()?.takeIf { it.id == down.id && !it.isConsumed } ?: break
                    val delta = pointer.position - down.position
                    if (!onRail && !alphabet.held) {
                        if (!pointer.pressed) break
                        if (delta.getDistance() < viewConfiguration.touchSlop) continue
                        if (abs(delta.x) >= abs(delta.y)) break
                    }
                    pointer.consume()
                    alphabet.left = left
                    if (!alphabet.held && home) open()
                    alphabet.track(pointer.position.y, size.height, insets.getTop(this), insets.getBottom(this))
                    if (!pointer.pressed) {
                        released = true
                        break
                    }
                }
            } finally {
                if (!released && alphabet.held) alphabet.fraction = null
                alphabet.held = false
            }
        }
    }
}

@Composable
private fun rememberRailPaint(): Paint {
    val resources = LocalResources.current
    return remember(resources) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = resources.getFont(R.font.jetbrains_mono)
            textAlign = Paint.Align.CENTER
        }
    }
}

// Draw the preview without composing or measuring text on each section crossing.
@Composable
internal fun AlphabetPreview(
    modifier: Modifier,
    letters: List<Char>,
    alphabet: Alphabet,
) {
    val paint = rememberRailPaint()
    val foreground = MaterialTheme.colorScheme.primary.toArgb()
    val labels = remember(letters) { letters.map(Char::toString) }
    val selected by remember(alphabet, letters) { androidx.compose.runtime.derivedStateOf { alphabet.index(letters.size) } }
    Canvas(modifier.graphicsLayer {}) {
        val index = selected ?: return@Canvas
        paint.color = foreground
        paint.textSize = 48.sp.toPx()
        val baseline = center.y - (paint.ascent() + paint.descent()) / 2
        drawContext.canvas.nativeCanvas.drawText(labels[index], center.x, baseline, paint)
    }
}

@Composable
internal fun AlphabetRail(
    letters: List<Char>,
    alphabet: Alphabet,
    waveStrength: androidx.compose.runtime.State<Float>,
    current: () -> Int,
) {
    val paint = rememberRailPaint()
    val labels = remember(letters) { letters.map(Char::toString) }
    val foreground = MaterialTheme.colorScheme.primary.toArgb()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    // Isolate moving glyphs from the app list. Leave clipping off for the wave.
    Canvas(
        Modifier
            .zIndex(1f)
            .width(48.dp)
            .fillMaxHeight()
            .wrapContentHeight()
            .fillMaxHeight(alphabet.heightFraction)
            .graphicsLayer {}
            .semantics {
                val last = letters.lastIndex
                val index = alphabet.index(letters.size) ?: current().coerceIn(0, last)
                contentDescription = "Jump to letter ${letters[index]}"
                if (last >
                    0
                ) {
                    progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..last.toFloat(), last - 1)
                    setProgress {
                        alphabet.fraction = (it.coerceIn(0f, last.toFloat()) + 0.5f) / letters.size
                        true
                    }
                }
            },
    ) {
        val strength = waveStrength.value
        val step = size.height / letters.size
        val touch = alphabet.last * letters.size - 0.5f
        val selected = alphabet.index(letters.size) ?: current()
        val direction = if (alphabet.left) 1f else -1f
        val normal = minOf(11.sp.toPx(), step * 0.8f)
        val magnify = minOf(step * 0.52f, 13.dp.toPx())
        val reach = 40.dp.toPx()
        // Scale cached glyphs around the moving center instead of rasterizing new sizes.
        paint.textSize = normal
        val baseline = -(paint.ascent() + paint.descent()) / 2
        val half = (paint.descent() - paint.ascent()) / 2
        val canvas = drawContext.canvas.nativeCanvas
        labels.forEachIndexed { i, label ->
            val t = (1f - abs(i - touch) / 3.8f).coerceAtLeast(0f)
            val wave = t * t * (3f - 2f * t) * strength
            paint.color = if (i == selected) foreground else muted
            paint.alpha = if (i == selected) 255 else (255 * (1f - strength * 0.48f + wave * 0.32f)).roundToInt().coerceIn(0, 255)
            val emphasis = if (i == selected) 1.3f else 1f
            val scale = emphasis + magnify * wave / normal.coerceAtLeast(1f)
            val x = center.x + direction * reach * wave
            val displacement = (i - touch) * wave * 0.32f * minOf(step, reach)
            val margin = minOf(half * scale, center.y)
            val y = ((i + 0.5f) * step + displacement).coerceIn(margin, size.height - margin)
            canvas.withTranslation(x, y) {
                this.scale(scale, scale)
                drawText(label, 0f, baseline, paint)
            }
        }
    }
}
