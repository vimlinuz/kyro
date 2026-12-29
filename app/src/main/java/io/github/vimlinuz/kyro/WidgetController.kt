package io.github.vimlinuz.kyro

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

internal val widgetOrder = stringPreferencesKey("widgets")
internal const val CONFIGURE_WIDGET = 7403

// Widget providers and the system host can disappear during a lifecycle callback.
internal inline fun widgetOperation(
    operation: String,
    block: () -> Unit,
) {
    try {
        block()
    } catch (error: RuntimeException) {
        android.util.Log.w("KyroWidgets", "$operation failed (${error.javaClass.simpleName})")
    }
}

internal class WidgetController(
    private val activity: MainActivity,
) {
    val added = mutableIntStateOf(0)
    val revision = mutableIntStateOf(0)
    val host: AppWidgetHost by lazy {
        object : AppWidgetHost(activity, WIDGET_HOST_ID) {
            override fun onCreateView(
                context: android.content.Context,
                appWidgetId: Int,
                appWidget: AppWidgetProviderInfo,
            ) = WidgetSurface(context)

            override fun onProviderChanged(
                appWidgetId: Int,
                appWidget: AppWidgetProviderInfo,
            ) {
                super.onProviderChanged(appWidgetId, appWidget)
                revision.intValue++
            }

            override fun onProvidersChanged() {
                revision.intValue++
            }
        }
    }
    val manager by lazy { AppWidgetManager.getInstance(activity) }
    private var pending = 0
    private val bind =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) configure() else finish(false)
        }

    fun restore(state: Bundle?): Boolean {
        pending = state?.getInt("binding") ?: 0
        return pending != 0
    }

    fun save(state: Bundle) {
        state.putInt("binding", pending)
    }

    fun add(info: AppWidgetProviderInfo) {
        if (pending != 0) return
        try {
            pending = host.allocateAppWidgetId()
            if (manager.bindAppWidgetIdIfAllowed(pending, info.profile, info.provider, null)) {
                configure()
            } else {
                bind.launch(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile),
                )
            }
        } catch (_: Exception) {
            failed()
        }
    }

    fun configureAgain(id: Int) {
        try {
            host.startAppWidgetConfigureActivityForResult(activity, id, 0, CONFIGURE_WIDGET, null)
        } catch (_: Exception) {
            Toast.makeText(activity, "Widget settings unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun configure() {
        if (pending == 0) return
        try {
            val info = manager.getAppWidgetInfo(pending) ?: return failed()
            if (info.configure == null) {
                finish(true)
            } else {
                host.startAppWidgetConfigureActivityForResult(activity, pending, 0, CONFIGURE_WIDGET, null)
            }
        } catch (_: Exception) {
            failed()
        }
    }

    private fun failed() {
        finish(false)
        Toast.makeText(activity, "Could not add this widget", Toast.LENGTH_SHORT).show()
    }

    fun finish(success: Boolean) {
        val id = pending
        if (id == 0) return
        pending = 0
        val info = if (success) runCatching { manager.getAppWidgetInfo(id) }.getOrNull() else null
        if (info == null) {
            release(id)
            return
        }
        val density = activity.resources.displayMetrics.density
        val height = (info.minHeight / density).toInt().coerceIn(80, 900)
        val fixed = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL == 0
        val width = if (fixed && info.minWidth > 0) (info.minWidth / density).toInt().coerceAtLeast(48) else 0
        change(after = { added.intValue = id }, onFailure = { release(id) }) { it + Slot(id, height, width) }
    }

    private fun release(id: Int) {
        widgetOperation("Release") { host.deleteAppWidgetId(id) }
    }

    fun remove(id: Int) = change(after = { release(id) }) { list -> list.filterNot { it.id == id } }

    fun change(
        after: () -> Unit = {},
        onFailure: () -> Unit = {},
        update: (List<Slot>) -> List<Slot>,
    ) {
        activity.lifecycleScope.launch {
            try {
                activity.preferences.edit { it[widgetOrder] = update(slots(it[widgetOrder])).encodeSlots() }
                after()
            } catch (_: java.io.IOException) {
                onFailure()
                Toast.makeText(activity, "Could not save widgets", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
