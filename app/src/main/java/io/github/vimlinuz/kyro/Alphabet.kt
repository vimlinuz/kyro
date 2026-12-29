package io.github.vimlinuz.kyro

import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

internal class Alphabet {
    var left by mutableStateOf(false)
    var held by mutableStateOf(false)
    var fraction by mutableStateOf<Float?>(null)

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
    return pointerInput(alphabet) {
        awaitEachGesture {
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            val home = screen == Page.Home
            if (!home && screen != Page.Drawer) return@awaitEachGesture
            val left = down.position.x < 48.dp.toPx()
            if (!left && down.position.x < size.width - 48.dp.toPx()) return@awaitEachGesture
            val onRail = !home && left == alphabet.left
            if (onRail) down.consume()
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    val delta = pointer.position - down.position
                    if (!onRail && !alphabet.held) {
                        if (!pointer.pressed) break
                        if (delta.getDistance() < viewConfiguration.touchSlop) continue
                        if (abs(delta.x) >= abs(delta.y)) break
                    }
                    pointer.consume()
                    alphabet.left = left
                    alphabet.fraction = (pointer.position.y / size.height).coerceIn(0f, 1f)
                    if (!alphabet.held && home) open()
                    alphabet.held = true
                    if (!pointer.pressed) break
                }
            } finally {
                alphabet.held = false
            }
        }
    }
}

@Composable
internal fun AlphabetRail(
    letters: List<Char>,
    alphabet: Alphabet,
    current: () -> Int,
) {
    val context = LocalContext.current
    val paint =
        remember(context) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = context.resources.getFont(R.font.jetbrains_mono)
                textAlign = Paint.Align.CENTER
            }
        }
    val labels = remember(letters) { letters.map(Char::toString) }
    val foreground = MaterialTheme.colorScheme.primary.toArgb()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val strength by animateFloatAsState(if (alphabet.held) 1f else 0f, tween(100), label = "Alphabet wave")
    Canvas(Modifier.width(48.dp).fillMaxHeight()) {
        val step = size.height / letters.size
        val touch = alphabet.fraction?.times(letters.size)?.minus(0.5f)
        val selected = alphabet.index(letters.size) ?: current()
        val direction = if (alphabet.left) 1f else -1f
        labels.forEachIndexed { i, label ->
            val wave = if (touch == null) 0f else (1f - abs(i - touch) / 3f).coerceAtLeast(0f) * strength
            paint.color = if (i == selected) foreground else muted
            paint.textSize = minOf(11.sp.toPx(), step * 0.8f) * (if (i == selected) 1.5f else 1f) + 3.dp.toPx() * wave
            val x = center.x + direction * 20.dp.toPx() * wave * wave
            val y = (i + 0.5f) * step - (paint.ascent() + paint.descent()) / 2
            drawContext.canvas.nativeCanvas.drawText(label, x, y, paint)
        }
    }
}
