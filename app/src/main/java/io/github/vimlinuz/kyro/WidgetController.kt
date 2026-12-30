package io.github.vimlinuz.kyro

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.os.BundleCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

internal inline fun widgetAppAvailable(
    enabled: Boolean,
    flags: Int,
    activityEnabled: () -> Boolean,
): Boolean = enabled && flags and ApplicationInfo.FLAG_INSTALLED != 0 && flags and ApplicationInfo.FLAG_SUSPENDED == 0 && activityEnabled()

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
                widgetOperation("Refresh provider") { super.onProviderChanged(appWidgetId, appWidget) }
                revision.intValue++
            }

            override fun onProvidersChanged() {
                revision.intValue++
            }
        }
    }
    val manager by lazy { AppWidgetManager.getInstance(activity) }
    private var pending = 0
    private var bindingPin: WidgetPin? = null
    var confirmation by mutableStateOf<WidgetPin?>(null)
        private set

    fun receive(intent: Intent) {
        if (pending != 0) return
        if (intent.action != LauncherApps.ACTION_CONFIRM_PIN_APPWIDGET) {
            confirmation = null
            return
        }
        if (confirmation != null) return
        val request = runCatching { activity.getSystemService(LauncherApps::class.java)?.getPinItemRequest(intent) }.getOrNull()
        confirmation = WidgetPin.from(activity, request)
        if (confirmation == null) failed()
    }

    fun respond(
        pin: WidgetPin,
        approve: Boolean,
    ) {
        if (confirmation !== pin) return
        confirmation = null
        if (!approve || pending != 0) return
        if (!runCatching { pin.request.isValid }.getOrDefault(false)) return failed()
        bindingPin = pin
        add(pin.info)
    }

    private val bind =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) configure() else finish(false)
        }

    fun restore(state: Bundle?): Boolean {
        pending = state?.getInt("binding") ?: 0
        if (state?.containsKey("widgetPin") == true) {
            val pin =
                runCatching {
                    WidgetPin.from(activity, BundleCompat.getParcelable(state, "widgetPin", LauncherApps.PinItemRequest::class.java))
                }.getOrNull()
            if (pending == 0) confirmation = pin else bindingPin = pin
            if (pin == null) failed()
        }
        return pending != 0
    }

    fun save(state: Bundle) {
        state.putInt("binding", pending)
        (bindingPin ?: confirmation)?.let { state.putParcelable("widgetPin", it.request) }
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

    suspend fun canConfigureAgain(id: Int): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val info = manager.getAppWidgetInfo(id) ?: return@withContext false
                val target = info.configure ?: return@withContext false
                val profile = info.profile
                if (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE == 0 ||
                    !activity.profileAvailable(profile)
                ) {
                    return@withContext false
                }

                val apps = activity.getSystemService(LauncherApps::class.java) ?: return@withContext false

                fun available(
                    name: String,
                    checkActivity: Boolean,
                ): Boolean {
                    val app =
                        try {
                            apps.getApplicationInfo(name, PackageManager.MATCH_DISABLED_COMPONENTS, profile)
                        } catch (_: PackageManager.NameNotFoundException) {
                            // Package visibility can hide a bound widget's app from the launcher.
                            return true
                        }
                    return widgetAppAvailable(app.enabled, app.flags) {
                        !checkActivity || apps.isActivityEnabled(target, profile)
                    }
                }
                val provider = info.provider.packageName
                (provider == target.packageName || available(provider, false)) && available(target.packageName, true)
            } catch (_: RuntimeException) {
                false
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
            // App-requested widgets are configured by the requesting app.
            if (bindingPin != null || info.configure == null) {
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
        val pin = bindingPin
        bindingPin = null
        if (id == 0) return
        pending = 0
        val info = if (success) runCatching { manager.getAppWidgetInfo(id) }.getOrNull() else null
        if (info == null || (pin != null && !pin.matches(info))) {
            if (success) Toast.makeText(activity, "Widget unavailable", Toast.LENGTH_SHORT).show()
            release(id)
            return
        }
        val density = activity.resources.displayMetrics.density
        val height = (info.minHeight / density).toInt().coerceIn(80, 900)
        val fixed = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL == 0
        val width = if (fixed && info.minWidth > 0) (info.minWidth / density).toInt().coerceAtLeast(48) else 0
        val slot = Slot(id, height, width)
        if (pin == null) {
            change(after = { added.intValue = id }, onFailure = { release(id) }) { it + slot }
            return
        }
        activity.lifecycleScope.launch {
            // Finish saving or releasing the bound ID even if the activity is recreated.
            withContext(NonCancellable) {
                val accepted =
                    try {
                        activity.preferences.savePin(slot, pin::accept)
                    } catch (_: java.io.IOException) {
                        false
                    }
                if (accepted) {
                    added.intValue = id
                } else {
                    release(id)
                    Toast.makeText(activity, "Could not pin this widget", Toast.LENGTH_SHORT).show()
                }
            }
        }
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
