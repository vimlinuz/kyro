package io.github.vimlinuz.kyro

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

internal val widgetsPaused = booleanPreferencesKey("widgetsPaused")
private val lastHandled = longPreferencesKey("lastHandledExit")

internal suspend fun Context.saveOptions(change: (MutablePreferences) -> Unit) {
    try {
        preferences.edit { change(it) }
    } catch (_: IOException) {
        Toast.makeText(this, "Unable to save changes. Check device storage.", Toast.LENGTH_SHORT).show()
    }
}

// Use Android's exit record. Never intercept fatal exceptions or restart in a loop.
@Composable
internal fun MainActivity.Recovery(values: Preferences) {
    if (Build.VERSION.SDK_INT < 30 || values[widgetOrder].isNullOrEmpty() || values[widgetsPaused] == true) return
    var crash by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        crash =
            withContext(Dispatchers.IO) {
                runCatching {
                    val previous =
                        getSystemService(ActivityManager::class.java)
                            ?.getHistoricalProcessExitReasons(packageName, 0, 1)
                            ?.firstOrNull()
                    when (previous?.reason) {
                        ApplicationExitInfo.REASON_CRASH,
                        ApplicationExitInfo.REASON_CRASH_NATIVE,
                        ApplicationExitInfo.REASON_ANR,
                        -> previous.timestamp

                        else -> 0L
                    }
                }.getOrDefault(0L)
            }
    }
    if (crash <= (values[lastHandled] ?: 0L)) return

    fun resolve(pause: Boolean) {
        val stamp = crash
        crash = 0L
        scope.launch {
            saveOptions {
                it[lastHandled] = stamp
                it[widgetsPaused] = pause
            }
        }
    }
    AlertDialog(onDismissRequest = { resolve(false) }, title = { Text("Kyro stopped unexpectedly") }, text = {
        Text("You can pause Android widgets while troubleshooting. Your layout stays saved. Resume them in Kyro settings.")
    }, confirmButton = { TextButton({ resolve(true) }) { Text("Pause widgets") } }, dismissButton = {
        TextButton({ resolve(false) }) { Text("Continue") }
    })
}
