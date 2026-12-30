package io.github.vimlinuz.kyro

import android.media.MediaMetadata
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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

internal data class SwipeTrack(
    val id: String?,
    val title: String?,
    val artist: String?,
) {
    fun changedFrom(old: SwipeTrack): Boolean =
        (!id.isNullOrBlank() && id != old.id) ||
            (!title.isNullOrBlank() && title != old.title) ||
            (!artist.isNullOrBlank() && artist != old.artist)
}

private const val SKIP_TIMEOUT_MS = 1200

@Composable
internal fun Modifier.musicSwipe(
    media: Media,
    left: MusicAction?,
    right: MusicAction?,
    perform: (MusicAction) -> Unit,
): Modifier {
    val token = media.controller.sessionToken
    val currentLeft by rememberUpdatedState(left)
    val currentRight by rememberUpdatedState(right)
    val track by rememberUpdatedState(
        remember(media.metadata) {
            val description = media.metadata?.description
            SwipeTrack(
                description?.mediaId,
                description?.title?.toString(),
                media.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: description?.subtitle?.toString(),
            )
        },
    )
    val motion = motionEnabled()
    val onSwipe by rememberUpdatedState(perform)
    var pull by remember(token, motion) { mutableFloatStateOf(0f) }
    val input =
        pointerInput(token, motion) {
            val threshold = 20.dp.toPx()
            coroutineScope {
                var settling: Job? = null

                suspend fun settle(
                    direction: Gesture,
                    old: SwipeTrack?,
                ) = coroutineScope {
                    if (old != null) {
                        // Keep drifting until the title and cover can crossfade, or the player ignores the skip.
                        val target = if (direction == Gesture.Left) -1.6f else 1.6f
                        val drift =
                            launch {
                                val spec = tween<Float>(SKIP_TIMEOUT_MS, easing = LinearOutSlowInEasing)
                                animate(pull, target, animationSpec = spec) { value, _ -> pull = value }
                            }
                        withTimeoutOrNull(SKIP_TIMEOUT_MS.toLong()) {
                            snapshotFlow { track }.first { it.changedFrom(old) }
                        }
                        drift.cancel()
                    }
                    animate(pull, 0f, animationSpec = kyroSpring(650f, visibilityThreshold = 0.001f)) { value, _ ->
                        pull = value
                    }
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var direction: Gesture? = null
                    var skipFrom: SwipeTrack? = null
                    while (true) {
                        val change = awaitPointerEvent().changes.singleOrNull() ?: break
                        if (change.id != down.id || change.isConsumed) break
                        val delta = change.position - down.position
                        if (!change.pressed) {
                            if (direction != null && swipeGesture(delta.x, delta.y, threshold) == direction) {
                                val action = if (direction == Gesture.Left) currentLeft else currentRight
                                if (action != null) {
                                    if (motion && (action == MusicAction.Next || action == MusicAction.Previous)) {
                                        skipFrom = track
                                    }
                                    onSwipe(action)
                                }
                            }
                            break
                        }
                        if (direction == null) {
                            val candidate = swipeGesture(delta.x, delta.y, viewConfiguration.touchSlop) ?: continue
                            // Leave vertical and unassigned swipes to the page.
                            if ((candidate == Gesture.Left && currentLeft != null) ||
                                (candidate == Gesture.Right && currentRight != null)
                            ) {
                                direction = candidate
                                settling?.cancel()
                            } else {
                                break
                            }
                        }
                        change.consume()
                        if (motion) pull = musicPull(direction, delta.x, threshold)
                    }
                    if (direction != null && motion) {
                        settling = launch { settle(direction, skipFrom) }
                    }
                }
            }
        }
    if (!motion) return input
    return input.graphicsLayer {
        translationX = 20.dp.toPx() * pull
        alpha = 1f - 0.3f * abs(pull)
    }
}
