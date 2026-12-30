package io.github.vimlinuz.kyro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun ResetSetting(
    title: String,
    reset: () -> Unit,
) {
    IconButton(reset) {
        Icon(painterResource(R.drawable.settings_reset), "Reset $title", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun SettingToggle(
    setting: Toggle,
    values: Preferences,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val checked = values[setting.key] ?: setting.default
    ToggleRow(setting.title, checked, { enabled ->
        scope.launch { context.saveOptions { it[setting.key] = enabled } }
    }) {
        if (checked != setting.default) {
            ResetSetting(setting.title) {
                scope.launch { context.saveOptions { it.remove(setting.key) } }
            }
        } else {
            Spacer(Modifier.width(touchTarget))
        }
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    actions: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange).heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Switch(checked, onCheckedChange = null)
            Text(
                title,
                Modifier.weight(1f).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        actions()
    }
}

private fun Pick.display(value: String) =
    when {
        key == "pauseTimeout" && value != "Never" -> "$value min"
        key == "spacing" && value != "Auto" -> "$value dp"
        else -> value
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OptionPicker(
    setting: Pick,
    values: Preferences,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val key = stringPreferencesKey(setting.key)
    val imported = values.choice(setting.key + "Version", "").isNotEmpty()
    ChoiceSheet(
        setting.title,
        values.choice(setting.key, setting.default),
        setting.default,
        if (imported) setting.options + "Imported" else setting.options,
        setting::display,
    ) { value ->
        scope.launch { context.saveOptions { if (value == setting.default) it.remove(key) else it[key] = value } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChoiceSheet(
    title: String,
    current: String,
    default: String,
    options: List<String>,
    display: (String) -> String = { it },
    onSelect: (String) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }

    fun select(value: String) {
        open = false
        onSelect(value)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .clickable { open = true }
                .heightIn(min = 64.dp)
                .padding(vertical = 12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                display(current),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (current != default) ResetSetting(title) { select(default) }
    }
    if (open) {
        ModalBottomSheet(
            onDismissRequest = { open = false },
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Text(title, Modifier.padding(horizontal = 24.dp, vertical = 12.dp), style = MaterialTheme.typography.titleLarge)
                options.forEach { value ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(current == value, role = Role.RadioButton, onClick = { select(value) })
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(display(value), Modifier.weight(1f))
                        RadioButton(selected = current == value, onClick = null)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingSlider(
    setting: Scale,
    values: Preferences,
    preview: (Int?) -> Unit,
) {
    val context = LocalContext.current
    val scope = LocalLifecycleOwner.current.lifecycleScope
    val key = stringPreferencesKey(setting.key)
    val value = (values[key]?.toIntOrNull() ?: setting.default).coerceIn(setting.range)
    var drag by remember(setting) { mutableStateOf<Int?>(null) }

    val slider = rememberSliderState(value.toFloat(), 0, setting.range.first.toFloat()..setting.range.last.toFloat())
    // The initial value only seeds the state. Keep fractional motion until the user releases.
    SideEffect { if (drag == null) slider.value = value.toFloat() }

    fun save(number: Int) {
        drag = null
        slider.value = number.toFloat()
        preview(number)
        scope.launch {
            context.saveOptions { if (number == setting.default) it.remove(key) else it[key] = number.toString() }
            if (drag == null) preview(null)
        }
    }
    Column(Modifier.padding(top = 4.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = touchTarget), verticalAlignment = Alignment.CenterVertically) {
            Text(setting.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text("$value ${setting.unit}", style = MaterialTheme.typography.labelLarge, fontFamily = mono)
            if (value != setting.default) ResetSetting(setting.title) { save(setting.default) } else Spacer(Modifier.width(touchTarget))
        }
        Slider(
            state = slider,
            onValueChange = { position ->
                slider.value = position
                val number = position.roundToInt().coerceIn(setting.range)
                if (drag != number) {
                    drag = number
                    preview(number)
                }
            },
            onValueChangeFinished = { drag?.let { save(it) } },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = setting.title },
        )
    }
}
