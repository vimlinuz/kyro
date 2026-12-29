package io.github.vimlinuz.kyro

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.datastore.preferences.core.stringSetPreferencesKey

internal fun aliases(key: String) = stringSetPreferencesKey("aliases:$key")

@Composable
internal fun AppActions(
    app: App,
    catalog: AppCatalog,
    names: Set<String>,
    save: (Set<String>) -> Unit,
    shortcut: (ShortcutInfo) -> Unit,
    hide: () -> Unit,
    dismiss: () -> Unit,
) {
    val shortcuts by produceState<List<ShortcutInfo>?>(emptyList(), app) { value = catalog.shortcuts(app) }
    var editing by remember(app) { mutableStateOf(false) }
    if (editing) {
        var text by remember { mutableStateOf(names.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(app.name) },
            text = {
                OutlinedTextField(
                    text,
                    { text = it },
                    singleLine = true,
                    label = { Text("Search aliases") },
                    supportingText = { Text("Separate names with commas. Clear to remove all.") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    save(
                        text
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .toSet(),
                    )
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(app.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (shortcuts == null) Text("Choose Kyro as your default launcher to see app shortcuts.")
                shortcuts.orEmpty().forEach { item ->
                    TextButton(onClick = { shortcut(item) }) { Text(item.shortLabel.toString()) }
                }
                TextButton(onClick = {
                    dismiss()
                    catalog.details(app)
                }) { Text("App info") }
                TextButton(onClick = { editing = true }) { Text("Search aliases") }
                TextButton(onClick = hide) { Text("Hide app") }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Close") } },
    )
}
