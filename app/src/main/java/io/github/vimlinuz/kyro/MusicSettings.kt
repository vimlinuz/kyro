package io.github.vimlinuz.kyro

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

internal val pauseTimeout =
    Pick("pauseTimeout", "Hide after pause (both pages)", "Never", listOf("Never", "1", "5", "15", "30", "60"), "timeout")

internal fun MusicPage.overview(
    options: MusicOptions,
    linked: Boolean,
): List<Setting> =
    buildList {
        add(enabled)
        if (this@overview == MusicPage.Widgets) add(linkMusic)
        if (!linked) {
            add(SettingGroup("Appearance", "Artwork, text, colors and single row", listOf(inline, image, title, artist, tint)))
            add(SettingGroup("Playback controls", "Buttons, seek bar and timestamps", listOf(play, skip, bar, times)))
            add(SettingGroup("Gestures", "Tap, hold or swipe artwork and song text", gestures))
            val controls = if (options.visual.enabled) visual.settings else listOf(visual.style)
            add(SettingGroup("Visualizer", options.visual.style.name, controls))
        }
        add(SettingGroup("Auto-hide", "When paused or no player is active", listOf(hide, pauseTimeout)))
    }

@Composable
internal fun MusicSettings(
    values: Preferences,
    start: Int,
    startOnWidgets: Boolean,
) {
    val context = LocalContext.current
    val scope = LocalLifecycleOwner.current.lifecycleScope
    val pinned = LocalWindowInfo.current.containerSize.height > with(LocalDensity.current) { 540.dp.roundToPx() }
    ComponentTabs(startOnWidgets) { widgets ->
        val current = if (widgets) MusicPage.Widgets else MusicPage.Home
        var preview by remember(current) { mutableStateOf<Preferences?>(null) }
        val shown = preview ?: values
        val options = current.read(shown)
        val linked = widgets && values[linkMusic.key] == true
        val overview = remember(current, options.visual.style, linked) { current.overview(options, linked) }
        val match = if (widgets == startOnWidgets) (current.settings + pauseTimeout).getOrNull(start) else null
        val target =
            when {
                linked && match !in current.visibility && match != pauseTimeout -> linkMusic
                !options.visual.enabled && match in current.visual.settings -> current.visual.style
                else -> match
            }
        val rows = rememberSettingRows(overview, target, if (pinned) 0 else 1)
        Column(Modifier.fillMaxSize()) {
            if (pinned) {
                // Keep the list still when controls change height. Allow oversized previews to scroll.
                Box(Modifier.fillMaxWidth().height(208.dp).verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                    MusicPreview(options)
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                state = rows.list,
                contentPadding = PaddingValues(horizontal = pageInset, vertical = 12.dp),
            ) {
                if (!pinned) item("preview") { MusicPreview(options) }
                settingItems(rows) { setting ->
                    when (setting) {
                        is SettingGroup -> {
                            GroupHeader(setting, rows)
                        }

                        is Scale -> {
                            SettingSlider(setting, shown) { number ->
                                preview =
                                    number?.let {
                                        values.toMutablePreferences().apply { this[stringPreferencesKey(setting.key)] = it.toString() }
                                    }
                            }
                        }

                        is Pick -> {
                            if (setting in current.gestures) {
                                val selected = current.action(setting, values).label
                                ChoiceSheet(setting.title, selected, setting.default, setting.options) { action ->
                                    scope.launch {
                                        context.saveOptions { it[stringPreferencesKey(setting.key)] = action }
                                    }
                                }
                            } else {
                                OptionPicker(setting, values)
                            }
                        }

                        is Toggle -> {
                            if (setting == current.visual.reactive) AudioMode(setting, values) else SettingToggle(setting, values)
                        }

                        else -> {
                            error("Unsupported music setting")
                        }
                    }
                    if (!linked && setting == (if (widgets) linkMusic else current.enabled)) {
                        ChoiceSheet(
                            "Layout",
                            options.preset?.name ?: "Custom",
                            MusicPreset.Compact.name,
                            MusicPreset.entries.map { it.name },
                        ) {
                            val target = current
                            scope.launch { context.saveOptions { prefs -> target.applyPreset(prefs, MusicPreset.valueOf(it)) } }
                        }
                    }
                    if (linked && setting == linkMusic) {
                        Text(
                            "Layout, visualizer, colors and gestures follow Home. Turn off sharing to restore your Widgets choices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!linked) {
                    item("resetMusic") {
                        TextButton({
                            val target = current
                            scope.launch { context.saveOptions(target::reset) }
                        }, modifier = Modifier.animateItem(placementSpec = kyroSpring())) { Text("Reset ${current.label} music settings") }
                    }
                }
            }
        }
    }
}

// A fixed sample keeps the preview available without notification access or a playback timer.
@Composable
private fun MusicPreview(options: MusicOptions) {
    val accent = Color(0xFFB8D8F8)
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!options.visible) {
            Text(if (options.enabled) "Choose something to display" else "Music widget hidden", color = colors.onSurfaceVariant)
            return@Column
        }
        MaterialTheme(colorScheme = if (options.tint) colors.copy(primary = accent) else colors) {
            Column(
                Modifier.widthIn(max = if (options.inline) 360.dp else 280.dp).clearAndSetSemantics {
                    contentDescription = "Music preview, ${options.preset?.name ?: "custom layout"}"
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MusicLayout(
                    options,
                    "Night Train",
                    "Mira Vale",
                    null,
                    Modifier,
                    active = true,
                    accent = accent,
                    image = {
                        if (options.image == "App icon") {
                            Icon(painterResource(R.drawable.settings_music), null, Modifier.size(touchTarget).padding(8.dp))
                        } else {
                            Box(Modifier.size(touchTarget).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.note), null, tint = Color.Black)
                            }
                        }
                    },
                    progress = {
                        Box(Modifier.width(240.dp).padding(top = 4.dp)) {
                            if (options.seek) SeekTrack(Modifier.padding(horizontal = 4.dp, vertical = 23.dp), { 84f / 225 }) { 3f }
                            if (options.times) {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = if (options.seek) 36.dp else 0.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Timestamp(84000)
                                    Timestamp(225000)
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AudioMode(
    setting: Toggle,
    values: Preferences,
) {
    val context = LocalContext.current
    val scope = LocalLifecycleOwner.current.lifecycleScope
    var granted by remember { mutableStateOf(context.canVisualize()) }
    var denied by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = context.canVisualize()
    }

    fun save(enabled: Boolean) {
        scope.launch { context.saveOptions { it[setting.key] = enabled } }
    }
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            granted = allowed
            denied = !allowed
            save(allowed)
        }
    ToggleRow(setting.title, values[setting.key] == true && granted, { enabled ->
        if (enabled && !context.canVisualize()) {
            request.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            denied = false
            save(enabled)
        }
    }) {}
    Text(
        if (denied || (!granted && values[setting.key] == true)) {
            "Using simulated motion. Allow microphone access in Android app settings to use audio-reactive mode."
        } else {
            "Android requires microphone permission to visualize device audio, including sounds from other apps. Kyro saves no audio. Preview and unsupported devices use simulated motion."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
