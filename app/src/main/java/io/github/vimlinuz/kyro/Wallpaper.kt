package io.github.vimlinuz.kyro

import android.app.WallpaperManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Compare black and white contrast after applying the user's wallpaper dimming.
internal fun darkInk(
    background: Color,
    dim: Float,
): Boolean =
    Color.Black
        .copy(alpha = dim)
        .compositeOver(background)
        .luminance() > 0.179f

@Composable
internal fun wallpaperColor(): Color? {
    if (Build.VERSION.SDK_INT < 27) return null
    val context = LocalContext.current
    var color by remember { mutableStateOf<Color?>(null) }
    LifecycleStartEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val scope = MainScope()
        val system = WallpaperManager.FLAG_SYSTEM
        var changed = false
        val listener =
            WallpaperManager.OnColorsChangedListener { colors, which ->
                if (which and system != 0) {
                    changed = true
                    color = colors?.primaryColor?.toArgb()?.let { Color(it) }
                }
            }
        val registered = runCatching { manager.addOnColorsChangedListener(listener, android.os.Handler(context.mainLooper)) }.isSuccess
        scope.launch {
            val initial =
                withContext(Dispatchers.IO) {
                    runCatching { manager.getWallpaperColors(system)?.primaryColor?.toArgb() }.getOrNull()
                }
            if (!changed) color = initial?.let { Color(it) }
        }
        onStopOrDispose {
            scope.cancel()
            if (registered) manager.removeOnColorsChangedListener(listener)
        }
    }
    return color
}
