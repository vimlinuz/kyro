package io.github.vimlinuz.kyro

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal enum class Page { Home, Drawer, Search, Widgets, Settings }

internal val Page.homeSwipeDirection: Int
    get() = if (this == Page.Widgets) -1 else 1

internal fun swipePage(
    x: Float,
    y: Float,
    threshold: Float,
): Page? =
    when {
        -y > maxOf(threshold, abs(x)) -> Page.Drawer
        -x > maxOf(threshold, abs(y)) -> Page.Search
        x > maxOf(threshold, abs(y)) -> Page.Widgets
        else -> null
    }

internal fun isSwipeDown(
    x: Float,
    y: Float,
    threshold: Float,
) = y > maxOf(threshold, abs(x))

internal enum class Action(
    val destination: Page? = null,
) {
    Apps(Page.Drawer),
    Search(Page.Search),
    Widgets(Page.Widgets),
    Settings(Page.Settings),
    Notifications,
    Recents,
    Lock,
    None,
}

internal enum class Gesture(
    val default: Action,
) {
    Up(Action.Apps),
    Down(Action.Notifications),
    Left(Action.Search),
    Right(Action.Widgets),
    DoubleTap(Action.Lock),
    Hold(Action.Settings),
}

internal fun startsQuickRecents(
    gesture: Gesture,
    fromCenterDp: Float,
    fromBottomDp: Float,
) = gesture == Gesture.Up && abs(fromCenterDp) <= 80f && fromBottomDp in 0f..48f

internal fun opensShadeImmediately(
    gesture: Gesture,
    action: Action,
    xDp: Float,
    yDp: Float,
) = gesture == Gesture.Down && action == Action.Notifications && yDp >= 24f && yDp > abs(xDp)

internal fun commits(
    distance: Float,
    speed: Float,
): Boolean = distance >= 16f && speed > -640f && (distance >= 64f || speed >= 640f)

private val Gesture.axis get() =
    when (this) {
        Gesture.Left -> Offset(-1f, 0f)
        Gesture.Right -> Offset(1f, 0f)
        Gesture.Up -> Offset(0f, -1f)
        else -> Offset(0f, 1f)
    }

private fun direction(
    delta: Offset,
    slop: Float,
): Gesture? =
    when {
        isSwipeDown(delta.x, delta.y, slop) -> {
            Gesture.Down
        }

        else -> {
            when (swipePage(delta.x, delta.y, slop)) {
                Page.Drawer -> Gesture.Up
                Page.Search -> Gesture.Left
                Page.Widgets -> Gesture.Right
                else -> null
            }
        }
    }

private fun Offset.project(axis: Offset) = x * axis.x + y * axis.y

@Composable
internal fun Pages(
    page: Page,
    modifier: Modifier,
    action: (Gesture) -> Action,
    perform: (Action) -> Unit,
    home: () -> Unit,
    content: @Composable (Page) -> Unit,
) {
    val active by rememberUpdatedState(page)
    val mapping by rememberUpdatedState(action)
    val invokeAction by rememberUpdatedState(perform)
    val view = LocalView.current
    val recentsEnabled by rememberUpdatedState(LocalOptions.current[quickRecents] != false)
    val feedback by rememberUpdatedState(LocalOptions.current[vibrate] != false)
    var other by remember { mutableStateOf<Page?>(null) }
    var axis by remember { mutableStateOf(Offset.Zero) }
    var amount by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(0f) }

    var releaseId by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Keep the measured drawer available between swipes, outside hit testing and semantics.
    var warm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(300)
        warm = true
    }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(page, dragging, other, releaseId) {
        settled = false
        if (dragging) return@LaunchedEffect
        if (page != Page.Home && page != other) {
            other = page
            axis =
                when (page) {
                    Page.Drawer -> Gesture.Up.axis
                    Page.Widgets -> Gesture.Right.axis
                    else -> Gesture.Left.axis
                }
            amount = 0f
        }
        val goal = if (page == Page.Home) 0f else 1f
        if (amount != goal) {
            animate(
                amount,
                goal,
                initialVelocity = speed,
                animationSpec = spring(dampingRatio = 1f, stiffness = 740f, visibilityThreshold = 0.001f),
            ) { value, _ ->
                amount = value.coerceIn(0f, 1f)
            }
        }
        settled = goal == 1f
        speed = 0f
        if (goal == 0f) other = null
    }

    // Child controls get first refusal. Lock the axis once and abandon multi-touch.
    Box(
        modifier
            .preferredFrameRate(if (dragging || (other != null && !settled)) FrameRateCategory.High else FrameRateCategory.Default)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val source = active
                    val returning = source != Page.Home
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var gesture: Gesture? = null
                    var destination = Action.None
                    var start = amount
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.singleOrNull() ?: break
                            if (change.id != down.id || change.isConsumed || active != source) break
                            val delta = change.position - down.position
                            if (gesture == null) {
                                if (!change.pressed) break
                                if (delta.getDistance() < viewConfiguration.touchSlop) continue
                                if (abs(abs(delta.x) - abs(delta.y)) < viewConfiguration.touchSlop / 2) continue
                                gesture = direction(delta, viewConfiguration.touchSlop) ?: continue
                                if (returning) {
                                    if (gesture.axis.x != source.homeSwipeDirection.toFloat()) break
                                    if (settled) axis = -gesture.axis
                                    other = source
                                } else {
                                    // The parent already excludes Android's mandatory navigation insets.
                                    val fromCenter = (down.position.x - size.width / 2f) / density
                                    val fromBottom = (size.height - down.position.y) / density
                                    destination =
                                        if (recentsEnabled && startsQuickRecents(gesture, fromCenter, fromBottom)) {
                                            Action.Recents
                                        } else {
                                            mapping(gesture)
                                        }
                                    if (destination == Action.None) break
                                    if (destination.destination != other) amount = 0f
                                    other = destination.destination
                                    axis = gesture.axis
                                }
                                speed = 0f
                                start = amount
                                dragging = true
                            }
                            change.consume()
                            if (opensShadeImmediately(gesture, destination, delta.x / density, delta.y / density) ||
                                (
                                    destination == Action.Recents && delta.project(gesture.axis) >= 32.dp.toPx() &&
                                        direction(delta, viewConfiguration.touchSlop) == gesture
                                )
                            ) {
                                invokeAction(destination)
                                if (feedback) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                // awaitEachGesture waits for all pointers up, avoiding a second dispatch on release.
                                break
                            }
                            val distance = delta.project(gesture.axis)
                            val span = if (axis.x == 0f) size.height else size.width
                            if (other != null) {
                                amount = (start + (if (returning) -distance else distance) / span.coerceAtLeast(1)).coerceIn(0f, 1f)
                            }
                            if (!change.pressed) {
                                val velocity = tracker.calculateVelocity()
                                val release = Offset(velocity.x, velocity.y).project(gesture.axis) / density
                                speed = (release * density / span.coerceAtLeast(1) * (if (returning) -1 else 1)).coerceIn(-6f, 6f)
                                if (commits(distance / density, release)) {
                                    if (feedback) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    if (returning) home() else invokeAction(destination)
                                }
                                break
                            }
                            tracker.addPosition(change.uptimeMillis, change.position)
                        }
                    } finally {
                        if (dragging) releaseId++
                        dragging = false
                    }
                }
            },
    ) {
        for (screen in Page.entries) {
            val isHome = screen == Page.Home
            if (!isHome && screen != other && !(warm && screen == Page.Drawer)) continue
            val parked = if (isHome) !dragging && page != Page.Home && settled else screen != other
            androidx.compose.runtime.key(screen) {
                val inactive = screen != page
                val shield =
                    if (!inactive) {
                        Modifier
                    } else {
                        Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
                            awaitEachGesture { awaitFirstDown(false, androidx.compose.ui.input.pointer.PointerEventPass.Initial).consume() }
                        }
                    }
                Box(
                    Modifier
                        .fillMaxSize()
                        .layout { measurable, constraints ->
                            val child = measurable.measure(constraints)
                            layout(child.width, child.height) { if (!parked) child.place(0, 0) }
                        }.graphicsLayer {
                            clip = true
                            val offset = if (isHome) amount else amount - 1f
                            translationX = axis.x * offset * size.width
                            translationY = axis.y * offset * size.height
                        }.then(shield),
                ) { content(screen) }
            }
        }
    }
}
