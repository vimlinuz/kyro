package io.github.vimlinuz.kyro

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
internal val hideMusic = booleanPreferencesKey("hideIdleMusic")
internal val hiddenApps = stringSetPreferencesKey("hidden")

private enum class Section(
    val title: String,
) {
    Home("Home and clock"),
    Drawer("App drawer"),
    Search("Search and history"),
    Gestures("Gestures"),
    Music("Music"),
    Widgets("Widgets"),
    Hidden("Hidden apps"),
}

@Composable
internal fun LauncherSettings(
    values: Preferences,
    hidden: List<App>,
    apps: List<App>,
    catalog: AppCatalog,
    widgets: WidgetController,
    setup: () -> Unit,
    restore: (App) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var section by rememberSaveable { mutableStateOf<Section?>(null) }
    val current = section
    BackHandler(current != null) { section = null }
    key(current) {
        Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (current == Section.Home) 0f else 0.88f))) {
            Row(Modifier.fillMaxWidth().background(Color.Black).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (current != null) TextButton({ section = null }) { Text("Back") }
                Text(current?.title ?: "Kyro", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (current == Section.Home) WallpaperContent { HomePreview(values) }
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                if (current == null) {
                    Section.entries.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth().clickable { section = item }.heightIn(min = 60.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(setup) { Text("Setup and permissions") }
                }
                if (current == Section.Widgets) {
                    var picker by rememberSaveable { mutableStateOf(false) }
                    TextButton({ picker = true }, enabled = values[widgetsPaused] != true) { Text("Add widget") }
                    if (picker) WidgetPicker(widgets) { picker = false }
                    Choice(values, "widgetRadius", "Corner radius (dp)", "0", listOf("0", "8", "12", "16", "24", "32"))
                    Choice(values, "widgetOpacity", "Background opacity (%)", "100", listOf("0", "25", "50", "75", "100"))
                    Text(
                        "Only widgets with a separate background support opacity. Text and controls stay visible.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Choice(values, "widgetGap", "Widget spacing (dp)", "16", listOf("0", "8", "16", "24", "32"))
                }
                if (current == Section.Music) {
                    Choice(values, "pauseTimeout", "Hide after pause (min)", "Never", listOf("Never", "1", "5", "15", "30", "60"))
                    Text(
                        "Tap the cover to open the player. Swipe it to skip tracks. When several players are available, tap the title to switch.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (current == Section.Search) SearchOptions(values)
                if (current == Section.Drawer) apps.take(2).forEach { AppRow(it, catalog, {}, {}) }
                val options =
                    when (current) {
                        Section.Home -> {
                            listOf(
                                twentyFour to "24-hour clock",
                                status to "Show status bar",
                                immersive to "Immersive home",
                                accent to "System accent color",
                            )
                        }

                        Section.Gestures -> {
                            listOf(vibrate to "Gesture feedback", quickRecents to "Swipe up just above the navigation bar for Recents")
                        }

                        Section.Drawer -> {
                            listOf(adaptive to "Use themed icon masks")
                        }

                        Section.Music -> {
                            listOf(hideMusic to "Hide music without a session", artworkColor to "Use artwork colors")
                        }

                        Section.Widgets -> {
                            listOf(
                                widgetsPaused to "Pause Android widgets",
                                showAlarm to "Next alarm",
                            )
                        }

                        else -> {
                            emptyList()
                        }
                    }
                options.forEach { (key, title) ->
                    if ((key == accent && android.os.Build.VERSION.SDK_INT < 31) ||
                        (key == adaptive && android.os.Build.VERSION.SDK_INT < 33)
                    ) {
                        return@forEach
                    }
                    val checked =
                        values[key]
                            ?: (key != hideMusic && key != accent && key != immersive && key != widgetsPaused && key != artworkColor)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(checked, role = Role.Switch) { enabled ->
                                scope.launch { context.saveOptions { it[key] = enabled } }
                            }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                        Switch(checked, onCheckedChange = null)
                    }
                }

                fun fonts(key: String) =
                    listOf("System", "Mono", "Serif") +
                        if (values.choice(key + "Version", "").isNotEmpty()) listOf("Imported") else emptyList()
                if (current == Section.Home) {
                    Choice(values, "position", "Content position", "Center", listOf("Top", "Upper", "Center", "Lower", "Bottom"))
                    Choice(
                        values,
                        "date",
                        "Date format",
                        "EEEE · dd MMM",
                        listOf("EEEE · dd MMM", "EEE, MMM d", "dd/MM/yyyy", "yyyy-MM-dd", "MMMM d, yyyy", "EEEE", "Hidden"),
                    )
                    CustomDate(values)
                    Choice(values, "clockSize", "Clock size (sp)", "80", listOf("56", "68", "80", "96", "112"))
                    Choice(values, "clockFont", "Clock typeface", "Mono", fonts("clockFont"))
                    ImportFont("clockFont")
                    Choice(values, "alignment", "Clock alignment", "Center", listOf("Start", "Center", "End"))
                    Choice(values, "dim", "Wallpaper dimming (%)", "64", listOf("0", "25", "50", "64", "75", "90", "100"))
                }
                if (current == Section.Drawer) {
                    Choice(values, "rail", "Alphabet edge", "Both", listOf("Both", "Left", "Right", "Off"))
                    Choice(values, "icons", "Icon size (dp)", "32", listOf("24", "32", "40", "48"))
                    Choice(values, "spacing", "Row height (dp)", "Auto", listOf("Auto", "48", "56", "64", "72"))
                    Choice(values, "font", "App typeface", "System", fonts("font"))
                    ImportFont("font")
                    Choice(values, "text", "App label size (sp)", "17", listOf("14", "15", "17", "19", "22"))
                }
                if (current == Section.Gestures) {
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
                    Text(
                        "If long press changes, tap an empty spot on Home for settings.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (current == Section.Hidden) {
                    if (hidden.isEmpty()) Text("No hidden apps")
                    hidden.forEach { app ->
                        TextButton(onClick = { restore(app) }) { Text("Show ${app.name}") }
                    }
                }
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
                        scope.launch { context.saveOptions { it[stringPreferencesKey(key)] = item } }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (item == current) "✓  $item" else item) }
                }
            }
        }, confirmButton = { TextButton({ open = false }) { Text("Close") } })
    }
}
