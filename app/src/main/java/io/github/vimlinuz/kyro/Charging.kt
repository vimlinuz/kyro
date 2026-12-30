package io.github.vimlinuz.kyro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val chargingAnimation =
    Pick(
        "chargingAnimation",
        "Charging animation",
        "Off",
        listOf("Off", "Bolt", "Charge ring", "Ripple", "Flow", "Breathe", "Rise"),
        "battery power port",
    )

internal val chargingSize = Scale("chargingSize", "Charging animation size", 100, 50..150, "%")

internal fun Preferences.chargingScale(): Float {
    val percent = choice(chargingSize.key, chargingSize.default.toString()).toIntOrNull() ?: chargingSize.default
    return percent.coerceIn(chargingSize.range) / 100f
}

internal fun chargingPercent(
    status: Int,
    level: Int,
    scale: Int,
): Int? {
    if (status != BatteryManager.BATTERY_STATUS_CHARGING || scale <= 0 || level !in 0..scale) return null
    return (level * 100L / scale).toInt()
}

@Composable
internal fun BoxScope.ChargingIndicator(style: String) {
    if (style == chargingAnimation.default || !motionEnabled() || !LocalWindowInfo.current.isWindowFocused) return
    val context = LocalContext.current
    var level by remember { mutableStateOf<Int?>(null) }
    LifecycleResumeEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    level =
                        chargingPercent(
                            intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1),
                            intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                            intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
                        )
                }
            }
        // This sticky broadcast also reports a cable connected before Home became visible.
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onPauseOrDispose {
            context.unregisterReceiver(receiver)
            level = null
        }
    }
    level?.let { ChargingAnimation(style, it, Modifier.align(Alignment.BottomCenter)) }
}

@Composable
internal fun ChargingAnimation(
    style: String,
    percent: Int,
    modifier: Modifier,
) {
    val cycle = rememberInfiniteTransition(label = "Charging")
    val progress =
        cycle.animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "Port pulse",
        )
    val ink = LocalContentColor.current
    val scale = LocalOptions.current.chargingScale()
    Box(
        modifier
            .size(88.dp * scale, 36.dp * scale)
            .semantics { contentDescription = "Charging, $percent%" }
            .graphicsLayer()
            .drawWithCache {
                val unit = 1.dp.toPx() * scale
                val stroke = Stroke(1.6f * unit, cap = StrokeCap.Round)
                val port = Offset(size.width / 2, size.height - 3 * unit)
                val radius = 12 * unit
                val ringOrigin = Offset(size.width / 2, size.height / 2) - Offset(radius, radius)
                val ringSize = Size(radius * 2, radius * 2)
                val tip =
                    if (style == "Charge ring") {
                        val angle = percent * (2 * PI / 100)
                        Offset(size.width / 2 + radius * sin(angle).toFloat(), size.height / 2 - radius * cos(angle).toFloat())
                    } else {
                        Offset.Zero
                    }
                onDrawBehind {
                    if (style == "Bolt") return@onDrawBehind
                    val t = progress.value
                    when (style) {
                        "Breathe" -> {
                            val pulse = sin(PI * t).toFloat()
                            val half = Offset((8 + 20 * pulse * pulse) * unit, 0f)
                            val middle = port - Offset(0f, 5 * unit)
                            drawLine(ink, middle - half, middle + half, 2 * unit, StrokeCap.Round, alpha = 0.45f + 0.55f * pulse)
                        }

                        "Rise" -> {
                            repeat(2) { i ->
                                val phase = (t + i * 0.5f) % 1f
                                val peak = port - Offset(0f, (6 + phase * 24) * unit)
                                val opacity = sin(PI * phase).toFloat()
                                for (side in -1..1 step 2) {
                                    val end = peak + Offset(side * 7 * unit, 5 * unit)
                                    drawLine(ink, peak, end, stroke.width, StrokeCap.Round, alpha = opacity)
                                }
                            }
                        }

                        "Charge ring" -> {
                            drawCircle(ink, radius, alpha = 0.35f, style = stroke)
                            drawArc(ink, -90f, percent * 3.6f, false, ringOrigin, ringSize, style = stroke)
                            val pulse = sin(PI * t).toFloat()
                            drawCircle(ink, (1.3f + 1.2f * pulse * pulse) * unit, tip)
                        }

                        "Ripple" -> {
                            repeat(3) { i ->
                                val phase = (t + i / 3f) % 1f
                                val r = (3 + 28 * phase) * unit
                                drawArc(
                                    ink,
                                    192f,
                                    156f,
                                    false,
                                    port - Offset(r, r),
                                    Size(2 * r, 2 * r),
                                    alpha = sin(PI * phase).toFloat() * (1 - phase),
                                    style = stroke,
                                )
                            }
                        }

                        "Flow" -> {
                            for (lane in -1..1) {
                                repeat(3) { i ->
                                    val phase = (t + i / 3f + (lane + 1) * 0.13f) % 1f
                                    val point = port + Offset(lane * (4 + phase * 10) * unit, -30 * phase * unit)
                                    drawCircle(ink, 1.6f * unit, point, alpha = sin(PI * phase).toFloat())
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (style == "Bolt") {
            Icon(
                painterResource(R.drawable.bolt),
                null,
                Modifier.size(24.dp * scale).graphicsLayer {
                    val pulse = sin(PI * progress.value).toFloat()
                    alpha = 0.46f + 0.54f * pulse
                    translationY = (0.5f - pulse) * 6.dp.toPx() * scale
                },
            )
        }
    }
}
