package io.github.vimlinuz.kyro

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

internal val pauseTimeout =
    Pick("pauseTimeout", "Hide after pause (both pages)", "Never", listOf("Never", "1", "5", "15", "30", "60"), "timeout")

@Composable
internal fun MusicSettings(
    values: Preferences,
    start: Int,
) {
    val context = LocalContext.current
    val scope = LocalLifecycleOwner.current.lifecycleScope
    var page by rememberSaveable { mutableStateOf(MusicPage.Home) }
    val pinned = LocalWindowInfo.current.containerSize.height > with(LocalDensity.current) { 540.dp.roundToPx() }
    val homeList = rememberLazyListState(initialFirstVisibleItemIndex = if (start == 0) 0 else start + if (pinned) 1 else 2)
    val widgetsList = rememberLazyListState()
    Row(Modifier.selectableGroup().padding(horizontal = pageInset), verticalAlignment = Alignment.CenterVertically) {
        MusicPage.entries.forEach { tab ->
            val labelColor by animateColorAsState(
                if (page == tab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                kyroSpring(),
                label = "Music tab color",
            )
            Text(
                tab.label,
                Modifier
                    .weight(1f)
                    .selectable(page == tab, role = Role.Tab) {
                        page = tab
                        (if (tab == MusicPage.Home) homeList else widgetsList).requestScrollToItem(0)
                    }.heightIn(min = touchTarget)
                    .padding(vertical = 12.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = labelColor,
            )
        }
    }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val sign = if (targetState == MusicPage.Widgets) direction else -direction
            (slideInHorizontally(kyroSpring()) { sign * it / 8 } + fadeIn(kyroSpring())) togetherWith
                (slideOutHorizontally(kyroSpring()) { -sign * it / 8 } + fadeOut(kyroSpring()))
        },
        label = "Music settings page",
    ) { current ->
        val options = current.read(values)
        val list = if (current == MusicPage.Home) homeList else widgetsList
        Column(Modifier.fillMaxSize()) {
            if (pinned) MusicPreview(options)
            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(horizontal = pageInset, vertical = 12.dp)) {
                if (!pinned) item("preview") { MusicPreview(options) }
                item {
                    ChoiceSheet("Layout", options.preset?.name ?: "Custom", MusicPreset.Compact.name, MusicPreset.entries.map { it.name }) {
                        val target = current
                        scope.launch { context.saveOptions { prefs -> target.applyPreset(prefs, MusicPreset.valueOf(it)) } }
                    }
                }
                items(current.settings, key = { it.title }, contentType = { it.javaClass }) { setting ->
                    if (setting == current.tap) {
                        Text(
                            "Artwork and song text",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 20.dp),
                        )
                    }
                    when (setting) {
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
                            SettingToggle(setting, values)
                        }

                        else -> {
                            error("Unsupported music setting")
                        }
                    }
                }
                item { OptionPicker(pauseTimeout, values) }
                item {
                    TextButton({
                        val target = current
                        scope.launch { context.saveOptions(target::reset) }
                    }) { Text("Reset ${current.label} music settings") }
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
                            if (options.bar) SeekTrack(Modifier.padding(horizontal = 4.dp, vertical = 23.dp), { 84f / 225 }) { 3f }
                            if (options.times) {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = if (options.bar) 36.dp else 0.dp),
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
