package io.github.vimlinuz.kyro

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.launch

internal val introduced = booleanPreferencesKey("introduced")

@Composable
internal fun Setup(dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled = LocalOptions.current[searchContacts] == true && canReadContacts()

    fun contacts(value: Boolean) {
        scope.launch { context.saveOptions { it[searchContacts] = value } }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { contacts(it) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Welcome to Kyro") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                "Swipe up for Recents, left for search and right for widgets. Drag along either side for apps. Hold Home to customize. All access below is optional.",
            )
            TextButton({ context.openExternal(Intent(Settings.ACTION_HOME_SETTINGS)) }) { Text("Choose default launcher") }
            Text("Notification access enables music controls. Optional indicators and app menu previews are off by default.")
            TextButton({ context.openExternal(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Notification access") }
            Text("Enable Kyro gestures in Accessibility for notifications, Recents and screen lock. Kyro does not read your screen.")
            TextButton({ context.openExternal(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Gesture access") }
            Text("Include contacts in regular search. Search with @ has its own switch in Search and history.")
            TextButton({
                if (enabled) contacts(false) else request.launch(android.Manifest.permission.READ_CONTACTS)
            }) { Text(if (enabled) "Remove contacts from regular search" else "Add contacts to regular search") }
        }
    }, confirmButton = { TextButton(dismiss) { Text("Done") } })
}
