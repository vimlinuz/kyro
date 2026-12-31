package io.github.vimlinuz.kyro

import android.os.Build
import androidx.compose.animation.core.spring
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey

internal val pageInset = 24.dp
internal val touchTarget = 48.dp

internal fun <T> kyroSpring(
    stiffness: Float = 900f,
    visibilityThreshold: T? = null,
) = spring(dampingRatio = 1f, stiffness = stiffness, visibilityThreshold = visibilityThreshold)

internal val accent = booleanPreferencesKey("accent")
internal val immersive = booleanPreferencesKey("immersive")
internal val LocalDimPreview = staticCompositionLocalOf<MutableState<Int?>> { error("Missing wallpaper preview") }
internal val LocalWallpaperScheme = staticCompositionLocalOf { darkColorScheme() }
internal val status = booleanPreferencesKey("status")
internal val adaptive = booleanPreferencesKey("adaptive")
internal val hapticFeedback = Toggle(booleanPreferencesKey("haptics"), "Haptic feedback", false)
internal val Preferences.hapticsEnabled get() = this[hapticFeedback.key] ?: hapticFeedback.default
internal val LocalOptions = androidx.compose.runtime.compositionLocalOf { emptyPreferences() }

internal fun Preferences.choice(
    key: String,
    fallback: String,
) = this[stringPreferencesKey(key)] ?: fallback

internal fun Preferences.action(gesture: Gesture) =
    Action.entries.firstOrNull { it.name == choice(gesture.name, gesture.default.name) } ?: gesture.default

@Composable
internal fun Preferences.font(key: String) =
    when (choice(key, if (key == "clockFont") "Mono" else "System")) {
        "Imported" -> if (key == "clockFont") LocalClockFont.current else LocalAppFont.current
        "Serif" -> FontFamily.Serif
        "Mono" -> mono
        else -> FontFamily.SansSerif
    }

@Composable
internal fun MainActivity.Appearance(
    values: Preferences,
    page: Page,
    content: @Composable (Float) -> Unit,
) {
    val visible = values[status] != false
    val fullscreen = page == Page.Home && values[immersive] == true
    val background = wallpaperColor()
    val dimPreview = remember { mutableStateOf<Int?>(null) }
    val dim = (dimPreview.value ?: values.choice("dim", "64").toIntOrNull() ?: 64).coerceIn(0, 100) / 100f
    val dark = background != null && darkInk(background, dim)
    val darkBarIcons = dark && page != Page.Settings
    LaunchedEffect(visible, fullscreen, darkBarIcons) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = darkBarIcons
        bars.isAppearanceLightNavigationBars = darkBarIcons
        if (fullscreen) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            bars.show(WindowInsetsCompat.Type.navigationBars())
            if (visible) bars.show(WindowInsetsCompat.Type.statusBars()) else bars.hide(WindowInsetsCompat.Type.statusBars())
        }
    }
    val dynamic = values[accent] == true
    val scheme =
        remember(dynamic) {
            val white = Color(0xFFF2F4F7)
            val primary = if (dynamic && Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(this).primary else white
            darkColorScheme(
                background = Color.Black,
                surface = Color.Black,
                onSurface = white,
                surfaceTint = Color.Transparent,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0C0D0F),
                surfaceContainer = Color(0xFF131518),
                surfaceContainerHigh = Color(0xFF1B1D20),
                surfaceContainerHighest = Color(0xFF26292E),
                primaryContainer = Color(0xFF343940),
                onPrimaryContainer = white,
                secondaryContainer = Color(0xFF343940),
                onSecondaryContainer = white,
                onSecondary = Color.Black,
                outline = Color(0xFF858C95),
                outlineVariant = Color(0xFF343940),
                onBackground = white,
                onSurfaceVariant = Color(0xFFA7AEB7),
                primary = primary,
                onPrimary = Color.Black,
                secondary = primary,
                surfaceVariant = Color(0xFF343940),
            )
        }
    val wallpaperScheme =
        remember(dark, dynamic, scheme) {
            if (!dark) {
                scheme
            } else {
                val whiteSurface = Color(0xFFF2F4F7)
                val ink = Color(0xFF090B0F)
                val primary = if (dynamic && Build.VERSION.SDK_INT >= 31) dynamicLightColorScheme(this).primary else ink
                lightColorScheme(
                    primary = primary,
                    secondary = primary,
                    onBackground = ink,
                    onSurface = ink,
                    onSurfaceVariant = Color(0xFF242831),
                    surfaceTint = Color.Transparent,
                    surfaceContainer = whiteSurface,
                    surfaceContainerHigh = whiteSurface,
                    surfaceVariant = whiteSurface,
                )
            }
        }
    val clock = importedFont(values, "clockFont")
    val apps = importedFont(values, "font")
    CompositionLocalProvider(LocalOptions provides values, LocalClockFont provides clock, LocalAppFont provides apps) {
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(
                LocalContentColor provides scheme.onBackground,
                LocalWallpaperScheme provides wallpaperScheme,
                LocalDimPreview provides dimPreview,
            ) {
                content(dim)
            }
        }
    }
}

@Composable
internal fun WallpaperContent(
    settings: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = if (settings) MaterialTheme.colorScheme else LocalWallpaperScheme.current
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
    }
}
