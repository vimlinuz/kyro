package io.github.vimlinuz.kyro

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

internal val Context.preferences by preferencesDataStore(
    "kyro",
    produceMigrations = { listOf(DateVisibilityMigration) },
    corruptionHandler =
        androidx.datastore.core.handlers
            .ReplaceFileCorruptionHandler {
                androidx.datastore.preferences.core
                    .emptyPreferences()
            },
)
internal val twentyFour = booleanPreferencesKey("clock24")
internal val homeProgress = booleanPreferencesKey("homeProgress")
internal val homeTimes = booleanPreferencesKey("homeTimes")
internal val widgetEditButton = booleanPreferencesKey("widgetEditButton")
internal val widgetClock = booleanPreferencesKey("widgetClock")
internal val widgetDate = booleanPreferencesKey("widgetDate")
internal val widgetMusic = booleanPreferencesKey("widgetMusic")
internal val widgetProgress = booleanPreferencesKey("widgetProgress")
internal val widgetTimes = booleanPreferencesKey("widgetTimes")
internal val showAlarm = booleanPreferencesKey("showAlarm")
internal val hideMusic = booleanPreferencesKey("hideIdleMusic")
internal val hiddenApps = stringSetPreferencesKey("hidden")

@Composable
internal fun LauncherSettings(
    values: Preferences,
    hidden: List<App>,
    apps: List<App>,
    catalog: AppCatalog,
    widgets: WidgetController,
    setup: () -> Unit,
    setHidden: (App, Boolean) -> Unit,
) {
    val index = remember { settingsIndex(Build.VERSION.SDK_INT) }
    var section by rememberSaveable { mutableStateOf<Section?>(null) }
    var startOnWidgets by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val focus = LocalFocusManager.current
    BackHandler(section != null || query.isNotEmpty()) {
        if (section != null) section = null else query = ""
    }
    val direction = if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1 else 1
    AnimatedContent(
        targetState = section,
        transitionSpec = {
            val sign = if (targetState == null) -direction else direction
            (slideInHorizontally(kyroSpring()) { sign * it / 8 } + fadeIn(kyroSpring())) togetherWith
                (slideOutHorizontally(kyroSpring()) { -sign * it / 8 } + fadeOut(kyroSpring()))
        },
        label = "Settings navigation",
    ) { current ->
        // Home leaves the wallpaper visible between its opaque header and settings list.
        val surface = if (current == Section.Home) Modifier else Modifier.background(Color.Black).launcherPadding()
        Column(Modifier.fillMaxSize().then(surface)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .launcherPadding(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (current != null) IconButton({ section = null }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                Text(
                    current?.title ?: "Kyro",
                    Modifier.padding(start = if (current == null) 16.dp else 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            when (current) {
                null -> {
                    SettingsSearch(query, {
                        query = it
                        list.requestScrollToItem(0)
                    }, "Search settings")
                    val results = remember(query) { index.findSettings(query) }
                    LazyColumn(Modifier.imePadding(), state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
                        if (results.isEmpty()) item { EmptyState("No matching settings") }
                        results.groupBy { it.section.group }.forEach { (group, rows) ->
                            item(group) {
                                Text(
                                    group,
                                    Modifier.padding(start = pageInset, top = 24.dp, bottom = 8.dp).semantics { heading() },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = mono,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            items(rows, key = { it.section.name + it.widgets + it.index }) { result ->
                                val page = result.section
                                val settings = if (result.widgets) page.widgetSettings() else index[page].orEmpty()
                                val setting = settings.getOrNull(result.index)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focus.clearFocus()
                                            if (page == Section.Setup) {
                                                setup()
                                            } else {
                                                startOnWidgets = result.widgets
                                                start = result.index.coerceAtLeast(0)
                                                section = page
                                            }
                                        }.heightIn(min = 56.dp)
                                        .padding(horizontal = pageInset, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(painterResource(page.icon), null, Modifier.size(24.dp))
                                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                                        Text(setting?.title ?: page.title, style = MaterialTheme.typography.titleMedium)
                                        if (setting != null || result.widgets) {
                                            val tab =
                                                when {
                                                    result.widgets -> " · Widgets"
                                                    page.widgetSettings().isNotEmpty() -> " · Home"
                                                    else -> ""
                                                }
                                            Text(
                                                page.title + tab,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        "›",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                Section.Clock -> {
                    ComponentTabs(startOnWidgets) { widgetTab ->
                        val linked = widgetTab && values.linkedClock
                        val rows =
                            when {
                                linked -> widgetClockVisibility
                                widgetTab -> widgetClockSettings
                                else -> homeClockSettings
                            }
                        Column(Modifier.fillMaxSize()) {
                            SettingsDetail(
                                current,
                                rows,
                                if (widgetTab == startOnWidgets && !linked) start else 0,
                                values,
                                apps,
                                catalog,
                                widgets,
                                widgetTab,
                            )
                        }
                    }
                }

                Section.Music -> {
                    MusicSettings(values, start, startOnWidgets)
                }

                Section.Backup -> {
                    BackupSettings(values)
                }

                Section.Manage -> {
                    ManageApps(values, apps, hidden, setHidden)
                }

                Section.Search -> {
                    LazyColumn(contentPadding = PaddingValues(24.dp)) { item { SearchOptions(values) } }
                }

                else -> {
                    SettingsDetail(current, index[current].orEmpty(), start, values, apps, catalog, widgets)
                }
            }
        }
    }
}
