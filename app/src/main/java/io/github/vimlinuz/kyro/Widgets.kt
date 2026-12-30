package io.github.vimlinuz.kyro

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.LifecycleStartEffect

internal const val FOLLOW_HOME = "Follow Home"

internal fun Preferences.widgetUses24Hours() =
    when (choice("widgetTime", FOLLOW_HOME)) {
        "24-hour" -> true
        "12-hour" -> false
        else -> this[twentyFour] != false
    }

internal fun Preferences.widgetDatePattern() =
    choice("widgetDateFormat", FOLLOW_HOME).takeUnless { it == FOLLOW_HOME } ?: choice("date", "EEEE · dd MMM")

@Composable
internal fun WidgetClock(
    values: Preferences,
    preview: Boolean = false,
) {
    if (values[widgetClock] == false && (values[widgetDate] == false || values.widgetDatePattern() == "Hidden")) return
    val alignment =
        when (values.choice("widgetAlignment", "Center")) {
            "Start" -> Alignment.Start
            "End" -> Alignment.End
            else -> Alignment.CenterHorizontally
        }
    val size = (values.choice("widgetClockSize", "44").toIntOrNull() ?: 44).coerceIn(24, 80)
    Column(
        Modifier.fillMaxWidth().then(if (preview) Modifier.padding(horizontal = pageInset) else Modifier),
        horizontalAlignment = alignment,
    ) {
        Clock(size / (if (preview) 160f else 80f), values.widgetUses24Hours(), widgets = true, preview = preview)
    }
}

@Composable
internal fun Widgets(
    values: Preferences,
    media: Players,
    controller: WidgetController,
    active: Boolean,
) {
    val use24 = values.widgetUses24Hours()
    val context = LocalContext.current
    var alarm by remember { mutableStateOf<AlarmManager.AlarmClockInfo?>(null) }
    if (values[showAlarm] != false) {
        LifecycleStartEffect(context, use24) {
            fun refresh() {
                alarm =
                    context.getSystemService(AlarmManager::class.java)?.nextAlarmClock
            }
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context,
                        intent: Intent,
                    ) = refresh()
                }
            val filter =
                IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED).apply {
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                }
            context.registerReceiver(receiver, filter)
            refresh()
            onStopOrDispose { context.unregisterReceiver(receiver) }
        }
    }
    val scroll = rememberScrollState()

    val paused = values[widgetsPaused] == true
    val showEdit = !paused && values[widgetEditButton] != false
    var editing by rememberSaveable(showEdit) { mutableStateOf(false) }
    val edit = showEdit && editing
    var picker by rememberSaveable(paused) { mutableStateOf(false) }
    BackHandler(active && edit) { editing = false }
    Column(Modifier.fillMaxSize()) {
        if (showEdit) {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = if (edit) Arrangement.SpaceBetween else Arrangement.End,
            ) {
                if (edit) {
                    TextButton({ picker = true }) {
                        Icon(Icons.Outlined.Add, null)
                        Text("Add widget", Modifier.padding(start = 8.dp))
                    }
                }
                TextButton(
                    { editing = !edit },
                    modifier = Modifier.semantics { contentDescription = if (edit) "Finish editing widgets" else "Edit widgets" },
                ) { Text(if (edit) "Done" else "Edit") }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = pageInset, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                val readOnly = if (edit) Modifier.clearAndSetSemantics {}.focusProperties { canFocus = false } else Modifier
                Column(readOnly, horizontalAlignment = Alignment.CenterHorizontally) {
                    WidgetClock(values)
                    Music(media, active && !picker && !edit, widgets = true)
                    if (values[showAlarm] != false) {
                        alarm?.let { next ->
                            val time = DateFormat.format(if (use24) "EEE · HH:mm" else "EEE · hh:mm a", next.triggerTime)
                            Text(
                                "Next alarm    $time",
                                Modifier
                                    .clickable(onClickLabel = "Open next alarm") {
                                        try {
                                            next.showIntent?.send() ?: context.openExternal(Intent(AlarmClock.ACTION_SHOW_ALARMS))
                                        } catch (_: PendingIntent.CanceledException) {
                                            context.openExternal(Intent(AlarmClock.ACTION_SHOW_ALARMS))
                                        }
                                    }.padding(vertical = 14.dp),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                if (edit) WidgetEditShield()
            }
            if (paused) {
                EmptyState("Android widgets are paused. Resume them in Settings → Widgets.")
            } else {
                if (edit && values[widgetOrder].isNullOrBlank()) {
                    EmptyState("Tap Add widget to choose a widget from an installed app")
                }
                NativeWidgets(controller, scroll, edit)
            }
        }
    }
    if (picker) WidgetPicker(controller) { picker = false }
}

@Composable
internal fun Preferences.widgetClockFont() =
    when (choice("widgetClockFont", FOLLOW_HOME)) {
        FOLLOW_HOME -> font("clockFont")
        "Imported" -> importedFont(this, "widgetClockFont")
        else -> font("widgetClockFont")
    }

@Composable
internal fun BoxScope.WidgetEditShield() {
    // Hit-test above widget content while leaving drags to the scrolling parent.
    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures(onTap = {}) })
}
