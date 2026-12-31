package io.github.vimlinuz.kyro

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey

@Composable
internal fun SettingsDetail(
    section: Section,
    settings: List<Setting>,
    start: Int,
    values: Preferences,
    apps: List<App>,
    catalog: AppCatalog,
    widgets: WidgetController,
    widgetTab: Boolean = false,
) {
    val chargeStyle = values.choice(chargingAnimation.key, chargingAnimation.default)
    val allowPreview = motionEnabled()
    var playChargingPreview by remember(chargeStyle, allowPreview) { mutableStateOf(false) }
    var draft by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val dim = LocalDimPreview.current
    DisposableEffect(Unit) { onDispose { dim.value = null } }
    val preview =
        remember(values, draft) {
            draft?.let { (key, number) -> values.toMutablePreferences().apply { this[stringPreferencesKey(key)] = number.toString() } }
                ?: values
        }
    CompositionLocalProvider(LocalOptions provides preview) {
        when (section) {
            Section.Home -> {
                WallpaperContent {
                    Box(Modifier.fillMaxWidth().height(176.dp)) {
                        if (allowPreview && chargeStyle != chargingAnimation.default &&
                            (playChargingPreview || draft?.first == chargingSize.key)
                        ) {
                            LaunchedEffect(chargeStyle) {
                                kotlinx.coroutines.delay(4800)
                                playChargingPreview = false
                            }
                            ChargingAnimation(chargeStyle, 72, Modifier.align(Alignment.BottomCenter))
                        } else {
                            HomePreview(preview)
                        }
                    }
                }
            }

            Section.Clock -> {
                ClockPreview(preview, widgetTab)
            }

            Section.Drawer -> {
                Column { apps.take(2).forEach { AppRow(it, catalog, {}, null) } }
            }

            Section.Widgets -> {
                WidgetPreview(preview)
            }

            else -> {}
        }
    }
    val overview =
        remember(settings, section, widgetTab, values) {
            if (section == Section.Clock) {
                clockOverview(widgetTab, values.linkedClock)
            } else {
                settings.filter { it.prerequisite(values) == null }
            }
        }
    val target = settings.getOrNull(start)
    val prerequisite = target?.prerequisite(values)
    val rows = rememberSettingRows(overview, prerequisite ?: target)
    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black).launcherPadding(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
        state = rows.list,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
    ) {
        settingItems(rows) { setting ->
            when (setting) {
                is SettingGroup -> {
                    GroupHeader(setting, rows)
                }

                is Pick -> {
                    OptionPicker(setting, values)
                    if (setting == chargingAnimation && chargeStyle != chargingAnimation.default) {
                        TextButton({ playChargingPreview = true }, enabled = !playChargingPreview && allowPreview) {
                            Text("Preview charging animation")
                        }
                    }
                }

                is Toggle -> {
                    SettingToggle(setting, values)
                }

                is Scale -> {
                    if (setting == railHeight) {
                        Text(
                            "A shorter rail lets you reach more letters with a smaller swipe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SettingSlider(setting, preview) { number ->
                        if (number != null || draft?.first == setting.key) {
                            draft = number?.let { setting.key to it }
                            dim.value = number?.takeIf { setting.key == "dim" }
                        }
                    }
                }

                is FontImport -> {
                    ImportFont(setting.key)
                }

                is DateEditor -> {
                    CustomDate(values, setting.key)
                }

                AddWidget -> {
                    var picker by rememberSaveable { mutableStateOf(false) }
                    TextButton({ picker = true }, enabled = values[widgetsPaused] != true) { Text("Add widget") }
                    if (picker) WidgetPicker(widgets) { picker = false }
                }
            }
            if (setting == prerequisite) {
                Text(
                    "Turn on ${setting.title} to change ${target.title}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (section == Section.Notifications) {
            item {
                val context = LocalContext.current
                Text("Counts show active notifications eligible for badges. They may differ from unread messages.")
                Text("Long-press an app and expand Notifications to read alerts. Kyro never saves notification text.")
                TextButton({ context.openExternal(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                    Text("Manage notification access")
                }
            }
        }
        val note =
            when (section) {
                Section.Gestures -> {
                    "If you change long press, tap an empty spot on Home for settings."
                }

                Section.Clock -> {
                    if (widgetTab &&
                        values.linkedClock
                    ) {
                        "Clock style and formats follow Home. Turn off sharing to restore your Widgets choices."
                    } else {
                        null
                    }
                }

                Section.Widgets -> {
                    "Opacity requires a separate widget background."
                }

                else -> {
                    null
                }
            }
        if (note != null) {
            item {
                Text(
                    note,
                    Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WidgetPreview(values: Preferences) {
    val radius = (values.choice("widgetRadius", "0").toIntOrNull() ?: 0).dp
    val alpha = (values.choice("widgetOpacity", "100").toIntOrNull() ?: 100).coerceIn(0, 100) / 100f
    val gap = (values.choice("widgetGap", "16").toIntOrNull() ?: 16).dp
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
        listOf(R.drawable.settings_music, R.drawable.settings_widgets).forEach { icon ->
            Box(
                Modifier
                    .weight(1f)
                    .height(72.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha), RoundedCornerShape(radius)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), null)
            }
        }
    }
}

@Composable
private fun ClockPreview(
    values: Preferences,
    widgets: Boolean,
) {
    val clock = values[if (widgets) widgetClock else homeClock] != false
    val date = values[if (widgets) widgetDate else homeDate] != false
    val alarm = if (widgets) values[showAlarm] != false else values[homeAlarm] == true
    val use24 = if (widgets) values.widgetUses24Hours() else values[twentyFour] != false
    val alignment =
        when (values.clockAlignment(widgets)) {
            "Start" -> Alignment.Start
            "End" -> Alignment.End
            else -> Alignment.CenterHorizontally
        }
    Column(
        Modifier.fillMaxWidth().height(176.dp).padding(horizontal = pageInset),
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.Center,
    ) {
        if (!clock && !date && !alarm) {
            Text("Clock and date hidden", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Clock((values.clockSize(widgets) / 200f).coerceAtLeast(0.125f), use24, widgets, preview = true)
            if (alarm) {
                Text(
                    if (use24) "Example alarm    Mon · 07:30" else "Example alarm    Mon · 07:30 AM",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
