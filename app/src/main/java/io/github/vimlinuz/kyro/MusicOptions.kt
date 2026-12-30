package io.github.vimlinuz.kyro

import android.media.session.PlaybackState
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

internal enum class MusicAction(
    val label: String,
) {
    Open("Open music app"),
    Switch("Switch music player"),
    Toggle("Play or pause"),
    Previous("Previous track"),
    Next("Next track"),
    Off("Off"),
    ;

    fun supported(
        actions: Long,
        playing: Boolean,
        sessions: Int,
    ): Boolean =
        when (this) {
            Open -> {
                true
            }

            Switch -> {
                sessions > 1
            }

            Toggle -> {
                val toggle = if (playing) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
                actions and (toggle or PlaybackState.ACTION_PLAY_PAUSE) != 0L
            }

            Previous -> {
                actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L
            }

            Next -> {
                actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L
            }

            Off -> {
                false
            }
        }
}

internal enum class MusicPreset { Minimal, Compact, Standard, Detailed }

internal val linkMusic = Toggle(booleanPreferencesKey("linkWidgetMusic"), "Use Home settings", false)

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

    // Keep the old switches readable for existing installs and backups.
    val legacyTap = booleanPreferencesKey(prefix + "Tap")
    val legacySwipe = booleanPreferencesKey(prefix + "Swipe")
    private val actions = MusicAction.entries.map { it.label }
    val tap = Pick(prefix + "MusicTap", "Tap", MusicAction.Open.label, actions, "gesture artwork")
    val hold = Pick(prefix + "MusicHold", "Long press", MusicAction.Switch.label, actions, "gesture artwork")
    val left = Pick(prefix + "MusicLeft", "Swipe left", MusicAction.Next.label, actions, "gesture artwork")
    val right = Pick(prefix + "MusicRight", "Swipe right", MusicAction.Previous.label, actions, "gesture artwork")
    val gestures = listOf(tap, hold, left, right)
    val visibility = listOfNotNull(enabled, hide, linkMusic.takeIf { prefix == "widget" })
    val visual = VisualSettings(prefix)
    val settings = visibility + listOf(inline, image, title, artist, bar, times, skip, play, tint) + gestures + visual.settings

    fun action(
        setting: Pick,
        values: Preferences,
    ): MusicAction {
        val fallback =
            when {
                setting == tap && values[legacyTap] == false -> MusicAction.Off.label
                (setting == left || setting == right) && values[legacySwipe] == false -> MusicAction.Off.label
                else -> setting.default
            }
        val choice = values.choice(setting.key, fallback)
        return MusicAction.entries.firstOrNull { it.label == choice } ?: MusicAction.Off
    }

    fun read(values: Preferences): MusicOptions {
        fun Toggle.checked() = values[key] ?: default
        if (this == Widgets && values[linkMusic.key] == true) {
            return Home.read(values).copy(enabled = enabled.checked(), hide = hide.checked())
        }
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
            action(tap, values),
            action(hold, values),
            action(left, values),
            action(right, values),
            visual.read(values, values.choice(image.key, image.default) != "None", title.checked() || artist.checked()),
        )
    }

    fun reset(values: MutablePreferences) {
        settings.filterIsInstance<Toggle>().forEach { values.remove(it.key) }
        settings.filterIsInstance<Pick>().forEach { values.remove(stringPreferencesKey(it.key)) }
        settings.filterIsInstance<Scale>().forEach { values.remove(stringPreferencesKey(it.key)) }
        values.remove(legacyTap)
        values.remove(legacySwipe)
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
    val tap: MusicAction,
    val hold: MusicAction,
    val left: MusicAction,
    val right: MusicAction,
    val visual: VisualOptions,
) {
    val header get() = image != "None" || title || artist
    val controls get() = play || skip
    val seek get() = bar && !(visual.enabled && visual.position == VisualPosition.Replace)
    val visible get() = enabled && (header || controls || bar || times || visual.enabled)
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
