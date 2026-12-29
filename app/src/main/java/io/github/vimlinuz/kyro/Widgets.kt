package io.github.vimlinuz.kyro

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    var battery by remember { mutableStateOf<Int?>(null) }
    var alarm by remember { mutableStateOf<String?>(null) }
    LifecycleStartEffect(context, use24) {
        fun refresh() {
            battery =
                context
                    .getSystemService(BatteryManager::class.java)
                    ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    ?.takeIf { it in 0..100 }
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
            IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply {
                addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
        context.registerReceiver(receiver, filter)
        refresh()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }

    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(24.dp)) {
        Clock(0.55f, use24, stacked = false)
        Music(media, values[hideMusic] == true, active)
        if (values[showAlarm] !=
            false
        ) {
            alarm?.let { Text("Next alarm    $it", Modifier.padding(top = 36.dp), color = MaterialTheme.colorScheme.primary) }
        }
        if (values[showBattery] != false) {
            battery?.let {
                Text("Battery    $it%", Modifier.padding(top = 36.dp), color = MaterialTheme.colorScheme.primary)
                LinearProgressIndicator(
                    progress = { it / 100f },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    trackColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (values[widgetsPaused] !=
            true
        ) {
            NativeWidgets(controller, scroll)
        } else {
            Text("Android widgets paused", Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.primary)
        }
    }
}
