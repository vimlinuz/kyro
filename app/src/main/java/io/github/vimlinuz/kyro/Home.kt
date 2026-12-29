package io.github.vimlinuz.kyro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

internal val mono = FontFamily(Font(R.font.jetbrains_mono))

@Composable
internal fun Home(
    use24: Boolean,
    media: Media?,
    hideIdle: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val prefs = LocalOptions.current
        val alignment =
            when (prefs.choice("alignment", "Center")) {
                "Start" -> Alignment.Start;
                "End" -> Alignment.End;
                else -> Alignment.CenterHorizontally
            }
        val scale =
            (maxHeight.value / 620f / LocalDensity.current.fontScale)
                .coerceIn(0.45f, (prefs.choice("clockSize", "80").toIntOrNull() ?: 80).coerceIn(56, 112) / 80f)
        if (maxWidth > maxHeight && maxWidth >= 480.dp) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Clock(scale, use24) }
                Music(media, hideIdle)
            }
            return@BoxWithConstraints
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp)
                .padding(top = ((maxHeight - (280 + 160 * scale).dp * LocalDensity.current.fontScale) * 0.45f).coerceAtLeast(0.dp)),
            horizontalAlignment = alignment,
        ) {
            Clock(scale, use24)
            Music(media, hideIdle)
        }
    }
}

@Composable
internal fun Clock(
    scale: Float,
    use24: Boolean,
    stacked: Boolean = true,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LifecycleStartEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    now = LocalDateTime.now()
                }
            }
        val filter =
            IntentFilter(Intent.ACTION_TIME_TICK).apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
        context.registerReceiver(receiver, filter)
        now = LocalDateTime.now()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    val time = now.format(DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "hh:mm", locale))
    Text(
        if (stacked) time.replace(':', '\n') else time,
        Modifier.clearAndSetSemantics { contentDescription = time },
        fontFamily = LocalOptions.current.font("clockFont"),
        fontSize = (80 * scale).sp,
        lineHeight = (82 * scale).sp,
        letterSpacing = (-1.5).sp,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
        now.format(DateTimeFormatter.ofPattern("EEEE · dd MMM", locale)),
        Modifier.padding(top = 12.dp),
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
