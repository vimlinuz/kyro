package io.github.vimlinuz.kyro

import android.graphics.Bitmap
import android.media.session.MediaSession
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.get
import androidx.core.graphics.scale
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val artworkColor = booleanPreferencesKey("artworkColor")

internal class Players(
    val current: Media?,
    val sessions: List<Media>,
    val expired: Boolean,
    val automatic: Boolean,
    val loading: Boolean,
    val select: (Media?) -> Unit,
)

@Composable
internal fun rememberPlayers(
    snapshot: List<Media>?,
    timeout: String,
    selection: androidx.compose.runtime.MutableState<MediaSession.Token?>,
): Players {
    val sessions = snapshot.orEmpty()
    var chosen by selection
    val manual = sessions.firstOrNull { it.controller.sessionToken == chosen }
    LaunchedEffect(manual == null, chosen, sessions.isEmpty()) { if (manual == null && sessions.isNotEmpty()) chosen = null }
    val current = manual ?: sessions.firstOrNull { it.playing } ?: sessions.firstOrNull()
    val token = current?.controller?.sessionToken
    var expired by remember(token, current?.playing, timeout) { mutableStateOf(false) }
    LaunchedEffect(token, current?.playing, timeout) {
        val minutes = timeout.toLongOrNull() ?: return@LaunchedEffect
        if (current != null && !current.playing) {
            delay(minutes.coerceIn(1, 60) * 60000)
            expired = true
        }
    }
    LaunchedEffect(expired, sessions) {
        if (expired && sessions.any { it.playing }) chosen = null
    }
    return Players(current, sessions, expired, automatic = manual == null, loading = snapshot == null) {
        chosen = it?.controller?.sessionToken
    }
}

@Composable
internal fun coverTint(cover: Bitmap?): Color {
    val fallback = MaterialTheme.colorScheme.primary
    if (cover == null) return fallback
    return produceState(fallback, cover, fallback) {
        value =
            withContext(Dispatchers.Default) {
                runCatching {
                    val sample = cover.scale(8, 8)
                    val pixels =
                        if (sample.config ==
                            Bitmap.Config.HARDWARE
                        ) {
                            requireNotNull(sample.copy(Bitmap.Config.ARGB_8888, false))
                        } else {
                            sample
                        }
                    val hsv = FloatArray(3)
                    var best = 0.12f
                    var tint = fallback
                    for (i in 0 until 64) {
                        val color = pixels[i % 8, i / 8]
                        android.graphics.Color.colorToHSV(color, hsv)
                        val score = hsv[1] * hsv[2]
                        if (score > best && android.graphics.Color.alpha(color) > 180) {
                            best = score
                            hsv[1] = minOf(hsv[1], 0.38f)
                            hsv[2] = if (fallback.luminance() < 0.5f) 0.24f else 1f
                            tint = Color(android.graphics.Color.HSVToColor(hsv))
                        }
                    }
                    tint
                }.getOrDefault(fallback)
            }
    }.value
}
