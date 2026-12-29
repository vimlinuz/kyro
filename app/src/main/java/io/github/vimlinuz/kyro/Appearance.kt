package io.github.vimlinuz.kyro

import android.os.Build
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey

internal val accent = booleanPreferencesKey("accent")
internal val status = booleanPreferencesKey("status")
internal val adaptive = booleanPreferencesKey("adaptive")
internal val quickRecents = booleanPreferencesKey("quickRecents")
internal val vibrate = booleanPreferencesKey("haptics")
internal val LocalOptions = staticCompositionLocalOf { emptyPreferences() }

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
    content: @Composable () -> Unit,
) {
    val visible = values[status] != false
    LaunchedEffect(visible) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        if (visible) bars.show(WindowInsetsCompat.Type.statusBars()) else bars.hide(WindowInsetsCompat.Type.statusBars())
    }
    val dynamic = values[accent] == true
    val scheme =
        remember(dynamic) {
            val white = Color(0xFFF2F4F7)
            val primary = if (dynamic && Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(this).primary else white
            darkColorScheme(
                onBackground = white,
                onSurfaceVariant = Color(0xFFA7AEB7),
                primary = primary,
                onPrimary = Color.Black,
                secondary = primary,
                surfaceVariant = Color(0xFF343940),
            )
        }
    val clock = importedFont(values, "clockFont")
    val apps = importedFont(values, "font")
    CompositionLocalProvider(LocalOptions provides values, LocalClockFont provides clock, LocalAppFont provides apps) {
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
