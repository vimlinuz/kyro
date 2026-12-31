package io.github.vimlinuz.kyro

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

@Composable
internal fun motionEnabled() = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor != 0f

internal fun settleVelocity(
    speed: Float,
    goal: Float,
) = if (goal == 0f) minOf(speed, 0f) else maxOf(speed, 0f)

internal fun dragProgress(
    start: Float,
    distance: Float,
    span: Int,
) = (start + distance / span.coerceAtLeast(1)).coerceIn(-1f, 1f)

internal enum class Page { Home, Drawer, Search, Widgets, Settings }

internal fun Page.canSwipeHome(gesture: Gesture): Boolean =
    when (this) {
        Page.Settings -> gesture == Gesture.Left || gesture == Gesture.Right
        Page.Widgets -> gesture == Gesture.Left
        Page.Drawer, Page.Search -> gesture == Gesture.Right
        Page.Home -> false
    }

internal fun swipeGesture(
    x: Float,
    y: Float,
    threshold: Float,
): Gesture? =
    when {
        -y > maxOf(threshold, abs(x)) -> Gesture.Up
        y > maxOf(threshold, abs(x)) -> Gesture.Down
        -x > maxOf(threshold, abs(y)) -> Gesture.Left
        x > maxOf(threshold, abs(y)) -> Gesture.Right
        else -> null
    }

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
    Up(Action.Recents),
    Down(Action.Notifications),
    Left(Action.Search),
    Right(Action.Widgets),
    DoubleTap(Action.Lock),
    Hold(Action.Settings),
}

internal fun opensShadeImmediately(
    gesture: Gesture,
    action: Action,
    xDp: Float,
    yDp: Float,
) = gesture == Gesture.Down && action == Action.Notifications && yDp >= 24f && yDp > abs(xDp)

internal fun commits(
    distance: Float,
    speed: Float,
    remaining: Float = 1f,
): Boolean = distance >= 16f && speed > -640f && (distance >= 64f * remaining.coerceIn(0f, 1f) || speed >= 640f)

private val Gesture.axis get() =
    when (this) {
        Gesture.Left -> Offset(-1f, 0f)
        Gesture.Right -> Offset(1f, 0f)
        Gesture.Up -> Offset(0f, -1f)
        else -> Offset(0f, 1f)
    }

private fun Offset.project(axis: Offset) = x * axis.x + y * axis.y

internal fun keyboardProgress(
    start: Int,
    current: Int,
    target: Int,
): Float = if (target == start) 1f else ((current - start).toFloat() / (target - start)).coerceIn(0f, 1f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Pages(
    page: Page,
    modifier: Modifier,
    action: (Gesture) -> Action,
    perform: (Action) -> Unit,
    home: () -> Unit,
    content: @Composable (Page) -> Unit,
) {
    val motion = motionEnabled()
    val ime = WindowInsets.ime
    val target = WindowInsets.imeAnimationTarget
    val densityAtComposition = LocalDensity.current
    val active by rememberUpdatedState(page)
    val mapping by rememberUpdatedState(action)
    val invokeAction by rememberUpdatedState(perform)
    val view = LocalView.current
    val haptics = remember(view) { GestureHaptics(view) }
    val feedback by rememberUpdatedState(LocalOptions.current.hapticsEnabled)
    var other by remember { mutableStateOf<Page?>(null) }
    var axis by remember { mutableStateOf(Offset.Zero) }
    var amount by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(0f) }

    var releaseId by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(page, dragging, other, releaseId, motion) {
        settled = false
        if (dragging) return@LaunchedEffect
        if (page != Page.Home && page != other) {
            other = page
            axis =
                when (page) {
                    Page.Drawer -> Gesture.Up.axis
                    Page.Widgets -> Gesture.Right.axis
                    Page.Settings -> Offset.Zero
                    else -> Gesture.Left.axis
                }
            amount = 0f
        }
        val goal = if (page == Page.Home) 0f else 1f
        if (!motion) {
            amount = goal
        } else if (amount != goal) {
            val generation = releaseId

            fun interrupted() = dragging || generation != releaseId || active != page

            // Start immediately even with a hardware keyboard. Once a matching IME
            // transition begins, hand the remaining distance to its inset updates.
            var handoff: Pair<Int, Int>? = null

            suspend fun settle(
                velocity: Float,
                followIme: Boolean,
            ) {
                AnimationState(amount, velocity).animateTo(goal, kyroSpring(visibilityThreshold = 0.001f)) {
                    if (interrupted()) {
                        cancelAnimation()
                        return@animateTo
                    }
                    amount = value.coerceIn(0f, 1f)
                    if (followIme) {
                        val bottom = ime.getBottom(densityAtComposition)
                        val end = target.getBottom(densityAtComposition)
                        if (if (goal == 1f) end > bottom else end < bottom) {
                            handoff = bottom to end
                            cancelAnimation()
                        }
                    }
                }
            }
            settle(settleVelocity(speed, goal), other == Page.Search)
            handoff?.let { (start, end) ->
                val from = amount
                // Some keyboards stop reporting insets or change target mid-flight.
                withTimeoutOrNull(500L) {
                    snapshotFlow { ime.getBottom(densityAtComposition) to target.getBottom(densityAtComposition) }
                        .first { (current, destination) ->
                            if (interrupted() || destination != end) return@first true
                            val fraction = keyboardProgress(start, current, end)
                            amount = from + (goal - from) * fraction
                            fraction == 1f
                        }
                }
                if (!interrupted() && amount != goal) settle(0f, false)
            }
            if (interrupted()) return@LaunchedEffect
        }
        settled = goal == 1f
        speed = 0f
        if (goal == 0f) other = null
    }

    // Child controls get first refusal. Lock the axis once and abandon multi-touch.
    Box(
        modifier
            .preferredFrameRate(if (dragging || (other != null && !settled)) FrameRateCategory.High else FrameRateCategory.Default)
            .pointerInput(motion) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val source = active
                    val returning = source != Page.Home
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var gesture: Gesture? = null
                    var released = false
                    var destination = Action.None
                    var start = amount
                    var original: Page? = null
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.singleOrNull() ?: break
                            if (change.id != down.id || change.isConsumed || active != source) break
                            val delta = change.position - down.position
                            if (gesture == null) {
                                if (!change.pressed) break
                                if (delta.getDistance() < viewConfiguration.touchSlop) continue
                                if (abs(abs(delta.x) - abs(delta.y)) < viewConfiguration.touchSlop / 2) continue
                                gesture = swipeGesture(delta.x, delta.y, viewConfiguration.touchSlop) ?: continue
                                if (returning) {
                                    if (!source.canSwipeHome(gesture)) break
                                    // A fade or opposite slide has no offset to carry into this dismissal.
                                    if (source == Page.Settings && axis != -gesture.axis) amount = 1f
                                    if (settled || amount == 1f) axis = -gesture.axis
                                    other = source
                                } else {
                                    destination = mapping(gesture)
                                    if (destination == Action.None) break
                                }
                                if (returning || destination.destination != null) {
                                    // Keep the signed offset when re-grabbing a closing page.
                                    original = other
                                    start = if (returning) amount else amount * axis.project(gesture.axis)
                                    if (!returning && amount > 0f && start == 0f) break
                                    speed = 0f
                                    dragging = true
                                }
                            }
                            change.consume()
                            if (opensShadeImmediately(gesture, destination, delta.x / density, delta.y / density) ||
                                (
                                    destination == Action.Recents && delta.project(gesture.axis) >= 32.dp.toPx() &&
                                        swipeGesture(delta.x, delta.y, viewConfiguration.touchSlop) == gesture
                                )
                            ) {
                                invokeAction(destination)
                                if (feedback) haptics.tick()
                                // awaitEachGesture waits for all pointers up, avoiding a second dispatch on release.
                                break
                            }
                            val distance = delta.project(gesture.axis)
                            val span = if (gesture.axis.x == 0f) size.height else size.width
                            if (dragging && motion) {
                                if (returning) {
                                    amount = dragProgress(start, -distance, span).coerceAtLeast(0f)
                                } else {
                                    val progress = dragProgress(start, distance, span)
                                    val previous = start < 0f && progress < 0f && original != null
                                    other = if (previous) original else destination.destination
                                    axis = if (previous) -gesture.axis else gesture.axis
                                    amount = if (previous) -progress else progress.coerceAtLeast(0f)
                                }
                            }
                            if (!change.pressed) {
                                released = true
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val velocity = tracker.calculateVelocity()
                                val release = Offset(velocity.x, velocity.y).project(gesture.axis) / density
                                if (dragging) {
                                    speed =
                                        (release * density / span.coerceAtLeast(1) * (if (returning) -1 else 1)).coerceIn(-6f, 6f)
                                }
                                // An interrupted spring needs only the remaining distance.
                                val remaining = if (returning) start else 1f - start
                                val travel = distance + minOf(start, 0f) * span
                                if (commits(travel / density, release, remaining)) {
                                    if (feedback) haptics.tick()
                                    if (returning) home() else invokeAction(destination)
                                }
                                break
                            }
                            tracker.addPosition(change.uptimeMillis, change.position)
                        }
                    } finally {
                        // Cancellation, a second pointer or a child taking over must not fling.
                        if (!released && dragging) speed = 0f
                        if (dragging) releaseId++
                        dragging = false
                    }
                }
            },
    ) {
        for (screen in Page.entries) {
            val isHome = screen == Page.Home
            // Dispose settled offscreen pages, including their effects and listeners.
            if (!pageVisible(screen, page, other, dragging, settled)) continue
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
                        .graphicsLayer {
                            clip = true
                            alpha = 1f
                            scaleX = 1f
                            scaleY = 1f
                            val offset = if (isHome) amount else amount - 1f
                            translationX = axis.x * offset * size.width
                            translationY = axis.y * offset * size.height
                            // Skip fully translated layers while a pointer holds an endpoint.
                            if (abs(offset) == 1f) alpha = 0f
                            // Settings opened without a swipe fades in from the center.
                            if (axis == Offset.Zero && other == Page.Settings) {
                                alpha = if (isHome) 1f - amount else amount
                                val scale = if (isHome) 1f else 0.96f + 0.04f * amount
                                scaleX = scale
                                scaleY = scale
                            }
                        }.then(shield)
                        .then(if (screen == Page.Settings) Modifier else Modifier.launcherPadding()),
                ) { content(screen) }
            }
        }
    }
}

internal fun pageVisible(
    screen: Page,
    page: Page,
    other: Page?,
    dragging: Boolean,
    settled: Boolean,
): Boolean = if (screen == Page.Home) page == Page.Home || dragging || !settled else screen == other
