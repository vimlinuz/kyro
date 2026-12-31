package io.github.vimlinuz.kyro

import android.content.Intent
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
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
        widgets.receive(intent)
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

    override fun dump(
        prefix: String,
        fd: java.io.FileDescriptor?,
        writer: java.io.PrintWriter,
        args: Array<out String>?,
    ) {
        super.dump(prefix, fd, writer, args)
        writer.println(prefix + catalog.cacheStats())
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            catalog.trim(critical = level != android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (widgets.restore(savedInstanceState)) page = Page.Widgets
        if (savedInstanceState == null) widgets.receive(intent)
        val history = MutableStateFlow<ExitHistory?>(null)
        lifecycleScope.launch {
            history.value = kotlinx.coroutines.withTimeoutOrNull(350) { exitHistory() } ?: ExitHistory()
        }
        // Overlap the initial disk read with activity setup and crash-loop detection.
        val options =
            kotlinx.coroutines.flow
                .flow { emitAll(preferences.data) }
                .retryWhen { cause, attempt ->
                    if (cause !is java.io.IOException || attempt >= 2) {
                        false
                    } else {
                        kotlinx.coroutines.delay(250)
                        true
                    }
                }.catch { if (it is java.io.IOException) emit(emptyPreferences()) else throw it }
                .flowOn(Dispatchers.IO)
                .stateIn(lifecycleScope, SharingStarted.Eagerly, null)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val contents =
            catalog.apps.stateIn(lifecycleScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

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
            val stored by options.collectAsStateWithLifecycle()
            val exits by history.collectAsStateWithLifecycle()
            var retry by remember { mutableStateOf(false) }
            val startup = exits ?: return@setContent
            if (startup.repeated && !retry) {
                SafeStart {
                    goHome()
                    retry = true
                }
                return@setContent
            }
            val values = stored ?: emptyPreferences()
            Appearance(values, page) { dim ->
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim))) {
                    var access by remember { mutableStateOf(false) }
                    if (access || (stored != null && values[introduced] != true)) {
                        Setup {
                            access = false
                            lifecycleScope.launch { saveOptions { it[introduced] = true } }
                        }
                    }
                    if (values[introduced] == true && !access) Recovery(values, startup.latest)
                    val pin = widgets.confirmation
                    if (pin != null && stored != null && !access && values[introduced] == true) {
                        androidx.compose.runtime.key(pin) {
                            ConfirmWidgetPin(pin, values[widgetsPaused] == true) { widgets.respond(pin, it) }
                        }
                    }
                    val installed by contents.collectAsStateWithLifecycle()

                    // An empty profile is a completed query too.
                    androidx.activity.compose.ReportDrawnWhen { stored != null && installed != null }
                    val hiddenKeys = values[hiddenApps].orEmpty()
                    val (hidden, apps) =
                        remember(installed, hiddenKeys, stored == null) {
                            val visible = if (stored == null) emptyList() else installed.orEmpty()
                            if (hiddenKeys.isEmpty()) emptyList<App>() to visible else visible.partition { it.key in hiddenKeys }
                        }
                    val index =
                        remember(apps, values) {
                            lazy {
                                SearchIndex(
                                    apps,
                                    frequency = { values.frequency(it.key) },
                                    aliases = { values[aliases(it.key)].orEmpty() },
                                    name = App::name,
                                )
                            }
                        }
                    val suggestions = remember(apps, values) { lazy { values.suggestions(apps, App::key) } }
                    val sections = remember(apps) { DrawerSections(apps, App::letter) }
                    val themed = values[adaptive] != false
                    val size = with(androidx.compose.ui.platform.LocalDensity.current) { values.iconSize().roundToPx() }
                    LaunchedEffect(apps, themed, suggestions, size) {
                        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                            // Prime a single viewport after the first home frame.
                            androidx.compose.runtime.withFrameNanos {}
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                val first = sections.firstApps(16)
                                repeat(2) { lane ->
                                    launch {
                                        for (i in lane until first.size step 2) catalog.icon(first[i], themed, size)
                                    }
                                }
                            }
                            // Warm at most six other icons before the first search swipe.
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                if (Provider.Apps in values.providers()) {
                                    val (recent, frequent) = suggestions.value
                                    for (app in recent + frequent) catalog.icon(app, themed, size)
                                }
                            }
                        }
                    }
                    var initialized by remember { mutableStateOf(false) }
                    LaunchedEffect(installed != null) {
                        if (installed != null) initialized = true
                    }
                    val homeMusicHeight = remember { mutableIntStateOf(0) }
                    val sessionScope = androidx.compose.runtime.rememberCoroutineScope()
                    val sessions =
                        remember(sessionScope) {
                            lazy {
                                applicationContext
                                    .mediaSessions()
                                    .onStart { androidx.compose.runtime.withFrameNanos {} }
                                    .stateIn(sessionScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)
                            }
                        }
                    val selection = remember { mutableStateOf<android.media.session.MediaSession.Token?>(null) }

                    @androidx.compose.runtime.Composable
                    fun media(surface: MusicPage): Players {
                        val enabled = remember(surface, stored) { stored != null && surface.read(values).visible }
                        val players =
                            if (enabled && initialized) {
                                sessions.value
                                    .collectAsStateWithLifecycle(minActiveState = androidx.lifecycle.Lifecycle.State.RESUMED)
                                    .value
                            } else {
                                emptyList()
                            }
                        return rememberPlayers(players, values.choice("pauseTimeout", "Never"), selection)
                    }
                    val menu =
                        remember {
                            AppMenu { app, shortcut -> if (catalog.launch(app, shortcut)) launched(app) }
                        }
                    val searchMenu = remember { AppMenu(menu.launch) }
                    LaunchedEffect(page, apps) {
                        menu.selected = null
                        searchMenu.selected = null
                    }
                    val added = widgets.added.intValue
                    LaunchedEffect(added) {
                        if (added != 0) page = Page.Widgets
                    }
                    BackHandler(page != Page.Home) { goHome() }
                    val launch: (App) -> Unit = { if (catalog.launch(it)) launched(it) }
                    var setup by remember { mutableStateOf(false) }
                    if (setup) GestureSetup { setup = false }
                    val side = values.choice("rail", "Both")
                    val heightPercent = values.choice(railHeight.key, railHeight.default.toString()).toIntOrNull() ?: railHeight.default
                    val alphabet = remember(side, heightPercent) { Alphabet(side, heightPercent) }
                    val perform: (Action) -> Unit = { action ->
                        when (action) {
                            Action.Notifications -> if (!HomeGestures.notifications()) setup = true
                            Action.Recents -> if (!HomeGestures.recents()) setup = true
                            Action.Lock -> if (!HomeGestures.lock()) setup = true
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
                        WallpaperContent(settings = screen == Page.Settings) {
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
                                    ) {
                                        Home(values[twentyFour] ?: true, media(MusicPage.Home), page == Page.Home, homeMusicHeight)
                                        if (initialized && page == Page.Home) {
                                            ChargingIndicator(values.choice(chargingAnimation.key, chargingAnimation.default))
                                        }
                                    }
                                }

                                Page.Settings -> {
                                    LauncherSettings(values, hidden, apps, catalog, widgets, { access = true }, ::setHidden)
                                }

                                Page.Widgets -> {
                                    Widgets(values, media(MusicPage.Widgets), widgets, page == Page.Widgets)
                                }

                                Page.Search -> {
                                    Search(page == Page.Search, apps, catalog, values, launch, searchMenu, index, suggestions.value)
                                }

                                Page.Drawer -> {
                                    Drawer(sections, catalog, alphabet, launch, menu)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun launcherInsets(): WindowInsets {
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val gestures = WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom)
    return bars.union(gestures)
}

@Composable
internal fun Modifier.launcherPadding(
    sides: WindowInsetsSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical,
): Modifier = windowInsetsPadding(launcherInsets().only(sides))
