package io.github.vimlinuz.kyro

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private var page by mutableStateOf(Page.Home)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        page = Page.Home
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val catalog = AppCatalog(applicationContext)
        val contents = catalog.apps.stateIn(lifecycleScope, SharingStarted.Eagerly, emptyList())
        setContent {
            MaterialTheme(
                colorScheme =
                    darkColorScheme(
                        onBackground = Color(0xFFF2F4F7),
                        onSurfaceVariant = Color(0xFF9198A1),
                        primary = Color(0xFFF2F4F7),
                    ),
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.64f)).safeDrawingPadding()) {
                    val apps by contents.collectAsStateWithLifecycle()
                    val values by preferences.data.collectAsStateWithLifecycle(emptyPreferences())
                    BackHandler(page != Page.Home) { page = Page.Home }
                    val launch: (App) -> Unit = { if (catalog.launch(it)) page = Page.Home }
                    Crossfade(page, animationSpec = tween(220), label = "Launcher page") { screen ->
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
                                        }.pointerInput(Unit) { detectTapGestures(onLongPress = { page = Page.Settings }) }
                                        .pointerInput(Unit) {
                                            var delta = Offset.Zero
                                            detectDragGestures(onDragStart = { delta = Offset.Zero }, onDragEnd = {
                                                if (-delta.y > maxOf(48.dp.toPx(), abs(delta.x))) page = Page.Drawer
                                                if (-delta.x > maxOf(48.dp.toPx(), abs(delta.y))) page = Page.Search
                                                if (delta.x > maxOf(48.dp.toPx(), abs(delta.y))) page = Page.Widgets
                                            }) { change, amount ->
                                                change.consume()
                                                delta += amount
                                            }
                                        },
                                ) { Home(values[twentyFour] ?: true) }
                            }

                            Page.Settings -> {
                                LauncherSettings(values)
                            }

                            Page.Widgets -> {
                                Widgets(values)
                            }

                            Page.Search -> {
                                Search(apps, catalog, launch)
                            }

                            Page.Drawer -> {
                                Drawer(apps, catalog, launch)
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class Page { Home, Drawer, Search, Widgets, Settings }
