package io.github.vimlinuz.kyro

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
    val context = LocalContext.current
    var alarm by remember { mutableStateOf<String?>(null) }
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

    val scroll = rememberScrollState()

    val paused = values[widgetsPaused] == true
    var edit by rememberSaveable(paused) { mutableStateOf(false) }
    var picker by rememberSaveable(paused) { mutableStateOf(false) }
    BackHandler(active && edit) { edit = false }
    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(edit, enter = expandVertically(kyroSpring()), exit = shrinkVertically(kyroSpring())) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({ picker = true }) {
                    Icon(Icons.Outlined.Add, null)
                    Text("Add widget", Modifier.padding(start = 8.dp))
                }
                TextButton({ edit = false }) { Text("Done") }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scroll)
                .padding(pageInset),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Clock(0.55f, use24, stacked = false) }
                if (!paused && !edit) TextButton({ edit = true }) { Text("Edit") }
            }
            Music(media, values[hideMusic] == true, active)
            if (values[showAlarm] != false) {
                alarm?.let { Text("Next alarm    $it", Modifier.padding(top = pageInset), color = MaterialTheme.colorScheme.primary) }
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
