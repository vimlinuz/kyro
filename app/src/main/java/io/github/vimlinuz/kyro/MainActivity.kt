package io.github.vimlinuz.kyro

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var page by mutableStateOf(Page.Home)

    private fun goHome() {
        page = Page.Home
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        goHome()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val catalog = AppCatalog(applicationContext)
        val contents = catalog.apps.stateIn(lifecycleScope, SharingStarted.Eagerly, emptyList())

        fun launched(app: App) {
            lifecycleScope.launch { preferences.edit { it.recordLaunch(app.key, System.currentTimeMillis()) } }
            goHome()
        }

        fun setHidden(
            app: App,
            hide: Boolean,
        ) {
            lifecycleScope.launch {
                preferences.edit { prefs ->
                    val current = prefs[hiddenApps].orEmpty()
                    prefs[hiddenApps] = if (hide) current + app.key else current - app.key
                }
            }
        }
        setContent {
            MaterialTheme(
                colorScheme =
                    darkColorScheme(
                        onBackground = Color(0xFFF2F4F7),
                        onSurfaceVariant = Color(0xFF9198A1),
                        primary = Color(0xFFF2F4F7),
                    ),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.64f))
                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                        .windowInsetsPadding(WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom)),
                ) {
                    val installed by contents.collectAsStateWithLifecycle()
                    val stored by preferences.data.collectAsStateWithLifecycle(null)
                    val values = stored ?: emptyPreferences()
                    val hiddenKeys = values[hiddenApps].orEmpty()
                    val (hidden, apps) =
                        remember(installed, hiddenKeys, stored == null) {
                            if (stored == null) emptyList<App>() to emptyList() else installed.partition { it.key in hiddenKeys }
                        }
                    LaunchedEffect(apps) { apps.take(14).forEach { catalog.icon(it) } }
                    val media by remember { applicationContext.mediaSessions() }.collectAsStateWithLifecycle(null)
                    var selected by remember(page) { mutableStateOf<App?>(null) }
                    val manage: (App) -> Unit = { selected = it }
                    selected?.let { app ->
                        AppActions(app, catalog, values[aliases(app.key)].orEmpty(), save = { names ->
                            selected = null
                            lifecycleScope.launch {
                                preferences.edit { prefs ->
                                    val key = aliases(app.key)
                                    if (names.isEmpty()) prefs.remove(key) else prefs[key] = names
                                }
                            }
                        }, shortcut = {
                            selected = null
                            if (catalog.launch(app, it)) launched(app)
                        }, hide = {
                            selected = null
                            setHidden(app, true)
                        }, dismiss = { selected = null })
                    }
                    BackHandler(page != Page.Home) { goHome() }
                    val launch: (App) -> Unit = { if (catalog.launch(it)) launched(it) }
                    var setup by remember { mutableStateOf(false) }
                    if (setup) GestureSetup { setup = false }
                    val alphabet = remember { Alphabet() }
                    val perform: (Action) -> Unit = { action ->
                        when (action) {
                            Action.Notifications -> if (!HomeGestures.notifications()) setup = true
                            Action.Lock -> if (Build.VERSION.SDK_INT >= 28 && !HomeGestures.lock()) setup = true
                            else -> action.destination?.let { page = it }
                        }
                    }
                    Pages(
                        page,
                        Modifier.fillMaxSize().browseEdges(page, alphabet) { page = Page.Drawer },
                        { it.default },
                        perform,
                        { goHome() },
                    ) { screen ->
                        Box(Modifier.fillMaxSize()) {
                            when (screen) {
                                Page.Home -> {
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .semantics {
                                                customActions =
                                                    listOf(
                                                        CustomAccessibilityAction("Open apps") {
                                                            page = Page.Drawer
                                                            true
                                                        },
                                                        CustomAccessibilityAction("Search apps") {
                                                            page = Page.Search
                                                            true
                                                        },
                                                        CustomAccessibilityAction("Show widgets") {
                                                            page = Page.Widgets
                                                            true
                                                        },
                                                        CustomAccessibilityAction("Launcher settings") {
                                                            page = Page.Settings
                                                            true
                                                        },
                                                    )
                                            }.pointerInput(Unit) {
                                                detectTapGestures(
                                                    onLongPress = { perform(Action.Settings) },
                                                    onDoubleTap = { perform(Action.Lock) },
                                                )
                                            },
                                    ) { Home(values[twentyFour] ?: true, media, values[hideMusic] == true) }
                                }

                                Page.Settings -> {
                                    LauncherSettings(values, hidden) { setHidden(it, false) }
                                }

                                Page.Widgets -> {
                                    Widgets(values, media)
                                }

                                Page.Search -> {
                                    Search(page == Page.Search, apps, catalog, values, launch, manage)
                                }

                                Page.Drawer -> {
                                    Drawer(apps, catalog, alphabet, launch, manage)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
