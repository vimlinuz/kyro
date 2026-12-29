package io.github.vimlinuz.kyro

import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun NativeWidgets(
    controller: WidgetController,
    scroll: ScrollState,
) {
    val order = LocalOptions.current[widgetOrder]
    val list = remember(order) { slots(order) }
    var picker by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    if (list.isNotEmpty()) {
        LifecycleStartEffect(controller) {
            controller.revision.intValue++
            widgetOperation("Start listening") { controller.host.startListening() }
            onStopOrDispose { widgetOperation("Stop listening") { controller.host.stopListening() } }
        }
        val groups = remember(list) { list.groups() }
        val heights = remember { mutableMapOf<Int, Int>() }
        val view = LocalView.current
        val feedback = LocalOptions.current[vibrate] != false
        var moving by remember(groups) { mutableIntStateOf(-1) }
        var target by remember(groups) { mutableIntStateOf(-1) }
        var offset by remember(groups) { mutableFloatStateOf(0f) }
        var settling by remember(groups) { mutableStateOf(false) }
        LaunchedEffect(settling, groups) {
            if (!settling || moving !in groups.indices || target !in groups.indices) return@LaunchedEffect
            val sizes = IntArray(groups.size) { heights[groups[it].first().id] ?: 0 }
            val end = dropOffset(sizes, moving, target)
            animate(offset, end, animationSpec = spring(stiffness = 800f)) { value, _ -> offset = value }
            if (target == moving) {
                moving = -1
                settling = false
            } else {
                val id = groups[moving].first().id
                val to = target
                controller.change(onFailure = {
                    moving = -1
                    settling = false
                }) { it.moveGroup(id, to) }
            }
        }
        groups.forEachIndexed { index, group ->
            key(group.first().id) {
                var selected by rememberSaveable { mutableIntStateOf(0) }
                val shown = selected.coerceIn(group.indices)
                val slot = group[shown]
                val held = moving == index
                val distance = if (moving < 0) 0f else (heights[groups[moving].first().id] ?: 0).toFloat()
                val shifted =
                    when {
                        index in (moving + 1)..target -> -distance
                        index in target until moving -> distance
                        else -> 0f
                    }
                val shift = key(groups) { animateFloatAsState(shifted, spring(stiffness = 800f), label = "Widget placement") }
                val lift = animateFloatAsState(if (held) 1f else 0f, label = "Widget lift")
                Column(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { heights[group.first().id] = it.height }
                        .zIndex(if (held) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (held) offset else shift.value
                            alpha = 1f - 0.09f * lift.value
                            scaleX = 1f - 0.025f * lift.value
                            scaleY = scaleX
                        },
                ) {
                    if (edit) {
                        var handleTop by remember { mutableFloatStateOf(0f) }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "↕  Move",
                                Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { handleTop = it.positionInWindow().y }
                                    .pointerInput(groups, index, settling) {
                                        if (settling) return@pointerInput
                                        var startY = 0f
                                        detectDragGestures(onDragStart = {
                                            offset = 0f
                                            moving = index
                                            target = index
                                            startY = handleTop + it.y
                                        }, onDragCancel = {
                                            moving = -1
                                            offset = 0f
                                        }, onDragEnd = {
                                            settling = true
                                        }) { change, delta ->
                                            change.consume()
                                            startY += delta.y
                                            val edge = 96.dp.toPx()
                                            val dy =
                                                when {
                                                    startY < edge -> -12.dp.toPx()
                                                    startY > view.height - edge -> 12.dp.toPx()
                                                    else -> 0f
                                                }
                                            offset += delta.y + scroll.dispatchRawDelta(dy)
                                            val sizes = IntArray(groups.size) { heights[groups[it].first().id] ?: 0 }
                                            val next = dropIndex(sizes, index, offset)
                                            if (next != target &&
                                                feedback
                                            ) {
                                                view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                            }
                                            target = next
                                        }
                                    }.padding(vertical = 16.dp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            TextButton({ controller.change { it.moveGroup(slot.id, index - 1) } }, enabled = index > 0) { Text("Up") }
                            TextButton({ controller.change { it.moveGroup(slot.id, index + 1) } }, enabled = index < groups.lastIndex) {
                                Text("Down")
                            }
                        }
                    }
                    key(slot.id) { HostedView(controller, slot, edit) }
                    if (group.size > 1) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton({ selected = (shown + group.size - 1) % group.size }) { Text("Previous") }
                            Text("${shown + 1} / ${group.size}", color = MaterialTheme.colorScheme.primary)
                            TextButton({ selected = (shown + 1) % group.size }) { Text("Next") }
                        }
                    }
                    if (edit) {
                        Row {
                            if (group.size > 1) {
                                TextButton({ controller.change { it.detach(slot.id) } }) { Text("Unstack") }
                            } else if (index > 0) {
                                TextButton({ controller.change { it.stackAbove(slot.id) } }) { Text("Stack above") }
                            }
                            var confirm by remember(slot.id) { mutableStateOf(false) }
                            TextButton({ confirm = true }) { Text("Remove") }
                            if (confirm) {
                                AlertDialog(
                                    onDismissRequest = { confirm = false },
                                    title = { Text("Remove widget?") },
                                    text = { Text("This removes this widget and its configuration from Kyro.") },
                                    confirmButton = {
                                        TextButton({
                                            confirm = false
                                            controller.remove(slot.id)
                                        }) { Text("Remove") }
                                    },
                                    dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
                                )
                            }
                        }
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
    val revision = controller.revision.intValue
    var attempt by remember(slot.id, revision) { mutableIntStateOf(0) }
    val info = remember(slot.id, revision, attempt) { runCatching { controller.manager.getAppWidgetInfo(slot.id) }.getOrNull() }
    if (info == null) {
        LaunchedEffect(revision, attempt) {
            if (attempt < 4) {
                delay(1000L shl attempt)
                attempt++
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Widget unavailable", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
            TextButton({ controller.revision.intValue++ }) { Text("Retry") }
        }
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
    val radius =
        LocalOptions.current
            .choice("widgetRadius", "0")
            .toIntOrNull()
            ?.coerceIn(0, 32) ?: 0
    val opacity =
        LocalOptions.current
            .choice("widgetOpacity", "100")
            .toIntOrNull()
            ?.coerceIn(0, 100) ?: 100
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
        Column(Modifier.fillMaxWidth()) {
            val horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0 && minWidthDp < maxWidthDp
            val vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0 && minimum < maximum
            var delta by remember(slot, edit) { mutableStateOf(Offset.Zero) }

            fun newWidth() = if (horizontal) (width + (delta.x / density).roundToInt()).coerceIn(minWidthDp, maxWidthDp) else width

            fun newHeight() = if (vertical) (height + (delta.y / density).roundToInt()).coerceIn(minimum, maximum) else height
            if (edit) {
                val context = LocalContext.current
                val label = remember(info) { runCatching { info.loadLabel(context.packageManager).toString() }.getOrDefault("Widget") }
                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    "${newWidth()} × ${newHeight()} dp" + if (!horizontal && !vertical) " · Fixed size" else "",
                    Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (delta == Offset.Zero) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                )
            }
            Box(Modifier.width(newWidth().dp).height(newHeight().dp)) {
                AndroidView<View>(
                    factory = { context ->
                        try {
                            controller.host.createView(context, slot.id, info)
                        } catch (_: RuntimeException) {
                            TextView(context).apply { setText(R.string.widget_unavailable) }
                        }
                    },
                    modifier =
                        Modifier.matchParentSize().then(
                            if (radius ==
                                0
                            ) {
                                Modifier
                            } else {
                                Modifier.clip(RoundedCornerShape(radius.dp))
                            },
                        ),
                    update = { view ->
                        if (view is WidgetSurface) view.opacity = opacity
                        if (view is android.appwidget.AppWidgetHostView && view.tag != (width to height)) {
                            view.tag = width to height
                            widgetOperation("Resize") { view.updateAppWidgetSize(Bundle(), width, height, width, height) }
                        }
                    },
                )
                if (edit && (horizontal || vertical)) {
                    val active = delta != Offset.Zero
                    Box(
                        Modifier.matchParentSize().border(
                            if (active) 2.dp else 1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = if (active) 0.9f else 0.35f),
                            RoundedCornerShape(radius.dp),
                        ),
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(48.dp)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape,
                            ).semantics { contentDescription = "Drag to resize widget" }
                            .pointerInput(slot, available) {
                                detectDragGestures(onDragCancel = { delta = Offset.Zero }, onDragEnd = {
                                    val newWidth = newWidth()
                                    val newHeight = newHeight()
                                    controller.change(onFailure = { delta = Offset.Zero }) { list ->
                                        list.map {
                                            if (it.id == slot.id) {
                                                it.copy(width = if (newWidth == maxWidthDp) 0 else newWidth, height = newHeight)
                                            } else {
                                                it
                                            }
                                        }
                                    }
                                    if (newWidth == width && newHeight == height) delta = Offset.Zero
                                }) { change, drag ->
                                    change.consume()
                                    delta += drag
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (horizontal && vertical) {
                                "↘"
                            } else if (vertical) {
                                "↕"
                            } else {
                                "↔"
                            },
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (edit && info.configure != null && android.os.Build.VERSION.SDK_INT >= 28 &&
                info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
            ) {
                TextButton({ controller.configureAgain(slot.id) }) { Text("Open widget settings") }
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
