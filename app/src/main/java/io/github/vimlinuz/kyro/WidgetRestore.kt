package io.github.vimlinuz.kyro

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal const val WIDGET_HOST_ID = 1

class WidgetRestore : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != AppWidgetManager.ACTION_APPWIDGET_HOST_RESTORED ||
            intent.getIntExtra(AppWidgetManager.EXTRA_HOST_ID, -1) != WIDGET_HOST_ID
        ) {
            return
        }
        val old = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS) ?: return
        val new = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                context.applicationContext.preferences.edit { prefs ->
                    prefs[widgetOrder]?.let { prefs[widgetOrder] = slots(it).restoreIds(old, new).encodeSlots() }
                }
            } catch (error: java.io.IOException) {
                android.util.Log.w("KyroWidgets", "Unable to restore widget IDs", error)
            } finally {
                pending.finish()
            }
        }
    }
}
