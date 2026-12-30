package io.github.vimlinuz.kyro

import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun NativeWidgets(
    controller: WidgetController,
    scroll: ScrollState,
    edit: Boolean,
) {
    val order = LocalOptions.current[widgetOrder]
    val list = remember(order) { slots(order) }
    if (list.isNotEmpty()) {
        LifecycleResumeEffect(controller) {
            controller.revision.intValue++
            widgetOperation("Start listening") { controller.host.startListening() }
            onPauseOrDispose { widgetOperation("Stop listening") { controller.host.stopListening() } }
        }
        val groups = remember(list) { list.groups() }
        val gap = (LocalOptions.current.choice("widgetGap", "16").toIntOrNull() ?: 16).coerceIn(0, 32)
        val heights = remember { mutableMapOf<Int, Int>() }
        val view = LocalView.current
        val feedback = LocalOptions.current[vibrate] != false
        var moving by remember(groups, edit) { mutableIntStateOf(-1) }
        var target by remember(groups, edit) { mutableIntStateOf(-1) }
        var offset by remember(groups, edit) { mutableFloatStateOf(0f) }
        var settling by remember(groups, edit) { mutableStateOf(false) }
        LaunchedEffect(settling, groups, edit) {
            if (!settling || moving !in groups.indices || target !in groups.indices) return@LaunchedEffect
            val sizes = IntArray(groups.size) { heights[groups[it].first().id] ?: 0 }
            val end = dropOffset(sizes, moving, target)
            animate(offset, end, animationSpec = kyroSpring()) { value, _ -> offset = value }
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
        Spacer(Modifier.height(pageInset))
        groups.forEachIndexed { index, group ->
            key(group.first().id) {
                var selected by rememberSaveable { mutableIntStateOf(0) }
                val shown = selected.coerceIn(group.indices)
                val slot = group[shown]
                val reveal = remember { BringIntoViewRequester() }
                val added = controller.added.intValue
                LaunchedEffect(added, slot.id) {
                    if (added == slot.id) {
                        androidx.compose.runtime.withFrameNanos {}
                        try {
                            reveal.bringIntoView()
                        } finally {
                            if (controller.added.intValue == added) controller.added.intValue = 0
                        }
                    }
                }
                val held = moving == index
                val distance = if (moving < 0) 0f else (heights[groups[moving].first().id] ?: 0).toFloat()
                val shifted =
                    when {
                        index in (moving + 1)..target -> -distance
                        index in target until moving -> distance
                        else -> 0f
                    }
                val shift = key(groups, edit) { animateFloatAsState(shifted, kyroSpring(), label = "Widget placement") }
                val lift = animateFloatAsState(if (held) 1f else 0f, kyroSpring(), label = "Widget lift")
                Column(
                    Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(reveal)
                        .onSizeChanged { heights[group.first().id] = it.height }
                        .zIndex(if (held) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (held) offset else shift.value
                            alpha = 1f - 0.09f * lift.value
                            scaleX = 1f - 0.025f * lift.value
                            scaleY = scaleX
                        }.padding(bottom = gap.dp),
                ) {
                    var handleTop by remember { mutableFloatStateOf(0f) }
                    val move =
                        if (groups.size <= 1 || !edit) {
                            Modifier
                        } else {
                            Modifier
                                .onGloballyPositioned { handleTop = it.positionInWindow().y }
                                .pointerInput(groups, index, settling) {
                                    if (settling) return@pointerInput
                                    val sizes = IntArray(groups.size)
                                    var startY = 0f
                                    detectDragGestures(onDragStart = {
                                        offset = 0f
                                        moving = index
                                        target = index
                                        startY = handleTop + it.y
                                    }, onDragCancel = {
                                        target = index
                                        settling = true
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
                                        groups.forEachIndexed { i, entry -> sizes[i] = heights[entry.first().id] ?: 0 }
                                        val next = dropIndex(sizes, index, offset)
                                        if (next != target && feedback) {
                                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                        }
                                        target = next
                                    }
                                }
                        }
                    key(slot.id, controller.revision.intValue) {
                        HostedView(controller, slot, edit) { label, dimensions, extra ->
                            AnimatedVisibility(edit, enter = expandVertically(kyroSpring()), exit = shrinkVertically(kyroSpring())) {
                                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        Modifier.weight(1f).heightIn(min = touchTarget).then(move),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (groups.size > 1) MoveGrip(controller, slot, label, index, groups.lastIndex)
                                        Column {
                                            Text(
                                                label,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                dimensions,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    WidgetActions(controller, slot, label, index, group.size > 1, extra)
                                }
                            }
                        }
                    }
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
                }
            }
        }
    }
}

@Composable
private fun MoveGrip(
    controller: WidgetController,
    slot: Slot,
    label: String,
    index: Int,
    last: Int,
) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(
        Modifier.size(32.dp, 48.dp).semantics {
            contentDescription = "Move $label"
            customActions =
                buildList {
                    if (index > 0) {
                        add(
                            CustomAccessibilityAction("Move up") {
                                controller.change { it.moveGroup(slot.id, index - 1) }
                                true
                            },
                        )
                    }
                    if (index < last) {
                        add(
                            CustomAccessibilityAction("Move down") {
                                controller.change { it.moveGroup(slot.id, index + 1) }
                                true
                            },
                        )
                    }
                }
        },
    ) {
        for (y in listOf(-3, 3)) {
            val line = center.y + y.dp.toPx()
            drawLine(tint, Offset(0f, line), Offset(16.dp.toPx(), line), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

private typealias WidgetAction = Pair<String, () -> Unit>

@Composable
private fun WidgetActions(
    controller: WidgetController,
    slot: Slot,
    label: String,
    index: Int,
    stacked: Boolean,
    extra: List<WidgetAction>,
) {
    var open by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    if (stacked) {
        TextButton({ controller.change { it.detach(slot.id) } }, Modifier.widthIn(max = 124.dp)) { Text("Unstack") }
    } else if (index > 0) {
        TextButton({ controller.change { it.stackAbove(slot.id) } }, Modifier.widthIn(max = 124.dp)) { Text("Stack above") }
    }
    Box {
        IconButton({ open = true }) { Icon(Icons.Outlined.MoreVert, "Actions for $label") }
        DropdownMenu(open, { open = false }, shadowElevation = 0.dp) {
            extra.forEach { (title, action) ->
                DropdownMenuItem(text = { Text(title) }, onClick = {
                    open = false
                    action()
                })
            }
            DropdownMenuItem(text = { Text("Remove widget") }, onClick = {
                open = false
                confirm = true
            })
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Remove $label?") },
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

@Suppress("DEPRECATION")
@Composable
private fun HostedView(
    controller: WidgetController,
    slot: Slot,
    edit: Boolean,
    header: @Composable (String, String, List<WidgetAction>) -> Unit,
) {
    val revision = controller.revision.intValue
    var attempt by remember(slot.id, revision) { mutableIntStateOf(0) }
    val info = remember(slot.id, revision, attempt) { runCatching { controller.manager.getAppWidgetInfo(slot.id) }.getOrNull() }
    if (info == null) {
        header("Widget", "Unavailable", emptyList())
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
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val available = maxWidth.value.toInt().coerceAtLeast(1)
        val minWidthDp = (info.minResizeWidth / density).toInt().coerceIn(minOf(48, available), available)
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
            var delta by remember(slot, edit, available, info, rtl) { mutableStateOf(Offset.Zero) }

            fun newWidth() = if (horizontal) resizeWidth(width, delta.x / density, slot.placement, rtl, minWidthDp..maxWidthDp) else width

            fun newHeight() = if (vertical) (height + (delta.y / density).roundToInt()).coerceIn(minimum, maximum) else height

            val context = LocalContext.current
            val label = remember(info) { runCatching { info.loadLabel(context.packageManager).toString() }.getOrDefault("Widget") }

            fun updateSize(
                w: Int,
                h: Int,
            ) {
                controller.change(onFailure = { delta = Offset.Zero }) { list ->
                    list.map { if (it.id == slot.id) it.copy(width = if (w == maxWidthDp) 0 else w, height = h) else it }
                }
            }
            val actions =
                remember(slot, info, available, width, rtl) {
                    buildList<WidgetAction> {
                        if (info.configure != null &&
                            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
                        ) {
                            add("Widget settings" to { controller.configureAgain(slot.id) })
                        }
                        if (width < available) {
                            Placement.entries.filter { it != slot.placement }.forEach { position ->
                                val side =
                                    when (position) {
                                        Placement.Start -> if (rtl) "right" else "left"
                                        Placement.Center -> "center"
                                        Placement.End -> if (rtl) "left" else "right"
                                    }
                                add(
                                    "Align $side" to {
                                        controller.change { list ->
                                            list.map { if (it.id == slot.id) it.copy(placement = position) else it }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            val dimensions = "${newWidth()} × ${newHeight()} dp" + if (!horizontal && !vertical) " · Fixed size" else ""
            header(label, dimensions, actions)
            val moving = delta != Offset.Zero
            val targetWidth = newWidth()
            val targetHeight = newHeight()
            val placement =
                androidx.compose.animation.core.animateFloatAsState(
                    when (slot.placement) {
                        Placement.Start -> 0f
                        Placement.Center -> 0.5f
                        Placement.End -> 1f
                    },
                    kyroSpring(),
                    label = "Widget alignment",
                )
            Box(
                Modifier.width(targetWidth.dp).height(targetHeight.dp).offset {
                    androidx.compose.ui.unit
                        .IntOffset(((available - targetWidth).dp.toPx() * placement.value).roundToInt(), 0)
                },
            ) {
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
                            if (radius == 0) {
                                Modifier
                            } else {
                                Modifier.clip(RoundedCornerShape(radius.dp))
                            },
                        ),
                    update = { view ->
                        view.importantForAccessibility =
                            if (edit) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                        if (view is WidgetSurface) view.opacity = opacity
                        if (view is android.appwidget.AppWidgetHostView && view.tag != (width to height)) {
                            view.tag = width to height
                            widgetOperation("Resize") { view.updateAppWidgetSize(Bundle(), width, height, width, height) }
                        }
                    },
                )

                if (edit) {
                    Box(
                        Modifier.matchParentSize().pointerInput(Unit) {
                            // Prevent accidental launches while arranging widgets. Leave drags to the scroll container.
                            detectTapGestures(onTap = {})
                        },
                    )
                }
                if (edit && (horizontal || vertical)) {
                    val active = moving
                    val ink = MaterialTheme.colorScheme.primary
                    val emphasis = animateFloatAsState(if (active) 1f else 0.35f, kyroSpring(), label = "Resize emphasis")
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = emphasis.value }
                            .border(1.dp, ink, RoundedCornerShape(radius.dp)),
                    )
                    val start = slot.placement == Placement.End
                    Box(
                        Modifier
                            .align(if (start) Alignment.BottomStart else Alignment.BottomEnd)
                            .size(touchTarget)
                            .semantics {
                                contentDescription = "Resize $label"
                                stateDescription = dimensions
                                customActions =
                                    buildList {
                                        fun resize(
                                            name: String,
                                            w: Int,
                                            h: Int,
                                        ) {
                                            add(
                                                CustomAccessibilityAction(name) {
                                                    updateSize(w, h)
                                                    true
                                                },
                                            )
                                        }
                                        if (horizontal && width > minWidthDp) resize("Narrower", maxOf(width - 40, minWidthDp), height)
                                        if (horizontal && width < maxWidthDp) resize("Wider", minOf(width + 40, maxWidthDp), height)
                                        if (vertical && height > minimum) resize("Shorter", width, maxOf(height - 40, minimum))
                                        if (vertical && height < maximum) resize("Taller", width, minOf(height + 40, maximum))
                                    }
                            }.pointerInput(slot, available, rtl, info, edit) {
                                detectDragGestures(onDragCancel = { delta = Offset.Zero }, onDragEnd = {
                                    if (newWidth() == width && newHeight() == height) {
                                        delta = Offset.Zero
                                    } else {
                                        updateSize(newWidth(), newHeight())
                                    }
                                }) { change, drag ->
                                    change.consume()
                                    // Discard overshoot so reversing at a size limit responds immediately.
                                    delta =
                                        boundedDrag(
                                            delta + drag,
                                            width,
                                            height,
                                            minWidthDp..maxWidthDp,
                                            minimum..maximum,
                                            slot.placement,
                                            rtl,
                                            density,
                                            horizontal,
                                            vertical,
                                        )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        ResizeGrip(horizontal, vertical, start != rtl, active)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResizeGrip(
    horizontal: Boolean,
    vertical: Boolean,
    left: Boolean,
    active: Boolean,
) {
    val tint = MaterialTheme.colorScheme.onPrimary
    val background = MaterialTheme.colorScheme.primary
    val scale = animateFloatAsState(if (active) 1.16f else 1f, kyroSpring(), label = "Resize grip")
    Canvas(
        Modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }.background(background, CircleShape),
    ) {
        val x = if (!horizontal) 0f else (if (left) -1 else 1) * 6.dp.toPx()
        val y = if (vertical) 6.dp.toPx() else 0f
        val v = Offset(x, y)
        drawLine(tint, center - v, center + v, 1.5.dp.toPx(), StrokeCap.Round)
        val side = Offset(-y, x) * 0.42f
        for (sign in listOf(-1f, 1f)) {
            val tip = center + v * sign
            val base = center + v * (sign * 0.58f)
            drawLine(tint, tip, base + side, 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(tint, tip, base - side, 1.5.dp.toPx(), StrokeCap.Round)
        }
    }
}
