package io.github.vimlinuz.kyro

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun Music(
    players: Players,
    active: Boolean,
    widgets: Boolean = false,
) {
    val options = (if (widgets) MusicPage.Widgets else MusicPage.Home).read(LocalOptions.current)
    val media = players.current
    if (!options.visible || players.expired || (media == null && options.hide)) return
    Column(
        Modifier.padding(top = 36.dp).widthIn(max = if (options.inline) 360.dp else 280.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (media == null) {
            IdleNote()
        } else {
            val colors = MaterialTheme.colorScheme
            val tint = if (options.tint) coverTint(media.metadata?.description?.iconBitmap) else colors.primary
            MaterialTheme(
                colorScheme =
                    if (tint ==
                        colors.primary
                    ) {
                        colors
                    } else {
                        colors.copy(primary = tint)
                    },
            ) { NowPlaying(media, players, active, options) }
        }
    }
}

@Composable
private fun IdleNote() {
    val context = LocalContext.current
    var explain by remember { mutableStateOf(false) }
    Box(
        Modifier.size(touchTarget).fadeAction(role = Role.Button) {
            if (context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)) {
                Toast.makeText(context, "Start playback in a music app", Toast.LENGTH_SHORT).show()
            } else {
                explain = true
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.note), "Music controls", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("Enable music controls?") },
            text = {
                Text(
                    "Allow notification access for Kyro to control playback. Notification indicators and previews have separate switches in Kyro settings.",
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
                }) { Text("Manage notification access") }
            },
            dismissButton = { TextButton({ explain = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NowPlaying(
    media: Media,
    players: Players,
    active: Boolean,
    options: MusicOptions,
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

    fun perform(action: MusicAction) {
        val controls = media.controller.transportControls
        when (action) {
            MusicAction.Open -> {
                val opened = runCatching { media.controller.sessionActivity?.send() != null }.getOrDefault(false)
                if (!opened) {
                    val intent = context.packageManager.getLaunchIntentForPackage(media.controller.packageName)
                    if (intent != null) {
                        context.openExternal(intent)
                    } else {
                        Toast.makeText(context, "Player unavailable", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            MusicAction.Switch -> {
                switching = true
            }

            MusicAction.Toggle -> {
                if (media.playing) controls.pause() else controls.play()
            }

            MusicAction.Next -> {
                controls.skipToNext()
            }

            MusicAction.Previous -> {
                controls.skipToPrevious()
            }

            MusicAction.Off -> {
                return
            }
        }
    }

    fun available(action: MusicAction) =
        action.takeIf {
            it.supported(media.playback.actions, media.playing, players.sessions.size)
        }
    val tap = available(options.tap)
    val hold = available(options.hold)
    val left = available(options.left)
    val right = available(options.right)
    val headerModifier =
        if (tap == null && hold == null) {
            Modifier
        } else {
            Modifier.fadeAction(
                onClickLabel = tap?.label,
                onLongClickLabel = hold?.label,
                onLongClick = hold?.let { { perform(it) } },
                onClick = { tap?.let(::perform) },
            )
        }
    val performSwipe by rememberUpdatedState(::perform)
    val swipe =
        if (left == null && right == null) {
            Modifier
        } else {
            Modifier.pointerInput(media.controller, left, right) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var direction: Gesture? = null
                    while (true) {
                        val change = awaitPointerEvent().changes.singleOrNull() ?: break
                        if (change.id != down.id || change.isConsumed) break
                        val delta = change.position - down.position
                        if (!change.pressed) {
                            if (direction != null && swipeGesture(delta.x, delta.y, 20.dp.toPx()) == direction) {
                                (if (direction == Gesture.Left) left else right)?.let(performSwipe)
                            }
                            break
                        }
                        if (direction == null) {
                            val candidate = swipeGesture(delta.x, delta.y, viewConfiguration.touchSlop) ?: continue
                            // Leave vertical and unassigned swipes to the page.
                            if ((candidate == Gesture.Left && left != null) || (candidate == Gesture.Right && right != null)) {
                                direction = candidate
                            } else {
                                break
                            }
                        }
                        change.consume()
                    }
                }
            }
        }
    MusicLayout(
        options,
        if (options.title) {
            media.metadata
                ?.description
                ?.title
                ?.toString() ?: media.controller.packageName
        } else {
            null
        },
        if (options.artist) {
            media.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: media.metadata
                    ?.description
                    ?.subtitle
                    ?.toString()
        } else {
            null
        },
        media,
        headerModifier.then(swipe),
        image = { PlayerImage(media, options) },
        progress = { Progress(media, active && !switching, options.bar, options.times) },
    )
}

@Composable
internal fun MusicLayout(
    options: MusicOptions,
    song: String?,
    artist: String?,
    media: Media?,
    modifier: Modifier,
    image: @Composable () -> Unit,
    progress: @Composable () -> Unit,
) {
    val showTitle = options.title && !song.isNullOrBlank()
    val showArtist = options.artist && !artist.isNullOrBlank()
    val header = options.image != "None" || showTitle || showArtist
    val largeText = LocalDensity.current.fontScale >= 1.3f
    val inline = options.inline && options.controls && header && !largeText
    if (header) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val weight = if (inline) Modifier.weight(1f, fill = false) else Modifier
            Row(
                weight.then(modifier).heightIn(min = touchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (inline) 8.dp else 12.dp),
            ) {
                if (options.image != "None") image()
                if (showTitle || showArtist) {
                    Column(Modifier.weight(1f, fill = false)) {
                        if (showTitle) {
                            Crossfade(song.orEmpty(), animationSpec = kyroSpring(), label = "Track title") { title ->
                                Text(
                                    title,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp,
                                    maxLines = if (largeText) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (showArtist) {
                            Text(
                                artist.orEmpty(),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (inline) Controls(options, media, true)
        }
    }
    if (options.bar || options.times) progress()
    if (!inline && options.controls) {
        if (header || options.bar || options.times) Spacer(Modifier.height(12.dp))
        Controls(options, media, false)
    }
}

@Composable
private fun Controls(
    options: MusicOptions,
    media: Media?,
    inline: Boolean,
) {
    val playing = media?.playing == true
    val toggle = if (playing) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
    Row(horizontalArrangement = Arrangement.spacedBy(if (inline) 0.dp else 16.dp)) {
        if (options.skip) {
            Transport(R.drawable.previous, "Previous", media, PlaybackState.ACTION_SKIP_TO_PREVIOUS) {
                media?.controller?.transportControls?.skipToPrevious()
            }
        }
        if (options.play) {
            Transport(
                if (playing) R.drawable.pause else R.drawable.play,
                if (playing) "Pause" else "Play",
                media,
                toggle or PlaybackState.ACTION_PLAY_PAUSE,
            ) {
                val controls = media?.controller?.transportControls
                if (playing) controls?.pause() else controls?.play()
            }
        }
        if (options.skip) {
            Transport(R.drawable.next, "Next", media, PlaybackState.ACTION_SKIP_TO_NEXT) {
                media?.controller?.transportControls?.skipToNext()
            }
        }
    }
}

@Composable
private fun Transport(
    icon: Int,
    label: String,
    media: Media?,
    actions: Long,
    click: () -> Unit,
) {
    val supported = media == null || media.playback.actions and actions != 0L
    Box(
        Modifier
            .size(touchTarget)
            .fadeAction(role = Role.Button, enabled = media != null && supported, scaleOnPress = true, onClick = click),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            label,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = if (supported) 1f else 0.4f),
        )
    }
}

@Composable
private fun PlayerImage(
    media: Media,
    options: MusicOptions,
) {
    val cover =
        if (options.image == "App icon") {
            val context = LocalContext.current
            val name = media.controller.packageName
            val size = with(LocalDensity.current) { 48.dp.roundToPx() }
            val icon by produceState<Bitmap?>(null, name, size) {
                value =
                    withContext(Dispatchers.IO) {
                        runCatching { context.packageManager.getApplicationIcon(name).toBitmap(size, size) }.getOrNull()
                    }
            }
            icon
        } else {
            media.metadata?.description?.iconBitmap
        }
    var displayed by remember(media.controller.sessionToken, options.image) { mutableStateOf(cover) }
    LaunchedEffect(cover, media.controller.sessionToken, options.image) {
        if (cover == null) kotlinx.coroutines.delay(180)
        displayed = cover
    }
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape),
    ) {
        Crossfade(displayed, animationSpec = kyroSpring(480f), label = "Artwork") { art ->
            if (art != null) {
                Image(art.asImageBitmap(), null, Modifier.size(48.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            } else {
                Icon(painterResource(R.drawable.note), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
