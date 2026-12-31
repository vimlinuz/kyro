package io.github.vimlinuz.kyro

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.Contacts
import android.provider.Settings
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val searchContacts = booleanPreferencesKey("contacts")
internal val destinations =
    SearchIndex(
        listOf(
            "Wi-Fi" to Settings.ACTION_WIFI_SETTINGS,
            "Bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
            "Display" to Settings.ACTION_DISPLAY_SETTINGS,
            "Sound" to Settings.ACTION_SOUND_SETTINGS,
            "Battery saver" to Settings.ACTION_BATTERY_SAVER_SETTINGS,
            "Notification access" to Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
            "Accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
            "Location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
            "Applications" to Settings.ACTION_APPLICATION_SETTINGS,
            "Date and time" to Settings.ACTION_DATE_SETTINGS,
            "Security" to Settings.ACTION_SECURITY_SETTINGS,
            "Storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            "Language" to Settings.ACTION_LOCALE_SETTINGS,
            "Default launcher" to Settings.ACTION_HOME_SETTINGS,
            "System settings" to Settings.ACTION_SETTINGS,
        ),
        aliases = { if (it.first == "Wi-Fi") setOf("wifi", "wireless") else emptySet() },
    ) { it.first }

internal fun Context.openExternal(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: RuntimeException) {
        Toast.makeText(this, "Unavailable on this device", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun canReadContacts(): Boolean {
    val context = LocalContext.current
    val state = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value
    return remember(context, state) {
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
internal fun contactMatches(
    enabled: Boolean,
    query: String,
): List<Pair<String, Uri>>? {
    val context = LocalContext.current
    val term = query.trim()
    if (!enabled || term.length < 2) return emptyList()
    var matches by remember(term) { mutableStateOf<List<Pair<String, Uri>>?>(null) }
    // Keep this query's last result while paused, but cancel any pending lookup.
    if (LocalLifecycleOwner.current.lifecycle.currentStateAsState().value != Lifecycle.State.RESUMED) return matches
    LaunchedEffect(term) {
        delay(50)
        matches =
            withContext(Dispatchers.IO) {
                val path = Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI, Uri.encode(term))
                val columns = arrayOf(Contacts.DISPLAY_NAME_PRIMARY, Contacts._ID, Contacts.LOOKUP_KEY)
                try {
                    buildList {
                        context.contentResolver.query(path, columns, null, null, null)?.use { cursor ->
                            while (size < 5 && cursor.moveToNext()) {
                                val name = cursor.getString(0) ?: continue
                                val uri = Contacts.getLookupUri(cursor.getLong(1), cursor.getString(2)) ?: continue
                                add(name to uri)
                            }
                        }
                    }
                } catch (_: RuntimeException) {
                    emptyList()
                }
            }
    }
    return matches
}

// Granting access for @ must never change the ordinary Contacts provider.
@Composable
internal fun ContactAccessButton() {
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { denied = !it }
    TextButton({
        if (denied) {
            context.openExternal(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        } else {
            request.launch(Manifest.permission.READ_CONTACTS)
        }
    }) {
        Text(if (denied) "Open app permissions" else "Allow contact access")
    }
}
