package io.github.vimlinuz.kyro

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.launch

internal val Context.preferences by preferencesDataStore(
    "kyro",
    corruptionHandler =
        androidx.datastore.core.handlers
            .ReplaceFileCorruptionHandler {
                androidx.datastore.preferences.core
                    .emptyPreferences()
            },
)
internal val twentyFour = booleanPreferencesKey("clock24")
internal val showAlarm = booleanPreferencesKey("showAlarm")
internal val showBattery = booleanPreferencesKey("showBattery")
internal val hideMusic = booleanPreferencesKey("hideIdleMusic")
internal val hiddenApps = stringSetPreferencesKey("hidden")

@Composable
internal fun LauncherSettings(
    values: Preferences,
    hidden: List<App>,
    restore: (App) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("Kyro", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        TextButton(onClick = {
            try {
                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            } catch (_: android.content.ActivityNotFoundException) {
                context.startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }) { Text("Choose default launcher") }
        val options =
            listOf(
                status to "Show status bar",
                vibrate to "Gesture feedback",
                adaptive to "Use themed icon masks",
                accent to "System accent color",
                hideMusic to "Hide music without a session",
                twentyFour to "24-hour clock",
                showAlarm to "Next alarm on widget page",
                showBattery to "Battery on widget page",
            )
        options.forEach { (key, title) ->
            if ((key == accent && android.os.Build.VERSION.SDK_INT < 31) ||
                (key == adaptive && android.os.Build.VERSION.SDK_INT < 33)
            ) {
                return@forEach
            }
            val checked = values[key] ?: (key != hideMusic && key != accent)
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(checked, role = Role.Switch) { enabled ->
                        scope.launch { context.preferences.edit { it[key] = enabled } }
                    }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                Switch(checked, onCheckedChange = null)
            }
        }
        val fonts = listOf("System", "Mono", "Serif")
        Choice(values, "clockSize", "Clock size (sp)", "80", listOf("56", "68", "80", "96", "112"))
        Choice(values, "clockFont", "Clock typeface", "Mono", fonts)
        Choice(values, "alignment", "Clock alignment", "Center", listOf("Start", "Center", "End"))
        Choice(values, "dim", "Wallpaper dimming (%)", "64", listOf("0", "25", "50", "64", "75", "90", "100"))
        Choice(values, "rail", "Alphabet edge", "Both", listOf("Both", "Left", "Right", "Off"))
        Choice(values, "icons", "Icon size (dp)", "32", listOf("24", "32", "40", "48"))
        Choice(values, "spacing", "Row height (dp)", "56", listOf("48", "56", "64", "72"))
        Choice(values, "font", "App typeface", "System", fonts)
        Choice(values, "text", "App label size (sp)", "17", listOf("14", "15", "17", "19", "22"))
        Text("Home gestures", Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.primary)
        Gesture.entries.forEach { gesture ->
            val title =
                when (gesture) {
                    Gesture.Hold -> "Long press"
                    Gesture.DoubleTap -> "Double tap"
                    else -> "Swipe " + gesture.name.lowercase()
                }
            Choice(
                values,
                gesture.name,
                title,
                gesture.default.name,
                Action.entries.filter { it != Action.Lock || android.os.Build.VERSION.SDK_INT >= 28 }.map { it.name },
            )
        }
        Text("If long press changes, tap an empty spot on Home for settings.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (hidden.isNotEmpty()) {
            Text("Hidden apps", Modifier.padding(top = 20.dp), color = MaterialTheme.colorScheme.primary)
            hidden.forEach { app ->
                TextButton(onClick = { restore(app) }) { Text("Show ${app.name}") }
            }
        }
    }
}

@Composable
private fun Choice(
    values: Preferences,
    key: String,
    title: String,
    fallback: String,
    items: List<String>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    val current = values.choice(key, fallback)
    Row(Modifier.fillMaxWidth().clickable { open = true }.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
        Text(current, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        AlertDialog(onDismissRequest = { open = false }, title = { Text(title) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                items.forEach { item ->
                    TextButton(onClick = {
                        open = false
                        scope.launch { context.preferences.edit { it[stringPreferencesKey(key)] = item } }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (item == current) "✓  $item" else item) }
                }
            }
        }, confirmButton = { TextButton({ open = false }) { Text("Close") } })
    }
}
