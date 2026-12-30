package io.github.vimlinuz.kyro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun visualMotionAllowed(): Boolean {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(context) {
        val power = context.getSystemService(PowerManager::class.java)

        fun refresh() {
            allowed = power?.isInteractive == true && !power.isPowerSaveMode
        }
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) = refresh()
            }
        context.registerReceiver(
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED).apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            },
        )
        refresh()
        onPauseOrDispose {
            allowed = false
            context.unregisterReceiver(receiver)
        }
    }
    return allowed
}

@Composable
internal fun MusicVisualizer(
    options: VisualOptions,
    active: Boolean,
    accent: Color,
    modifier: Modifier,
) {
    var visible by remember { mutableStateOf(false) }
    val running = active && visible && motionEnabled() && LocalWindowInfo.current.isWindowFocused && visualMotionAllowed()
    val style = options.style
    val ring = options.position == VisualPosition.Ring
    val small = options.position == VisualPosition.Beside
    val count =
        when {
            style == VisualStyle.Minimal -> 5
            small -> 9
            style == VisualStyle.Spectrum -> 56
            style == VisualStyle.Dots -> 20
            else -> 32
        }
    val ink = if (options.artworkColor) accent else MaterialTheme.colorScheme.onSurface
    val levels = remember(count) { FloatArray(count) }
    var frame by remember { mutableIntStateOf(0) }
    if (running) {
        val context = LocalContext.current
        LaunchedEffect(levels, options.reactive, style) {
            if (options.reactive) {
                captureLevels(context, count, style == VisualStyle.Waveform) { samples ->
                    samples.copyInto(levels)
                    frame++
                }
            }
            while (true) {
                val time = android.os.SystemClock.uptimeMillis() % 60000 * 0.001f
                for (i in levels.indices) {
                    levels[i] = 0.48f + 0.28f * sin(time * 4.4f + i * 0.54f) + 0.2f * sin(time * 7.1f - i * 0.29f)
                }
                frame++
                delay(34)
            }
        }
    }
    Box(
        modifier.onVisibilityChanged(minFractionVisible = 0.01f) { visible = it }.graphicsLayer().drawWithCache {
            val path = Path()
            val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
            val radial = ring || style == VisualStyle.Circular
            val radius = size.minDimension / 2 - 1.dp.toPx()
            val inner = if (ring) 26.dp.toPx() else radius * 0.48f
            val width = if (style == VisualStyle.Minimal) minOf(size.width, 36.dp.toPx()) else size.width
            val step = width / count
            val thickness = minOf(4.dp.toPx(), step * 0.55f)
            val spokes =
                if (radial) {
                    Array(count) { i ->
                        val angle = 2 * PI * i / count - PI / 2
                        Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    }
                } else {
                    null
                }
            onDrawBehind {
                @Suppress("UNUSED_EXPRESSION")
                frame
                path.rewind()
                var last = Offset.Zero
                for (i in levels.indices) {
                    val level =
                        when {
                            !running -> if (style == VisualStyle.Waveform) 0.5f else 0f
                            style == VisualStyle.Waveform -> ((levels[i] - 0.5f) * options.sensitivity + 0.5f).coerceIn(0f, 1f)
                            else -> (levels[i] * options.sensitivity).coerceIn(0f, 1f)
                        }
                    val amplitude = 0.08f + level * options.intensity * 0.92f
                    val x = center.x - width / 2 + step * (i + 0.5f)
                    if (spokes != null) {
                        val vector = spokes[i]
                        val end = center + vector * (inner + (radius - inner) * amplitude)
                        when (style) {
                            VisualStyle.Dots -> drawCircle(ink, 1.5.dp.toPx(), end)
                            VisualStyle.Waveform -> if (i == 0) path.moveTo(end.x, end.y) else path.lineTo(end.x, end.y)
                            else -> drawLine(ink, center + vector * inner, end, 1.5.dp.toPx(), StrokeCap.Round)
                        }
                        continue
                    }
                    val half = (size.height - 4.dp.toPx()) / 2
                    val h = amplitude * half
                    when (style) {
                        VisualStyle.Waveform -> {
                            val point = Offset(x, center.y + (level - 0.5f) * 2 * half * options.intensity)
                            if (i == 0) {
                                path.moveTo(point.x, point.y)
                            } else {
                                path.quadraticTo(last.x, last.y, (last.x + x) / 2, (last.y + point.y) / 2)
                            }
                            last = point
                        }

                        VisualStyle.Dots -> {
                            drawCircle(
                                ink,
                                minOf(step * 0.42f, 2.dp.toPx()) * (0.6f + amplitude),
                                Offset(x, center.y + half * 0.75f - h * 1.5f),
                            )
                        }

                        VisualStyle.Mirror, VisualStyle.Minimal -> {
                            drawLine(ink, Offset(x, center.y - h), Offset(x, center.y + h), thickness, StrokeCap.Round)
                        }

                        else -> {
                            val base = center.y + half
                            drawLine(
                                ink,
                                Offset(x, base),
                                Offset(x, base - 2 * h),
                                if (style == VisualStyle.Spectrum) thickness / 2 else thickness,
                                StrokeCap.Round,
                            )
                        }
                    }
                }
                if (style == VisualStyle.Waveform) {
                    if (radial) path.close() else path.lineTo(last.x, last.y)
                    drawPath(path, ink, style = stroke)
                }
            }
        },
    )
}
