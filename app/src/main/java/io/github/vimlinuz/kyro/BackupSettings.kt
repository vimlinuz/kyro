package io.github.vimlinuz.kyro

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BackupSettings(values: Preferences) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Preferences?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    fun runTask(
        failure: String,
        task: suspend () -> String,
    ) {
        busy = true
        scope.launch {
            try {
                message = task()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = failure
            } finally {
                busy = false
            }
        }
    }
    val export =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
            if (uri != null) {
                runTask("Could not save backup.") {
                    withContext(Dispatchers.IO) {
                        val data = SettingsBackup.encode(values)
                        requireNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(data) }
                    }
                    "Backup saved."
                }
            }
        }
    val select =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runTask("Cannot read this Kyro backup. Settings are unchanged.") {
                    pending =
                        withContext(Dispatchers.IO) {
                            requireNotNull(resolver.openInputStream(uri)).buffered().use { SettingsBackup.decode(it) }
                        }
                    ""
                }
            }
        }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(pageInset), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            "Save your appearance, gestures and search preferences. The file is unencrypted. Keep it private.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Hidden apps, aliases, privacy controls, widgets, history and imported fonts stay on this device.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton({ export.launch("Kyro.kyro") }, enabled = !busy) { Text("Save backup") }
        TextButton({ select.launch(arrayOf("*/*")) }, enabled = !busy) { Text("Restore from file") }
        if (busy || message.isNotBlank()) Text(if (busy) "Working…" else message)
    }
    pending?.let { backup ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("Replace settings?") }, text = {
            Text(
                "This replaces your current appearance and other portable preferences. Your privacy settings, widgets and history will stay in place.",
            )
        }, confirmButton = {
            TextButton({
                pending = null
                runTask("Could not restore settings.") {
                    context.preferences.updateData { SettingsBackup.restore(it, backup) }
                    "Settings restored."
                }
            }) { Text("Restore") }
        }, dismissButton = { TextButton({ pending = null }) { Text("Cancel") } })
    }
}
