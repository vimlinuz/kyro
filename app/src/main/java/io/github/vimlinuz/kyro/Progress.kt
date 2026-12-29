package io.github.vimlinuz.kyro

import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Progress(
    media: Media,
    active: Boolean,
) {
    val duration = media.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: return
    val state = media.playback
    if (duration <= 0 || state.position < 0) return
    val ticks =
        remember(state, duration, active) {
            flow {
                val moving = media.playing && state.lastPositionUpdateTime > 0
                do {
                    val elapsed = if (moving) SystemClock.elapsedRealtime() - state.lastPositionUpdateTime else 0L
                    val position = (state.position + (elapsed * state.playbackSpeed).toLong()).coerceIn(0L, duration)
                    emit(position)
                    if (!active || !moving || position == duration) break
                    delay((duration / 2400L).coerceIn(40L, 250L))
                } while (true)
            }
        }
    val tick = ticks.collectAsStateWithLifecycle(state.position)
    val position by remember(tick) { derivedStateOf { tick.value / 1000 * 1000 } }
    val fraction = (position.toFloat() / duration).coerceIn(0f, 1f)
    Box(Modifier.width(240.dp).padding(top = 4.dp)) {
        var scrub by remember(media.controller, media.metadata, duration) { mutableStateOf<Float?>(null) }
        if (state.actions and PlaybackState.ACTION_SEEK_TO != 0L) {
            val interactions = remember { MutableInteractionSource() }
            val pressed by interactions.collectIsPressedAsState()
            val dragged by interactions.collectIsDraggedAsState()
            val radius = animateFloatAsState(if (pressed || dragged) 6f else 3f, kyroSpring(1800f), label = "Seek handle")
            val slider = rememberSliderState(value = fraction)
            androidx.compose.runtime.SideEffect { slider.value = scrub ?: fraction }
            LaunchedEffect(dragged, pressed) {
                // A cancelled drag has no onValueChangeFinished callback.
                if (!dragged && !pressed) scrub = null
            }
            Slider(
                state = slider,
                interactionSource = interactions,
                thumb = { Box(Modifier.size(8.dp)) },
                track = { SeekTrack({ scrub ?: (tick.value.toFloat() / duration).coerceIn(0f, 1f) }) { radius.value } },
                onValueChange = {
                    slider.value = it
                    scrub = it
                },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Playback position" },
                onValueChangeFinished = {
                    scrub?.let { media.controller.transportControls.seekTo((duration.toDouble() * it).toLong().coerceIn(0L, duration)) }
                    scrub = null
                },
            )
        } else {
            Box(Modifier.padding(horizontal = 4.dp, vertical = 23.dp)) { SeekTrack({ (tick.value.toFloat() / duration).coerceIn(0f, 1f) }) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Timestamp(scrub?.let { (duration.toDouble() * it).toLong() } ?: position)
            Timestamp(duration)
        }
    }
}

@Composable
private fun SeekTrack(
    fraction: () -> Float,
    handleRadius: (() -> Float)? = null,
) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
        val start = if (layoutDirection == LayoutDirection.Rtl) size.width else 0f
        val end = size.width - start
        val origin = Offset(start, center.y)
        val head = Offset(start + (end - start) * fraction(), center.y)
        drawLine(color.copy(alpha = 0.25f), origin, Offset(end, center.y), size.height, StrokeCap.Round)
        drawLine(color, origin, head, size.height, StrokeCap.Round)
        handleRadius?.let { drawCircle(color, it().dp.toPx(), head) }
    }
}

@Composable
private fun Timestamp(milliseconds: Long) {
    val seconds = milliseconds / 1000
    Text(
        "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
        fontSize = 11.sp,
        fontFamily = mono,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
