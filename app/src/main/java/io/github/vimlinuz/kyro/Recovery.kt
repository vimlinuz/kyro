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

internal fun repeatedFailure(
    newest: Long,
    previous: Long,
    now: Long,
): Boolean = previous > 0 && newest - previous in 0L..120_000L && now - newest in 0L..300_000L

internal data class ExitHistory(
    val latest: Long = 0,
    val repeated: Boolean = false,
)

// Check before applying custom fonts, media and third-party widgets. A normal kill breaks the streak.
internal suspend fun Context.exitHistory(): ExitHistory =
    withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 30) return@withContext ExitHistory()
        try {
            val exits = getSystemService(ActivityManager::class.java)?.getHistoricalProcessExitReasons(packageName, 0, 2).orEmpty()

            fun failure(index: Int): Long {
                val exit = exits.getOrNull(index) ?: return 0
                return when (exit.reason) {
                    ApplicationExitInfo.REASON_CRASH,
                    ApplicationExitInfo.REASON_CRASH_NATIVE,
                    ApplicationExitInfo.REASON_ANR,
                    -> exit.timestamp

                    else -> 0
                }
            }
            val latest = failure(0)
            ExitHistory(latest, repeatedFailure(latest, failure(1), System.currentTimeMillis()))
        } catch (_: RuntimeException) {
            ExitHistory()
        }
    }

@Composable
internal fun MainActivity.SafeStart(retry: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Kyro stopped repeatedly") },
        text = { Text("Your settings and widgets are saved. Retry Kyro or choose a different Home app.") },
        confirmButton = { TextButton(retry) { Text("Retry Kyro") } },
        dismissButton = {
            TextButton({ openExternal(android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }) { Text("Home settings") }
        },
    )
}

@Composable
internal fun MainActivity.Recovery(
    values: Preferences,
    latest: Long,
) {
    if (values[widgetOrder].isNullOrEmpty() || values[widgetsPaused] == true) return
    var crash by remember(latest) { mutableLongStateOf(latest) }
    val scope = rememberCoroutineScope()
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
