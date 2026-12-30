package io.github.vimlinuz.kyro

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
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
    val options = page.read(values)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = if (start == 0) 0 else start + 1)
    Row(Modifier.selectableGroup().padding(horizontal = pageInset), verticalAlignment = Alignment.CenterVertically) {
        MusicPage.entries.forEach { tab ->
            Text(
                tab.label,
                Modifier
                    .weight(1f)
                    .selectable(page == tab, role = Role.Tab) {
                        page = tab
                        list.requestScrollToItem(0)
                    }.heightIn(min = touchTarget)
                    .padding(vertical = 12.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = if (page == tab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(horizontal = pageInset, vertical = 12.dp)) {
        item {
            ChoiceSheet("Layout", options.preset?.name ?: "Custom", MusicPreset.Compact.name, MusicPreset.entries.map { it.name }) {
                val target = page
                scope.launch { context.saveOptions { prefs -> target.applyPreset(prefs, MusicPreset.valueOf(it)) } }
            }
        }
        items(page.settings, key = { it.title }, contentType = { it.javaClass }) { setting ->
            when (setting) {
                is Pick -> OptionPicker(setting, values)
                is Toggle -> SettingToggle(setting, values)
                else -> error("Unsupported music setting")
            }
        }
        item { OptionPicker(pauseTimeout, values) }
        item {
            TextButton({
                val target = page
                scope.launch { context.saveOptions(target::reset) }
            }) { Text("Reset ${page.label} music settings") }
        }
    }
}
