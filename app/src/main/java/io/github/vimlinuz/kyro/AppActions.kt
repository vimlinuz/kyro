package io.github.vimlinuz.kyro

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

internal class AppMenu(
    val launch: (App, ShortcutInfo) -> Unit,
) {
    var selected by mutableStateOf<App?>(null)
}

@Composable
internal fun AppActions(
    app: App,
    catalog: AppCatalog,
    menu: AppMenu,
) {
    val shortcuts by produceState<List<ShortcutInfo>>(emptyList(), app) { value = catalog.shortcuts(app).orEmpty() }
    DropdownMenu(
        expanded = true,
        properties =
            androidx.compose.ui.window
                .PopupProperties(focusable = true, securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn),
        onDismissRequest = { menu.selected = null },
        modifier = Modifier.widthIn(min = 192.dp, max = 300.dp),
        offset = DpOffset(20.dp, 0.dp),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 0.dp,
    ) {
        NotificationMenu(app, menu, shortcuts)
        shortcuts.forEach { shortcut ->
            DropdownMenuItem(
                text = { Text(shortcut.shortLabel.toString()) },
                onClick = {
                    menu.selected = null
                    menu.launch(app, shortcut)
                },
            )
        }
        DropdownMenuItem(
            text = { Text("App info") },
            leadingIcon = { Icon(Icons.Outlined.Info, null) },
            onClick = {
                menu.selected = null
                catalog.details(app)
            },
        )
    }
}
