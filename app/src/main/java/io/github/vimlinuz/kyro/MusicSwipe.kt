package io.github.vimlinuz.kyro

import android.media.session.MediaController
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

// Resist longer pulls and stop at center if the user reverses the locked swipe.
internal fun musicPull(
    direction: Gesture,
    distance: Float,
    threshold: Float,
): Float {
    val travel = if (direction == Gesture.Left) distance.coerceAtMost(0f) else distance.coerceAtLeast(0f)
    return travel / (threshold + abs(travel))
}

@Composable
internal fun Modifier.musicSwipe(
    controller: MediaController,
    left: MusicAction?,
    right: MusicAction?,
    perform: (MusicAction) -> Unit,
): Modifier {
    if (left == null && right == null) return this
    val motion = motionEnabled()
    val onSwipe by rememberUpdatedState(perform)
    var pull by remember(controller, left, right, motion) { mutableFloatStateOf(0f) }
    val input =
        pointerInput(controller, left, right, motion) {
            val threshold = 20.dp.toPx()
            coroutineScope {
                var settling: Job? = null
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var direction: Gesture? = null
                    while (true) {
                        val change = awaitPointerEvent().changes.singleOrNull() ?: break
                        if (change.id != down.id || change.isConsumed) break
                        val delta = change.position - down.position
                        if (!change.pressed) {
                            if (direction != null && swipeGesture(delta.x, delta.y, threshold) == direction) {
                                (if (direction == Gesture.Left) left else right)?.let(onSwipe)
                            }
                            break
                        }
                        if (direction == null) {
                            val candidate = swipeGesture(delta.x, delta.y, viewConfiguration.touchSlop) ?: continue
                            // Leave vertical and unassigned swipes to the page.
                            if ((candidate == Gesture.Left && left != null) || (candidate == Gesture.Right && right != null)) {
                                direction = candidate
                                settling?.cancel()
                            } else {
                                break
                            }
                        }
                        change.consume()
                        if (motion) pull = musicPull(direction, delta.x, threshold)
                    }
                    if (direction != null && pull != 0f) {
                        settling =
                            launch {
                                animate(pull, 0f, animationSpec = kyroSpring(650f, visibilityThreshold = 0.001f)) { value, _ ->
                                    pull = value
                                }
                            }
                    }
                }
            }
        }
    if (!motion) return input
    return input.graphicsLayer {
        translationX = 14.dp.toPx() * pull
        alpha = 1f - 0.2f * abs(pull)
    }
}
