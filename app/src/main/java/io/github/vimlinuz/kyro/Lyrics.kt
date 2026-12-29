package io.github.vimlinuz.kyro

import android.media.MediaMetadata
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

internal data class Cue(
    val time: Long,
    val text: String,
)

private val timestamp = Regex("""\[(\d{1,4}):([0-5]\d)(?:[.:](\d{1,3}))?]""")
private val timingOffset = Regex("""\[offset:([+-]?\d{1,8})]""", RegexOption.IGNORE_CASE)

internal fun parseLyrics(raw: String): List<Cue> {
    val offset =
        timingOffset
            .find(raw)
            ?.groupValues
            ?.get(1)
            ?.toLong() ?: 0
    val cues = mutableListOf<Cue>()
    for (line in raw.lineSequence()) {
        val stamps = timestamp.findAll(line).take(32).toList()
        val last = stamps.lastOrNull() ?: continue
        val words = line.substring(last.range.last + 1).trim().take(500)
        for (stamp in stamps) {
            val (minutes, seconds, fraction) = stamp.destructured
            val time = minutes.toLong() * 60000 + seconds.toLong() * 1000 + fraction.padEnd(3, '0').toLong()
            cues.add(Cue((time - offset).coerceAtLeast(0), words))
            if (cues.size > 5000) return emptyList()
        }
    }
    return cues.sortedBy { it.time }
}

internal fun List<Cue>.lineAt(position: Long): String {
    val index = binarySearchBy(position) { it.time }
    return getOrNull(if (index >= 0) index else -index - 2)?.text.orEmpty()
}

@Composable
internal fun Lyrics(media: Media) {
    val metadata = media.metadata ?: return
    val title = metadata.description.title ?: return
    val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: metadata.description.subtitle
    val track = listOf(media.controller.packageName, metadata.description.mediaId, title, artist).joinToString("\u0000")
    val context = LocalContext.current
    val file = remember(track) { File(context.noBackupFilesDir, "lyrics-" + UUID.nameUUIDFromBytes(track.toByteArray())) }
    key(track) {
        var cues by remember { mutableStateOf(emptyList<Cue>()) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(file) {
            cues = withContext(Dispatchers.IO) { runCatching { parseLyrics(file.readText()) }.getOrDefault(emptyList()) }
        }
        val picker =
            rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    scope.launch {
                        val result =
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val bytes = ByteArray(256 * 1024 + 1)
                                    var count = 0
                                    requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                                        while (count < bytes.size) {
                                            val n = input.read(bytes, count, bytes.size - count)
                                            if (n <= 0) break
                                            count += n
                                        }
                                    }
                                    require(count < bytes.size)
                                    val raw = String(bytes, 0, count, Charsets.UTF_8)
                                    val parsed = parseLyrics(raw)
                                    require(parsed.isNotEmpty())
                                    file.writeText(raw)
                                    parsed
                                }.getOrNull()
                            }
                        if (result != null) {
                            cues = result
                        } else {
                            Toast.makeText(context, "Choose a timed LRC file up to 256 KB", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        if (cues.isEmpty()) {
            TextButton({ picker.launch(arrayOf("*/*")) }) { Text("Import lyrics (.lrc)") }
        } else {
            val tick = playbackTime(media, true, Long.MAX_VALUE)
            val line by remember(cues, tick) { derivedStateOf { cues.lineAt(tick.value) } }
            Crossfade(line, label = "Current line") {
                Text(it, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, minLines = 2)
            }
            TextButton({
                scope.launch {
                    if (withContext(Dispatchers.IO) { file.delete() || !file.exists() }) cues = emptyList()
                }
            }) { Text("Remove lyrics") }
        }
    }
}
