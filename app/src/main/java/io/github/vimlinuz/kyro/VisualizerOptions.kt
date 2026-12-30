package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey

internal enum class VisualStyle { Off, Equalizer, Waveform, Spectrum, Circular, Dots, Mirror, Minimal }

internal enum class VisualPosition(
    val label: String,
) {
    Auto("Automatic"),
    Replace("Replace seek bar"),
    Above("Above controls"),
    Ring("Around artwork"),
    Beside("Beside song title"),
}

internal data class VisualOptions(
    val style: VisualStyle,
    val position: VisualPosition,
    val height: Int,
    val sensitivity: Float,
    val intensity: Float,
    val artworkColor: Boolean,
    val reactive: Boolean,
) {
    val enabled get() = style != VisualStyle.Off
}

internal class VisualSettings(
    prefix: String,
) {
    val style =
        Pick(
            prefix + "VisualStyle",
            "Visualizer style",
            "Off",
            VisualStyle.entries.map { it.name },
            "music waveform spectrum equalizer circular dots mirror minimal",
        )
    val placement = Pick(prefix + "VisualPosition", "Visualizer placement", "Automatic", VisualPosition.entries.map { it.label })
    val height = Scale(prefix + "VisualHeight", "Visualizer height", 32, 16..56, "dp")
    val sensitivity = Scale(prefix + "VisualGain", "Sensitivity", 100, 25..200, "%")
    val intensity = Scale(prefix + "VisualMotion", "Animation intensity", 75, 10..100, "%")
    val tint = Toggle(booleanPreferencesKey(prefix + "VisualTint"), "Artwork color for visualizer", false)
    val reactive = Toggle(booleanPreferencesKey(prefix + "VisualReactive"), "Audio-reactive mode", false)
    val settings = listOf(style, reactive, placement, height, sensitivity, intensity, tint)

    fun read(
        values: Preferences,
        image: Boolean,
        text: Boolean,
    ): VisualOptions {
        fun Scale.number() = (values.choice(key, "").toIntOrNull() ?: default).coerceIn(range)
        val selected = values.choice(style.key, style.default)
        val shape = VisualStyle.entries.firstOrNull { it.name == selected } ?: VisualStyle.Off
        val requested = values.choice(placement.key, placement.default)
        val position =
            when (val choice = VisualPosition.entries.firstOrNull { it.label == requested }) {
                null, VisualPosition.Auto -> {
                    when (shape) {
                        VisualStyle.Circular -> VisualPosition.Ring
                        VisualStyle.Minimal -> VisualPosition.Beside
                        else -> VisualPosition.Above
                    }
                }

                else -> {
                    choice
                }
            }
        val available =
            when (position) {
                VisualPosition.Ring -> image
                VisualPosition.Beside -> text
                else -> true
            }
        return VisualOptions(
            shape,
            if (available) position else VisualPosition.Above,
            height.number(),
            sensitivity.number() / 100f,
            intensity.number() / 100f,
            values[tint.key] == true,
            values[reactive.key] == true,
        )
    }
}
