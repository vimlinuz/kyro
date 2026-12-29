package io.github.vimlinuz.kyro

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.Contacts
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.compose.LifecycleResumeEffect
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
    var allowed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(context) {
        allowed = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { allowed = false }
    }
    return allowed
}

@Composable
internal fun contactMatches(
    enabled: Boolean,
    query: String,
): List<Pair<String, Uri>> {
    val context = LocalContext.current
    val term = query.trim()
    var matches by remember(enabled, term) { mutableStateOf(emptyList<Pair<String, Uri>>()) }
    LaunchedEffect(enabled, term) {
        if (!enabled || term.length < 2) return@LaunchedEffect
        delay(120)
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
