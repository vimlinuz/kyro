package io.github.vimlinuz.kyro

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier

@Composable
internal fun AppActions(
    app: App,
    catalog: AppCatalog,
    shortcut: (ShortcutInfo) -> Unit,
    hide: () -> Unit,
    dismiss: () -> Unit,
) {
    val shortcuts by produceState<List<ShortcutInfo>?>(emptyList(), app) { value = catalog.shortcuts(app) }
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
                TextButton(onClick = hide) { Text("Hide app") }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Close") } },
    )
}
