package io.github.vimlinuz.kyro

import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun NativeWidgets(controller: WidgetController) {
    val order = LocalOptions.current[widgetOrder]
    val list = remember(order) { slots(order) }
    var picker by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    if (list.isNotEmpty()) {
        LifecycleStartEffect(controller) {
            widgetOperation("Start listening") { controller.host.startListening() }
            onStopOrDispose { widgetOperation("Stop listening") { controller.host.stopListening() } }
        }
        list.forEachIndexed { index, slot ->
            key(slot.id) {
                HostedView(controller, slot, edit)
                if (edit) {
                    Row {
                        TextButton({ controller.change { it.move(slot.id, -1) } }, enabled = index > 0) { Text("Up") }
                        TextButton({ controller.change { it.move(slot.id, 1) } }, enabled = index < list.lastIndex) { Text("Down") }
                        TextButton({ controller.remove(slot.id) }) { Text("Remove") }
                    }
                }
            }
        }
    }
    Row(Modifier.padding(top = 16.dp)) {
        TextButton({ picker = true }) { Text("Add widget") }
        if (list.isNotEmpty()) TextButton({ edit = !edit }) { Text(if (edit) "Done" else "Edit widgets") }
    }
    if (picker) WidgetPicker(controller) { picker = false }
}

@Suppress("DEPRECATION")
@Composable
private fun HostedView(
    controller: WidgetController,
    slot: Slot,
    edit: Boolean,
) {
    val info = remember(slot.id) { runCatching { controller.manager.getAppWidgetInfo(slot.id) }.getOrNull() }
    if (info == null) {
        Text("Widget unavailable", color = MaterialTheme.colorScheme.primary)
        return
    }
    val density = LocalDensity.current.density
    val minimum = (info.minResizeHeight / density).toInt().coerceIn(48, 900)
    val maximum =
        if (android.os.Build.VERSION.SDK_INT >= 31 &&
            info.maxResizeHeight > 0
        ) {
            (info.maxResizeHeight / density).toInt().coerceIn(minimum, 900)
        } else {
            900
        }
    val height = slot.height.coerceIn(minimum, maximum)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        val available = maxWidth.value.toInt().coerceAtLeast(1)
        val minWidthDp = (info.minResizeWidth / density).toInt().coerceIn(1, available)
        val maxWidthDp =
            if (android.os.Build.VERSION.SDK_INT >= 31 && info.maxResizeWidth > 0) {
                (info.maxResizeWidth / density).toInt().coerceIn(minWidthDp, available)
            } else {
                available
            }
        val width = if (slot.width == 0) maxWidthDp else slot.width.coerceIn(minWidthDp, maxWidthDp)
        Column {
            AndroidView<View>(factory = { context ->
                try {
                    controller.host.createView(context, slot.id, info)
                } catch (_: RuntimeException) {
                    TextView(context).apply { setText(R.string.widget_unavailable) }
                }
            }, modifier = Modifier.width(width.dp).height(height.dp), update = { view ->
                if (view is android.appwidget.AppWidgetHostView && view.tag != (width to height)) {
                    view.tag = width to height
                    widgetOperation("Resize") { view.updateAppWidgetSize(Bundle(), width, height, width, height) }
                }
            })
            if (edit && info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0 && minWidthDp < maxWidthDp) {
                fun resizeWidth(by: Int) {
                    val target = (width + by).coerceIn(minWidthDp, maxWidthDp)
                    val saved = if (target == maxWidthDp) 0 else target
                    controller.change { list ->
                        list.map { if (it.id == slot.id) it.copy(width = saved) else it }
                    }
                }
                Row {
                    TextButton({ resizeWidth(-40) }, enabled = width > minWidthDp) { Text("Narrower") }
                    TextButton({ resizeWidth(40) }, enabled = width < maxWidthDp) { Text("Wider") }
                }
            }
        }
    }
    if (edit && info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0) {
        fun resize(by: Int) {
            controller.change { list ->
                list.map { if (it.id == slot.id) it.copy(height = (height + by).coerceIn(minimum, maximum)) else it }
            }
        }
        Row {
            TextButton({ resize(-40) }, enabled = height > minimum) { Text("Shorter") }
            TextButton({ resize(40) }, enabled = height < maximum) { Text("Taller") }
        }
    }
}

@Composable
private fun WidgetPicker(
    controller: WidgetController,
    dismiss: () -> Unit,
) {
    val context = LocalContext.current
    val providers by produceState<List<Pair<String, AppWidgetProviderInfo>>?>(null) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    controller.manager.installedProviders
                        .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
                        .mapNotNull { info -> runCatching { info.loadLabel(context.packageManager).toString() to info }.getOrNull() }
                        .sortedBy { it.first.lowercase() }
                }.getOrDefault(emptyList())
            }
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Add widget") }, text = {
        LazyColumn {
            if (providers.isNullOrEmpty()) item { Text(if (providers == null) "Loading…" else "No available widgets") }
            items(providers.orEmpty()) { (label, info) ->
                TextButton({
                    dismiss()
                    controller.add(info)
                }, Modifier.fillMaxWidth()) { Text(label) }
            }
        }
    }, confirmButton = { TextButton(dismiss) { Text("Cancel") } })
}
