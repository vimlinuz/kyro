package io.github.vimlinuz.kyro

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.LauncherApps.PinItemRequest
import android.os.Bundle
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit

internal class WidgetPin private constructor(
    val request: PinItemRequest,
    val info: AppWidgetProviderInfo,
) {
    companion object {
        fun from(
            context: Context,
            request: PinItemRequest?,
        ): WidgetPin? =
            runCatching {
                if (request == null || request.requestType != PinItemRequest.REQUEST_TYPE_APPWIDGET || !request.isValid) return null
                val info = request.getAppWidgetProviderInfo(context) ?: return null
                if (info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN == 0) return null
                WidgetPin(request, info)
            }.getOrNull()
    }

    fun matches(bound: AppWidgetProviderInfo) = info.provider == bound.provider && info.profile == bound.profile

    fun accept(id: Int): Boolean = request.isValid && request.accept(Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id) })
}

// The provider can use the ID as soon as Android delivers the success callback.
internal suspend fun DataStore<Preferences>.savePin(
    slot: Slot,
    accept: (Int) -> Boolean,
): Boolean {
    val saved =
        edit { values ->
            if (values[widgetsPaused] != true) {
                values[widgetOrder] = (slots(values[widgetOrder]) + slot).encodeSlots()
            }
        }
    if (saved[widgetsPaused] == true) return false
    if (runCatching { accept(slot.id) }.getOrDefault(false)) return true

    // An expired request must not undo other changes made while Android was responding.
    edit { values ->
        values[widgetOrder] = slots(values[widgetOrder]).filterNot { it.id == slot.id }.encodeSlots()
    }
    return false
}
