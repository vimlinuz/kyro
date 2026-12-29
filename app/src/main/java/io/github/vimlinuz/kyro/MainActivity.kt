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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.retryWhen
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

    private val widgets = WidgetController(this)

    override fun onSaveInstanceState(outState: Bundle) {
        widgets.save(outState)
        super.onSaveInstanceState(outState)
    }

    // AppWidgetHost supplies its own configuration activity request code.
    @Deprecated("Required by AppWidgetHost")
    @Suppress("DEPRECATION")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        if (requestCode == CONFIGURE_WIDGET) {
            widgets.finish(resultCode == RESULT_OK)
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    private val catalog by lazy { AppCatalog(applicationContext) }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) catalog.trim()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (widgets.restore(savedInstanceState)) page = Page.Widgets
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val contents =
            kotlinx.coroutines.flow
                .flow {
                    kotlinx.coroutines.suspendCancellableCoroutine<Unit> { resume ->
                        window.decorView.postOnAnimation { resume.resumeWith(Result.success(Unit)) }
                    }
                    emitAll(catalog.apps)
                }.stateIn(lifecycleScope, SharingStarted.WhileSubscribed(5000), emptyList())

        fun launched(app: App) {
            lifecycleScope.launch { saveOptions { it.recordLaunch(app.key, System.currentTimeMillis()) } }
            goHome()
        }

        fun setHidden(
            app: App,
            hide: Boolean,
        ) {
            lifecycleScope.launch {
                saveOptions { prefs ->
                    val current = prefs[hiddenApps].orEmpty()
                    prefs[hiddenApps] = if (hide) current + app.key else current - app.key
                }
            }
        }
        setContent {
            val options =
                remember {
                    preferences.data
                        .retryWhen { cause, attempt ->
                            if (cause !is java.io.IOException || attempt >= 2) {
                                false
                            } else {
                                kotlinx.coroutines.delay(250)
                                true
                            }
                        }.catch { if (it is java.io.IOException) emit(emptyPreferences()) else throw it }
                }
            val stored by options.collectAsStateWithLifecycle(null)
            val values = stored ?: emptyPreferences()
            Appearance(values) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (values.choice("dim", "64").toIntOrNull() ?: 64).coerceIn(0, 100) / 100f))
                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                        .windowInsetsPadding(WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom)),
                ) {
                    var access by remember { mutableStateOf(false) }
                    if (access || (stored != null && values[introduced] != true)) {
                        Setup {
                            access = false
                            lifecycleScope.launch { saveOptions { it[introduced] = true } }
                        }
                    }
                    if (values[introduced] == true && !access) Recovery(values)
                    val installed by contents.collectAsStateWithLifecycle()
                    val hiddenKeys = values[hiddenApps].orEmpty()
                    val (hidden, apps) =
                        remember(installed, hiddenKeys, stored == null) {
                            if (stored == null) emptyList<App>() to emptyList() else installed.partition { it.key in hiddenKeys }
                        }
                    val sessions =
                        remember {
                            kotlinx.coroutines.flow.flow {
                                androidx.compose.runtime.withFrameNanos {}
                                emitAll(applicationContext.mediaSessions())
                            }
                        }
                    val players by sessions.collectAsStateWithLifecycle(emptyList())
                    val media = rememberPlayers(players, values.choice("pauseTimeout", "Never"))
                    var selected by remember(page) { mutableStateOf<App?>(null) }
                    val manage: (App) -> Unit = { selected = it }
                    selected?.let { app ->
                        AppActions(app, catalog, values[aliases(app.key)].orEmpty(), save = { names ->
                            selected = null
                            lifecycleScope.launch {
                                saveOptions { prefs ->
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
                    val side = values.choice("rail", "Both")
                    val alphabet = remember(side) { Alphabet(side) }
                    val perform: (Action) -> Unit = { action ->
                        when (action) {
                            Action.Notifications -> if (!HomeGestures.notifications()) setup = true
                            Action.Recents -> if (!HomeGestures.recents()) setup = true
                            Action.Lock -> if (Build.VERSION.SDK_INT >= 28 && !HomeGestures.lock()) setup = true
                            else -> action.destination?.let { page = it }
                        }
                    }
                    Pages(
                        page,
                        Modifier.fillMaxSize().browseEdges(page, alphabet) { page = Page.Drawer },
                        values::action,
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
                                            }.pointerInput(values) {
                                                detectTapGestures(
                                                    onTap = { if (values.action(Gesture.Hold) != Action.Settings) page = Page.Settings },
                                                    onLongPress = { perform(values.action(Gesture.Hold)) },
                                                    onDoubleTap = { perform(values.action(Gesture.DoubleTap)) },
                                                )
                                            },
                                    ) { Home(values[twentyFour] ?: true, media, values[hideMusic] == true, page == Page.Home) }
                                }

                                Page.Settings -> {
                                    LauncherSettings(values, hidden, apps, catalog, widgets, { access = true }) { setHidden(it, false) }
                                }

                                Page.Widgets -> {
                                    Widgets(values, media, widgets, page == Page.Widgets)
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
