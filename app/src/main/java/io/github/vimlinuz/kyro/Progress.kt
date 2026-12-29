package io.github.vimlinuz.kyro

import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

@Composable
internal fun Progress(media: Media) {
    val duration = media.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: return
    val state = media.playback
    if (duration <= 0 || state.position < 0) return
    val ticks =
        remember(state, duration) {
            flow {
                val moving = media.playing && state.lastPositionUpdateTime > 0
                do {
                    val elapsed = if (moving) SystemClock.elapsedRealtime() - state.lastPositionUpdateTime else 0L
                    val position = (state.position + (elapsed * state.playbackSpeed).toLong()).coerceIn(0L, duration)
                    emit(position)
                    if (!moving || position == duration) break
                    delay(1000)
                } while (true)
            }
        }
    val position by ticks.collectAsStateWithLifecycle(state.position)
    val foreground = MaterialTheme.colorScheme.primary
    Column(Modifier.width(240.dp).padding(top = 12.dp)) {
        var scrub by remember(media.controller, media.metadata, duration) { mutableStateOf<Float?>(null) }
        if (state.actions and PlaybackState.ACTION_SEEK_TO != 0L) {
            Slider(
                value = scrub ?: (position.toFloat() / duration).coerceIn(0f, 1f),
                onValueChange = { scrub = it },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Playback position" },
                onValueChangeFinished = {
                    scrub?.let { media.controller.transportControls.seekTo((duration.toDouble() * it).toLong().coerceIn(0L, duration)) }
                    scrub = null
                },
            )
        } else {
            Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                val start = Offset(0f, center.y)
                val head = Offset(size.width * (position.toFloat() / duration).coerceIn(0f, 1f), center.y)
                drawLine(Color(0xFF343940), start, Offset(size.width, center.y), 2.dp.toPx())
                drawLine(foreground, start, head, 2.dp.toPx())
                drawCircle(foreground, 3.dp.toPx(), head)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Timestamp(scrub?.let { (duration.toDouble() * it).toLong() } ?: position)
            Timestamp(duration)
        }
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
