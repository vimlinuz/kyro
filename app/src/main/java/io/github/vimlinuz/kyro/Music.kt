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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat

@Composable
internal fun Music(
    players: Players,
    hideIdle: Boolean,
    active: Boolean,
) {
    val media = players.current
    if (players.expired || (media == null && hideIdle)) return
    Column(Modifier.padding(top = 36.dp).widthIn(max = 280.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (media == null) {
            IdleNote()
        } else {
            val colors = MaterialTheme.colorScheme
            val tint = coverTint(media.metadata?.description?.iconBitmap)
            MaterialTheme(
                colorScheme =
                    if (tint ==
                        colors.primary
                    ) {
                        colors
                    } else {
                        colors.copy(primary = tint)
                    },
            ) { NowPlaying(media, players, active) }
        }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NowPlaying(
    media: Media,
    players: Players,
    active: Boolean,
) {
    val context = LocalContext.current
    var switching by remember { mutableStateOf(false) }
    if (switching) {
        AlertDialog(onDismissRequest = { switching = false }, title = { Text("Music player") }, text = {
            Column {
                TextButton({
                    players.select(null)
                    switching = false
                }) { Text("Automatic") }
                players.sessions.forEach { player ->
                    val name = player.controller.packageName
                    val label =
                        remember(name) {
                            runCatching {
                                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(name, 0)).toString()
                            }.getOrDefault(name)
                        }
                    TextButton({
                        players.select(player)
                        switching = false
                    }) {
                        Text(
                            label + " · " + (player.metadata?.description?.title ?: "Paused"),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }, confirmButton = { TextButton({ switching = false }) { Text("Close") } })
    }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (!active) expanded = false }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Cover(media, false)
        Column(Modifier.weight(1f, fill = false).clickable(onClickLabel = "Expand player") { expanded = true }) {
            TrackInfo(media, false)
        }
        IconButton({ expanded = true }) {
            Icon(Icons.Default.KeyboardArrowUp, "Expand player")
        }
    }
    Progress(media, active && !expanded)
    PlaybackButtons(media)
    if (expanded && active) {
        ModalBottomSheet(
            onDismissRequest = { expanded = false },
            sheetState =
                rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                ),
            containerColor = Color(0xFF0D0F12),
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Cover(media, true)
                Column(Modifier.padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TrackInfo(media, true)
                }
                Progress(media, true)
                PlaybackButtons(media)
                SessionControls(media)
                Lyrics(media)
                if (players.sessions.size > 1) TextButton({ switching = true }) { Text("Switch player") }
                TextButton({ expanded = false }) { Text("Collapse") }
            }
        }
    }
}

@Composable
private fun Cover(
    media: Media,
    large: Boolean,
) {
    val context = LocalContext.current
    val size = if (large) 208.dp else 48.dp
    val shape = if (large) RoundedCornerShape(12.dp) else CircleShape
    val cover = media.metadata?.description?.iconBitmap
    var displayed by remember(media.controller.sessionToken) { mutableStateOf(cover) }
    LaunchedEffect(cover, media.controller.sessionToken) {
        // Some players briefly clear art between tracks.
        if (cover == null) kotlinx.coroutines.delay(180)
        displayed = cover
    }
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .clickable(onClickLabel = "Open player") {
                val opened = runCatching { media.controller.sessionActivity?.send() != null }.getOrDefault(false)
                if (!opened) {
                    val intent = context.packageManager.getLaunchIntentForPackage(media.controller.packageName)
                    if (intent != null) {
                        context.openExternal(intent)
                    } else {
                        Toast.makeText(context, "Player unavailable", Toast.LENGTH_SHORT).show()
                    }
                }
            }.pointerInput(media.controller, media.playback.actions) {
                var distance = 0f
                detectHorizontalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
                    val actions = media.playback.actions
                    val controls = media.controller.transportControls
                    if (distance < -20.dp.toPx() && actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L) controls.skipToNext()
                    if (distance > 20.dp.toPx() && actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L) controls.skipToPrevious()
                }) { change, amount ->
                    change.consume()
                    distance += amount
                }
            },
    ) {
        Crossfade(displayed, animationSpec = tween(300), label = "Artwork") { art ->
            if (art != null) {
                Image(art.asImageBitmap(), null, Modifier.size(size), contentScale = ContentScale.Crop)
            } else {
                Icon(painterResource(R.drawable.note), null, Modifier.size(size), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TrackInfo(
    media: Media,
    large: Boolean,
) {
    val description = media.metadata?.description
    val song = description?.title?.toString() ?: media.controller.packageName
    Crossfade(song, animationSpec = tween(180), label = "Track title") { title ->
        Text(
            title,
            textAlign = if (large) TextAlign.Center else TextAlign.Start,
            fontWeight = FontWeight.Medium,
            fontSize = if (large) 22.sp else 16.sp,
            maxLines = if (large) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Text(
        media.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: description?.subtitle?.toString().orEmpty(),
        fontSize = if (large) 15.sp else 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PlaybackButtons(media: Media) {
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
