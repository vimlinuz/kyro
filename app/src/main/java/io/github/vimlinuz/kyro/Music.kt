package io.github.vimlinuz.kyro

import android.content.Intent
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat

@Composable
internal fun Music(
    media: Media?,
    hideIdle: Boolean = false,
) {
    if (media == null && hideIdle) return
    Column(Modifier.padding(top = 36.dp).widthIn(max = 280.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        media?.let { NowPlaying(it) } ?: IdleNote()
    }
}

@Composable
private fun IdleNote() {
    val context = LocalContext.current
    var explain by remember { mutableStateOf(false) }
    IconButton(onClick = {
        if (context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)) {
            Toast.makeText(context, "No active media session", Toast.LENGTH_SHORT).show()
        } else {
            explain = true
        }
    }) {
        Icon(painterResource(R.drawable.note), "Music controls", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("Enable music controls?") },
            text = {
                Text(
                    "Android requires notification access to find media sessions. Kyro uses it only to show and control playback. You can revoke access in Settings.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    explain = false
                    try {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    } catch (_: android.content.ActivityNotFoundException) {
                        Toast.makeText(context, "Notification settings unavailable", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton({ explain = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NowPlaying(media: Media) {
    val description = media.metadata?.description
    val cover = description?.iconBitmap
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Crossfade(cover, animationSpec = tween(180), label = "Artwork") { art ->
            if (art != null) {
                Image(art.asImageBitmap(), null, Modifier.size(48.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            } else {
                Icon(painterResource(R.drawable.note), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column {
            Text(
                description?.title?.toString() ?: media.controller.packageName,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                media.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: description?.subtitle?.toString().orEmpty(),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Progress(media)
    val controls = media.controller.transportControls
    val toggle = if (media.playing) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Transport(R.drawable.previous, "Previous", media, PlaybackState.ACTION_SKIP_TO_PREVIOUS, controls::skipToPrevious)
        Transport(
            if (media.playing) R.drawable.pause else R.drawable.play,
            if (media.playing) "Pause" else "Play",
            media,
            toggle or PlaybackState.ACTION_PLAY_PAUSE,
        ) {
            if (media.playing) controls.pause() else controls.play()
        }
        Transport(R.drawable.next, "Next", media, PlaybackState.ACTION_SKIP_TO_NEXT, controls::skipToNext)
    }
}

@Composable
private fun Transport(
    icon: Int,
    label: String,
    media: Media,
    actions: Long,
    click: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val pressure by animateFloatAsState(if (pressed) 1f else 0f, tween(100), label = "Transport press")
    IconButton(click, enabled = media.playback.actions and actions != 0L, interactionSource = interactions) {
        Icon(
            painterResource(icon),
            label,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = if (media.playback.actions and actions != 0L) 1f else 0.4f),
            modifier =
                Modifier.graphicsLayer {
                    scaleX = 1f - 0.12f * pressure
                    scaleY = scaleX
                    alpha = 1f - 0.25f * pressure
                },
        )
    }
}
