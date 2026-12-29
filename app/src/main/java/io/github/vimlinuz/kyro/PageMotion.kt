package io.github.vimlinuz.kyro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

internal enum class Page { Home, Drawer, Search, Widgets, Settings }

internal val Page.homeSwipeDirection: Int
    get() = if (this == Page.Widgets) -1 else 1

private val reveal = CubicBezierEasing(0.2f, 0f, 0f, 1f)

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

@Composable
internal fun Modifier.pageSwipe(
    page: Page,
    onDown: () -> Unit = {},
    open: (Page) -> Unit,
): Modifier {
    var drag by remember { mutableStateOf(Offset.Zero) }
    return pointerInput(page) {
        coroutineScope {
            var recovery: Job? = null

            fun settle() {
                if (drag == Offset.Zero) return
                val released = drag
                recovery =
                    launch {
                        animate(1f, 0f, animationSpec = tween(160, easing = reveal)) { fraction, _ -> drag = released * fraction }
                    }
            }

            fun start() {
                recovery?.cancel()
                drag = Offset.Zero
            }
            if (page != Page.Home) {
                detectHorizontalDragGestures(
                    onDragStart = { start() },
                    onDragCancel = { settle() },
                    onDragEnd = {
                        if (drag.x * page.homeSwipeDirection > 48.dp.toPx()) open(Page.Home) else settle()
                    },
                ) { _, amount -> drag += Offset(amount, 0f) }
            } else {
                detectDragGestures(
                    onDragStart = { start() },
                    onDragCancel = { settle() },
                    onDragEnd = {
                        val threshold = 48.dp.toPx()
                        if (isSwipeDown(drag.x, drag.y, threshold)) onDown()
                        swipePage(drag.x, drag.y, threshold)?.let(open) ?: settle()
                    },
                ) { change, amount ->
                    change.consume()
                    drag += amount
                }
            }
        }
    }.graphicsLayer {
        val delta = drag
        val factor = 0.35f / (1f + delta.getDistance() / 120.dp.toPx())
        translationX = if (page == Page.Home || delta.x * page.homeSwipeDirection > 0f) delta.x * factor else 0f
        translationY = delta.y.coerceAtMost(0f) * factor
    }
}

internal fun isSwipeDown(
    x: Float,
    y: Float,
    threshold: Float,
) = y > maxOf(threshold, abs(x))

// Animate the layer directly so motion doesn't remeasure the list or blend a full-screen texture.
@Composable
internal fun Pages(
    page: Page,
    modifier: Modifier,
    swipeBack: Boolean,
    content: @Composable (Page) -> Unit,
) {
    val pages = updateTransition(page, label = "Page")
    val returning = page == Page.Home
    val other = if (returning) pages.currentState else page
    val direction =
        if (returning && swipeBack) {
            IntOffset(other.homeSwipeDirection, 0)
        } else {
            when (other) {
                Page.Drawer -> IntOffset(0, 1)
                Page.Search -> IntOffset(1, 0)
                Page.Widgets -> IntOffset(-1, 0)
                else -> IntOffset.Zero
            }
        }
    Box(modifier) {
        for (screen in Page.entries) {
            pages.AnimatedVisibility(
                visible = { it == screen },
                enter = EnterTransition.None,
                exit = ExitTransition.None,
            ) {
                val fraction by transition.animateFloat(
                    transitionSpec = { tween(if (targetState == EnterExitState.Visible) 220 else 160, easing = reveal) },
                    label = "Visibility",
                ) { if (it == EnterExitState.Visible) 1f else 0f }
                Box(
                    Modifier.graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        alpha = fraction
                        val distance = (1f - fraction) * size.minDimension / if (screen == Page.Home) -16f else 6f
                        translationX = direction.x * distance
                        translationY = direction.y * distance
                    },
                ) {
                    content(screen)
                }
            }
        }
    }
}
