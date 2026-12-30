package io.github.vimlinuz.kyro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.LifecycleStartEffect
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

internal val mono = FontFamily(Font(R.font.jetbrains_mono))

@Composable
internal fun Home(
    use24: Boolean,
    media: Players,
    active: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = BiasAlignment(0f, LocalOptions.current.bias())) {
        val prefs = LocalOptions.current
        val portSpace =
            if (prefs.choice(chargingAnimation.key, chargingAnimation.default) != chargingAnimation.default &&
                motionEnabled()
            ) {
                24.dp * prefs.chargingScale()
            } else {
                0.dp
            }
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
                Modifier.animateContentSize(spring(dampingRatio = 1f, stiffness = 480f)),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement
                        .spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Clock(scale, use24) }
                Music(media, active)
            }
            return@BoxWithConstraints
        }
        Column(
            Modifier
                .fillMaxWidth()
                .animateContentSize(spring(dampingRatio = 1f, stiffness = 480f))
                .padding(horizontal = 28.dp, vertical = 12.dp)
                .padding(top = if (prefs.bias() == 0f) portSpace else 0.dp, bottom = portSpace),
            horizontalAlignment = alignment,
        ) {
            Clock(scale, use24)
            Music(media, active)
        }
    }
}

@Composable
private fun Modifier.clockAction(
    onClickLabel: String,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val opacity =
        animateFloatAsState(
            when {
                pressed -> 0.74f
                focused -> 0.85f
                else -> 1f
            },
            kyroSpring(1800f),
            label = "Clock feedback",
        )
    return graphicsLayer { alpha = opacity.value }.combinedClickable(
        interactionSource = interactions,
        indication = null,
        onClickLabel = onClickLabel,
        onLongClickLabel = onLongClickLabel,
        onLongClick = onLongClick,
        onClick = onClick,
    )
}

@Composable
internal fun Clock(
    scale: Float,
    use24: Boolean,
    widgets: Boolean = false,
    preview: Boolean = false,
) {
    val options = LocalOptions.current
    val stacked = !widgets || options.choice("widgetLayout", "Inline") == "Stacked"
    val showTime = !widgets || options[widgetClock] != false
    val pattern = if (widgets) options.widgetDatePattern() else options.choice("date", "EEEE · dd MMM")
    val showDate = pattern != "Hidden" && (!widgets || options[widgetDate] != false)
    if (!showTime && !showDate) return
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LifecycleStartEffect(context, showTime) {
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
            IntentFilter(if (showTime) Intent.ACTION_TIME_TICK else Intent.ACTION_DATE_CHANGED).apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
        context.registerReceiver(receiver, filter)
        now = LocalDateTime.now()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    if (showTime) {
        val time = now.format(DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "hh:mm", locale))
        Text(
            if (stacked) time.replace(':', '\n') else time,
            Modifier
                .then(
                    if (preview) {
                        Modifier
                    } else {
                        Modifier.clockAction(
                            onClickLabel = "Open alarms",
                            onClick = { context.openExternal(Intent(AlarmClock.ACTION_SHOW_ALARMS)) },
                            onLongClickLabel = "Open timers",
                            onLongClick = { context.openExternal(Intent(AlarmClock.ACTION_SHOW_TIMERS)) },
                        )
                    },
                ).clearAndSetSemantics { contentDescription = time },
            fontFamily = if (widgets) options.widgetClockFont() else options.font("clockFont"),
            fontSize = (80 * scale).sp,
            lineHeight = 1.025.em,
            maxLines = if (stacked) 2 else 1,
            autoSize = if (widgets) TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = (80 * scale).sp, stepSize = 1.sp) else null,
            letterSpacing = (-1.5).sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
    if (!showDate) return
    val dateAction =
        if (preview) {
            Modifier
        } else {
            Modifier.clockAction(onClickLabel = "Open calendar") {
                val today =
                    CalendarContract.CONTENT_URI
                        .buildUpon()
                        .appendPath("time")
                        .appendPath(System.currentTimeMillis().toString())
                        .build()
                context.openExternal(Intent(Intent.ACTION_VIEW, today))
            }
        }
    Text(
        formatDate(now, pattern, locale),
        dateAction.padding(
            top =
                if (!showTime) {
                    0.dp
                } else if (preview) {
                    2.dp
                } else {
                    12.dp
                },
        ),
        fontWeight = FontWeight.Medium,
        fontSize = if (preview) 11.sp else 16.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

internal fun formatDate(
    now: LocalDateTime,
    pattern: String,
    locale: java.util.Locale,
): String = runCatching { now.format(DateTimeFormatter.ofPattern(pattern, locale)) }.getOrDefault(now.toLocalDate().toString())

private fun Preferences.bias() =
    when (choice("position", "Center")) {
        "Top" -> -0.95f
        "Upper" -> -0.5f
        "Lower" -> 0.5f
        "Bottom" -> 0.95f
        else -> 0f
    }

@Composable
internal fun HomePreview(values: Preferences) {
    val horizontal =
        when (values.choice("alignment", "Center")) {
            "Start" -> -1f
            "End" -> 1f
            else -> 0f
        }
    androidx.compose.foundation.layout
        .Box(
            Modifier.fillMaxWidth().height(176.dp).padding(horizontal = 28.dp),
            contentAlignment = BiasAlignment(horizontal, values.bias()),
        ) {
            Column(horizontalAlignment = BiasAlignment.Horizontal(horizontal)) {
                Clock((values.choice("clockSize", "80").toIntOrNull() ?: 80) / 200f, values[twentyFour] != false, preview = true)
            }
        }
}
