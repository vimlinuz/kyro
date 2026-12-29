package io.github.vimlinuz.kyro

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.launch

internal enum class Provider(
    val label: String,
    val key: Preferences.Key<Boolean>,
) {
    Apps("Apps", booleanPreferencesKey("searchApps")),
    Settings("System settings", booleanPreferencesKey("searchSettings")),
    Contacts("Contacts", searchContacts),
}

private val orderKey = stringPreferencesKey("providerOrder")

private fun Preferences.order(): List<Provider> {
    val saved = this[orderKey].orEmpty().split(',')
    return Provider.entries.sortedBy { saved.indexOf(it.name).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }
}

internal fun Preferences.providers() = order().filter { this[it.key] ?: (it != Provider.Contacts) }

@Composable
internal fun SearchOptions(values: Preferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allowed = canReadContacts()

    fun enable(
        provider: Provider,
        enabled: Boolean,
    ) {
        scope.launch { context.saveOptions { it[provider.key] = enabled } }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { enable(Provider.Contacts, it) }
    val order = values.order()
    Text("Go opens the first result in this order.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    order.forEachIndexed { index, provider ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(provider.label, Modifier.weight(1f))
            if (index > 0) {
                TextButton({
                    val updated = order.toMutableList().apply { add(index - 1, removeAt(index)) }
                    scope.launch { context.saveOptions { it[orderKey] = updated.joinToString(",") { p -> p.name } } }
                }) { Text("Move up") }
            }
            Switch(provider in values.providers() && (provider != Provider.Contacts || allowed), {
                if (it && provider == Provider.Contacts && !allowed) {
                    request.launch(android.Manifest.permission.READ_CONTACTS)
                } else {
                    enable(provider, it)
                }
            })
        }
    }
    var confirm by remember { mutableStateOf(false) }
    Text(
        "Search text is never saved. Clearing history resets recent and frequent apps and their ranking.",
        Modifier.padding(top = 32.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton({ confirm = true }) { Text("Clear usage history") }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear usage history?") },
            text = { Text("Hidden apps and aliases will stay as they are.") },
            confirmButton = {
                TextButton({
                    scope.launch { context.saveOptions { it.clearUsage() } }
                    confirm = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
        )
    }
}
