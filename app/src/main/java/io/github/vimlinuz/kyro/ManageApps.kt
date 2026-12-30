package io.github.vimlinuz.kyro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.launch

internal fun aliases(key: String) = stringSetPreferencesKey("aliases:$key")

@Composable
internal fun ManageApps(
    values: Preferences,
    apps: List<App>,
    hidden: List<App>,
    setHidden: (App, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<App?>(null) }
    val matches =
        remember(apps, hidden, query) {
            (hidden + apps).filter { it.name.contains(query.trim(), ignoreCase = true) }
        }
    Column(Modifier.imePadding()) {
        SettingsSearch(query, { query = it }, "Find an app")
        LazyColumn {
            if (matches.isEmpty()) item { EmptyState("No matching apps") }
            items(matches, key = App::key) { app ->
                val isHidden = app.key in values[hiddenApps].orEmpty()
                val names = values[aliases(app.key)].orEmpty()
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable { selected = app }
                            .heightIn(min = 64.dp)
                            .padding(vertical = 10.dp),
                    ) {
                        Text(if (app.work) "${app.name} · Work" else app.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            names.joinToString().ifEmpty { "Search aliases" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton({ setHidden(app, !isHidden) }) { Text(if (isHidden) "Show" else "Hide") }
                }
            }
        }
    }
    selected?.let { app ->
        val key = aliases(app.key)
        var text by remember(app) { mutableStateOf(values[key].orEmpty().joinToString()) }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(app.name) },
            text = {
                OutlinedTextField(
                    text,
                    { text = it },
                    singleLine = true,
                    label = { Text("Search aliases") },
                    supportingText = { Text("Separate aliases with commas. Share one across apps to group them with #tag.") },
                )
            },
            confirmButton = {
                TextButton({
                    val names =
                        text
                            .split(',')
                            .map(String::trim)
                            .filter(String::isNotEmpty)
                            .toSet()
                    scope.launch { context.saveOptions { if (names.isEmpty()) it.remove(key) else it[key] = names } }
                    selected = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton({ selected = null }) { Text("Cancel") } },
        )
    }
}
