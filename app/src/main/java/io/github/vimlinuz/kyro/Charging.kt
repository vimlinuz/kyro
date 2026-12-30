package io.github.vimlinuz.kyro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect

internal val chargingAnimation =
    Pick("chargingAnimation", "Charging animation", "Off", listOf("Off", "Bolt", "Charge ring", "Ripple"), "battery power")

@Composable
internal fun BoxScope.ChargingIndicator(style: String) {
    if (style == chargingAnimation.default || !motionEnabled()) return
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
                        if (intent.action == BatteryManager.ACTION_CHARGING) {
                            context
                                .getSystemService(BatteryManager::class.java)
                                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                                ?.takeIf { it in 0..100 }
                        } else {
                            null
                        }
                }
            }
        context.registerReceiver(
            receiver,
            IntentFilter(BatteryManager.ACTION_CHARGING).apply {
                addAction(BatteryManager.ACTION_DISCHARGING)
            },
        )
        onPauseOrDispose {
            context.unregisterReceiver(receiver)
            level = null
        }
    }
    level?.let { percent ->
        ChargingAnimation(style, percent, Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)) { level = null }
    }
}

@Composable
internal fun ChargingAnimation(
    style: String,
    percent: Int,
    modifier: Modifier,
    finished: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(2000, easing = LinearEasing))
        finished()
    }
    Box(
        modifier
            .size(80.dp)
            .graphicsLayer {
                val t = progress.value
                alpha = minOf(t / 0.12f, (1f - t) / 0.2f, 1f)
                if (style == "Bolt") translationY = 20.dp.toPx() * (1f - alpha)
            }.background(Color.Black.copy(alpha = 0.88f), CircleShape)
            .drawWithCache {
                val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    val t = progress.value
                    when (style) {
                        "Charge ring" -> {
                            drawCircle(Color.White.copy(alpha = 0.2f), style = stroke)
                            drawArc(Color.White, -90f, 3.6f * percent * (t / 0.52f).coerceAtMost(1f), false, style = stroke)
                        }

                        "Ripple" -> {
                            repeat(2) { index ->
                                val phase = ((t - index * 0.22f) / 0.75f).coerceIn(0f, 1f)
                                drawCircle(
                                    Color.White,
                                    size.minDimension * (0.35f + 0.15f * phase),
                                    alpha = if (phase == 0f) 0f else 1f - phase,
                                    style = stroke,
                                )
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (style == "Bolt") Icon(painterResource(R.drawable.bolt), "Charging", tint = Color.White)
            Text("$percent%", color = Color.White, fontSize = 16.sp, fontFamily = mono)
        }
    }
}
