package io.github.vimlinuz.kyro

import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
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
    val spacing = LocalOptions.current.choice("widgetGap", "16").toIntOrNull() ?: 16
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = spacing.dp)) {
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
            if (edit && info.configure != null && android.os.Build.VERSION.SDK_INT >= 28 &&
                info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
            ) {
                TextButton({ controller.configureAgain(slot.id) }) { Text("Configure") }
            }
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
    var query by remember { mutableStateOf("") }
    val providers by produceState<List<WidgetOption>?>(null) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    controller.manager.installedProviders
                        .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
                        .filter {
                            android.os.Build.VERSION.SDK_INT < 28 ||
                                it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0
                        }.mapNotNull { info ->
                            runCatching {
                                val pm = context.packageManager
                                WidgetOption(
                                    info,
                                    runCatching { pm.getApplicationInfo(info.provider.packageName, 0).loadLabel(pm).toString() }
                                        .getOrDefault(info.provider.packageName),
                                    info.loadLabel(pm).toString(),
                                )
                            }.getOrNull()
                        }.sortedBy { it.app.lowercase() }
                }.getOrDefault(emptyList())
            }
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Add widget") }, text = {
        Column {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Find a widget") }, singleLine = true)
            val results = providers.orEmpty().filter { (it.app + " " + it.label).contains(query.trim(), ignoreCase = true) }
            LazyColumn {
                if (results.isEmpty()) item { Text(if (providers == null) "Loading…" else "No matching widgets", Modifier.padding(16.dp)) }
                items(results, key = { it.info.provider.flattenToString() }) { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                dismiss()
                                controller.add(option.info)
                            }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PreviewImage(option.info)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(option.app, style = MaterialTheme.typography.titleSmall)
                            Text(
                                option.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }, confirmButton = { TextButton(dismiss) { Text("Cancel") } })
}

private data class WidgetOption(
    val info: AppWidgetProviderInfo,
    val app: String,
    val label: String,
)

@Composable
private fun PreviewImage(info: AppWidgetProviderInfo) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, info) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    val image = info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0) ?: return@runCatching null
                    val w = image.intrinsicWidth.coerceAtLeast(1)
                    val h = image.intrinsicHeight.coerceAtLeast(1)
                    val scale = minOf(1f, 320f / maxOf(w, h))
                    image.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
                }.getOrNull()
            }
    }
    val image = bitmap
    if (image !=
        null
    ) {
        Image(image, null, Modifier.size(84.dp, 68.dp))
    } else {
        androidx.compose.foundation.layout
            .Spacer(Modifier.size(84.dp, 68.dp))
    }
}
