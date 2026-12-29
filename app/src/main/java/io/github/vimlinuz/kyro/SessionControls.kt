package io.github.vimlinuz.kyro

import android.content.Intent
import android.media.AudioManager
import android.media.MediaRouter2
import android.media.VolumeProvider
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext

internal fun playbackMode(
    id: String,
    name: String,
): String? {
    val key = "$id $name".lowercase()
    return when {
        "shuffle" in key -> "Shuffle"
        "repeat" in key -> "Repeat"
        else -> null
    }
}

@Composable
internal fun SessionControls(media: Media) {
    val context = LocalContext.current
    val controller = media.controller
    val modes =
        media.playback.customActions
            .mapNotNull { action ->
                playbackMode(action.action, action.name.toString())?.let { it to action }
            }.distinctBy { it.first }

    fun attempt(block: () -> Unit) {
        runCatching(block).onFailure { Toast.makeText(context, "Control unavailable", Toast.LENGTH_SHORT).show() }
    }
    if (modes.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.Center) {
            modes.forEach { (mode, action) ->
                TextButton({
                    attempt { controller.transportControls.sendCustomAction(action, null) }
                }) { Text(action.name.toString().ifBlank { mode }, maxLines = 2) }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (controller.playbackInfo.volumeControl != VolumeProvider.VOLUME_CONTROL_FIXED) {
            TextButton({ attempt { controller.adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI) } }) { Text("Vol −") }
            TextButton({ attempt { controller.adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI) } }) { Text("Vol +") }
        }
        OutputButton(media)
    }
}

@Composable
private fun OutputButton(media: Media) {
    val context = LocalContext.current
    var fallback by remember { mutableStateOf(false) }
    TextButton({
        val opened =
            Build.VERSION.SDK_INT >= 34 &&
                runCatching {
                    val router = MediaRouter2.getInstance(context)
                    if (Build.VERSION.SDK_INT >= 37) {
                        router.showSystemOutputSwitcher(media.controller.sessionToken)
                    } else {
                        router.showSystemOutputSwitcher()
                    }
                }.getOrDefault(false)
        fallback = !opened
    }) { Text("Output") }
    if (fallback) {
        AlertDialog(
            onDismissRequest = { fallback = false },
            title = { Text("Audio output") },
            text = {
                Text(
                    "Choose Media output in Quick Settings, or use the output button in your music app. You can also connect a Bluetooth device.",
                )
            },
            confirmButton = {
                TextButton({
                    fallback = false
                    context.openExternal(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }) { Text("Bluetooth") }
            },
            dismissButton = {
                if (HomeGestures.available) {
                    TextButton({
                        fallback = false
                        if (!HomeGestures.quickSettings()) {
                            Toast
                                .makeText(context, "Swipe down twice for Quick Settings", Toast.LENGTH_SHORT)
                                .show()
                        }
                    }) { Text("Quick Settings") }
                } else {
                    TextButton({ fallback = false }) { Text("Close") }
                }
            },
        )
    }
}
