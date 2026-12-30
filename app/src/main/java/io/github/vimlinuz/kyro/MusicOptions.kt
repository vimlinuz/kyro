package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

internal enum class MusicPreset { Minimal, Compact, Standard, Detailed }

internal enum class MusicPage(
    val label: String,
    prefix: String,
) {
    Home("Home", "home"),
    Widgets("Widgets", "widget"),
    ;

    val enabled = Toggle(if (prefix == "home") booleanPreferencesKey("homeMusic") else widgetMusic, "Show music widget")
    val inline = Toggle(booleanPreferencesKey(prefix + "Inline"), "Single row", false)
    val image = Pick(prefix + "Image", "Artwork", "Album artwork", listOf("Album artwork", "App icon", "None"))
    val title = Toggle(booleanPreferencesKey(prefix + "Title"), "Song title")
    val artist = Toggle(booleanPreferencesKey(prefix + "Artist"), "Artist name")
    val bar = Toggle(if (prefix == "home") homeProgress else widgetProgress, "Seek bar", false)
    val times = Toggle(if (prefix == "home") homeTimes else widgetTimes, "Playback timestamps", false)
    val skip = Toggle(booleanPreferencesKey(prefix + "Skip"), "Previous and next")
    val play = Toggle(booleanPreferencesKey(prefix + "Play"), "Play and pause")
    val tint = Toggle(if (prefix == "home") artworkColor else booleanPreferencesKey("widgetArtworkColor"), "Use artwork colors", false)
    val hide = Toggle(if (prefix == "home") hideMusic else booleanPreferencesKey("widgetHideIdle"), "Hide without a session")
    val swipe = Toggle(booleanPreferencesKey(prefix + "Swipe"), "Swipe artwork to skip")
    val tap = Toggle(booleanPreferencesKey(prefix + "Tap"), "Tap to open music app")
    val settings = listOf(enabled, inline, image, title, artist, bar, times, skip, play, tint, hide, swipe, tap)

    fun read(values: Preferences): MusicOptions {
        fun Toggle.checked() = values[key] ?: default
        return MusicOptions(
            enabled.checked(),
            inline.checked(),
            values.choice(image.key, image.default),
            title.checked(),
            artist.checked(),
            bar.checked(),
            times.checked(),
            skip.checked(),
            play.checked(),
            tint.checked(),
            hide.checked(),
            swipe.checked(),
            tap.checked(),
        )
    }

    fun reset(values: MutablePreferences) {
        settings.filterIsInstance<Toggle>().forEach { values.remove(it.key) }
        values.remove(stringPreferencesKey(image.key))
    }

    // Presets change layout only. Keep gesture, color and visibility choices.
    fun applyPreset(
        values: MutablePreferences,
        preset: MusicPreset,
    ) {
        val minimal = preset == MusicPreset.Minimal
        values[inline.key] = minimal
        values[stringPreferencesKey(image.key)] = if (minimal) "App icon" else image.default
        for (toggle in listOf(title, artist, skip, play)) values.remove(toggle.key)
        values[bar.key] = preset == MusicPreset.Standard || preset == MusicPreset.Detailed
        values[times.key] = preset == MusicPreset.Detailed
    }
}

internal data class MusicOptions(
    val enabled: Boolean,
    val inline: Boolean,
    val image: String,
    val title: Boolean,
    val artist: Boolean,
    val bar: Boolean,
    val times: Boolean,
    val skip: Boolean,
    val play: Boolean,
    val tint: Boolean,
    val hide: Boolean,
    val swipe: Boolean,
    val tap: Boolean,
) {
    val header get() = image != "None" || title || artist
    val controls get() = play || skip
    val visible get() = enabled && (header || controls || bar || times)
    val preset: MusicPreset?
        get() =
            when {
                !title || !artist || !skip || !play -> null
                inline && image == "App icon" && !bar && !times -> MusicPreset.Minimal
                inline || image != "Album artwork" -> null
                bar && times -> MusicPreset.Detailed
                bar -> MusicPreset.Standard
                !times -> MusicPreset.Compact
                else -> null
            }
}
