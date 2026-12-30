package io.github.vimlinuz.kyro

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.LifecycleStartEffect

@Composable
internal fun Widgets(
    values: Preferences,
    media: Players,
    controller: WidgetController,
    active: Boolean,
) {
    val use24 = values[twentyFour] ?: true
    var alarm by remember { mutableStateOf<String?>(null) }
    if (values[showAlarm] != false) {
        val context = LocalContext.current
        LifecycleStartEffect(context, use24) {
            fun refresh() {
                alarm =
                    context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.let {
                        DateFormat.format(if (use24) "EEE · HH:mm" else "EEE · hh:mm a", it.triggerTime).toString()
                    }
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
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = if (edit) Arrangement.SpaceBetween else Arrangement.End,
            ) {
                if (edit) {
                    TextButton({ picker = true }) {
                        Icon(Icons.Outlined.Add, null)
                        Text("Add widget", Modifier.padding(start = 8.dp))
                    }
                }
                TextButton({ editing = !edit }) { Text(if (edit) "Done" else "Edit") }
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
            Clock(0.55f, use24, stacked = false)
            Music(media, active && !picker, widgets = true)
            if (values[showAlarm] != false) {
                alarm?.let {
                    Text(
                        "Next alarm    $it",
                        Modifier.padding(top = pageInset),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (paused) {
                Text("Android widgets paused", Modifier.padding(top = pageInset))
            } else {
                NativeWidgets(controller, scroll, edit)
            }
        }
    }
    if (picker) WidgetPicker(controller) { picker = false }
}
