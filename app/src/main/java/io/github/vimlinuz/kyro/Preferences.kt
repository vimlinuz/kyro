package io.github.vimlinuz.kyro

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.launch

internal val Context.preferences by preferencesDataStore("kyro")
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
                hideMusic to "Hide music without a session",
                twentyFour to "24-hour clock",
                showAlarm to "Next alarm on widget page",
                showBattery to "Battery on widget page",
            )
        options.forEach { (key, title) ->
            val checked = values[key] ?: (key != hideMusic)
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
        if (hidden.isNotEmpty()) {
            Text("Hidden apps", Modifier.padding(top = 20.dp), color = MaterialTheme.colorScheme.primary)
            hidden.forEach { app ->
                TextButton(onClick = { restore(app) }) { Text("Show ${app.name}") }
            }
        }
    }
}
