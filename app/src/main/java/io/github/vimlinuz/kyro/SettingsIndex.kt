package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.Preferences

internal enum class Section(
    val title: String,
    val group: String,
    val icon: Int,
    val keywords: String = "",
) {
    Home("Home screen", "Appearance", R.drawable.settings_home),
    Drawer("App drawer", "Appearance", R.drawable.settings_grid),
    Gestures("Gestures", "Interaction", R.drawable.settings_gestures),
    Search(
        "Search and history",
        "Interaction",
        R.drawable.settings_search,
        "contacts providers app actions shortcuts order system settings clear usage history recent frequent apps " +
            "prefixes tags files folder quick actions calculator web",
    ),
    Clock("Clock and date", "Components", R.drawable.settings_clock),
    Music("Music", "Components", R.drawable.settings_music, "layout presets compact minimal standard detailed progress"),
    Notifications("Notifications", "Components", R.drawable.settings_notifications),
    Widgets("Widgets", "Components", R.drawable.settings_widgets),
    Manage("Manage apps", "General", R.drawable.settings_apps, "hide hidden show restore search aliases"),
    Backup("Backup and restore", "General", R.drawable.settings_backup, "export import settings file"),
    Setup("Setup and permissions", "General", R.drawable.settings_access, "default launcher notification access accessibility permissions"),
}

internal sealed class Setting(
    val title: String,
    val terms: String = "",
)

internal class Toggle(
    val key: Preferences.Key<Boolean>,
    title: String,
    val default: Boolean = true,
) : Setting(title)

internal class Pick(
    val key: String,
    title: String,
    val default: String,
    val options: List<String>,
    terms: String = "",
) : Setting(title, terms)

internal class Scale(
    val key: String,
    title: String,
    val default: Int,
    val range: IntRange,
    val unit: String,
) : Setting(title)

internal val railSide = Pick("rail", "Alphabet edge", "Both", listOf("Both", "Left", "Right", "Off"), "rail")
internal val railHeight = Scale("railHeight", "Alphabet rail height", 100, 50..100, "%")

// Search stays complete even when a parent control currently hides its details.
internal fun Setting.prerequisite(values: Preferences): Setting? =
    when (this) {
        chargingSize -> chargingAnimation.takeIf { values.choice(it.key, it.default) == it.default }
        railHeight -> railSide.takeIf { values.choice(it.key, it.default) == "Off" }
        notificationActions, dismissal -> previews.takeUnless { values[it.key] == true }
        else -> null
    }

internal object AddWidget : Setting("Add widget")

internal class DateEditor(
    val key: String,
) : Setting("Custom date format")

internal class FontImport(
    val key: String,
) : Setting("Import font", "typeface ttf otf")

internal fun settingsIndex(sdk: Int): Map<Section, List<Setting>> {
    val fonts = listOf("System", "Mono", "Serif")
    val actions = Action.entries.map { it.name }
    return mapOf(
        Section.Home to
            buildList {
                add(Pick("position", "Content position", "Center", listOf("Top", "Upper", "Center", "Lower", "Bottom")))
                add(Scale("dim", "Wallpaper dimming", 64, 0..100, "%"))
                add(Toggle(status, "Show status bar"))
                add(Toggle(immersive, "Immersive home", false))
                add(chargingAnimation)
                add(chargingSize)
                if (sdk >= 31) add(Toggle(accent, "System accent color", false))
            },
        Section.Drawer to
            buildList {
                add(Scale("icons", "Icon size", 32, 24..48, "dp"))
                add(Scale("text", "App label size", 17, 14..22, "sp"))
                add(Pick("spacing", "Row height", "Auto", listOf("Auto", "48", "56", "64", "72"), "spacing"))
                add(railSide)
                add(railHeight)
                add(Pick("font", "App typeface", "System", fonts, "font"))
                add(FontImport("font"))
                if (sdk >= 33) add(Toggle(adaptive, "Use themed icon masks"))
            },
        Section.Gestures to
            buildList {
                Gesture.entries.forEach { gesture ->
                    val title =
                        when (gesture) {
                            Gesture.Hold -> "Long press"
                            Gesture.DoubleTap -> "Double tap"
                            else -> "Swipe " + gesture.name.lowercase()
                        }
                    add(Pick(gesture.name, title, gesture.default.name, actions, gesture.default.name))
                }
                add(hapticFeedback)
            },
        Section.Notifications to
            buildList {
                add(drawerBadge)
                add(searchBadge)
                add(previews)
                add(notificationActions)
                add(dismissal)
                if (sdk >= 31) add(conversations)
            },
        Section.Clock to homeClockSettings,
        Section.Music to MusicPage.Home.settings + pauseTimeout,
        Section.Widgets to
            listOf(
                AddWidget,
                Toggle(widgetEditButton, "Show Edit button"),
                Scale("widgetRadius", "Corner radius", 0, 0..32, "dp"),
                Scale("widgetOpacity", "Background opacity", 100, 0..100, "%"),
                Scale("widgetGap", "Widget spacing", 16, 0..32, "dp"),
                Toggle(widgetsPaused, "Pause Android widgets", false),
            ),
    )
}

internal data class SettingsResult(
    val section: Section,
    val index: Int = -1,
    val widgets: Boolean = false,
)

internal fun Section.widgetSettings(): List<Setting> =
    when (this) {
        Section.Clock -> widgetClockSettings
        Section.Music -> MusicPage.Widgets.settings
        else -> emptyList()
    }

internal fun Map<Section, List<Setting>>.findSettings(query: String): List<SettingsResult> {
    val words = query.lowercase().split(' ').filter(String::isNotBlank)
    return buildList {
        for (section in Section.entries) {
            val heading = (section.title + " " + section.keywords).lowercase()
            if (words.all { it in heading }) {
                add(SettingsResult(section))
                continue
            }
            val widgetRows = section.widgetSettings()

            fun match(
                rows: List<Setting>,
                tab: String,
                widgets: Boolean,
            ) {
                val prefix = "$heading $tab"
                if (words.all { it in prefix }) {
                    add(SettingsResult(section, widgets = widgets))
                    return
                }
                rows.forEachIndexed { index, setting ->
                    val text = "$prefix ${setting.title} ${setting.terms}".lowercase()
                    if (words.all { it in text }) add(SettingsResult(section, index, widgets))
                }
            }
            if (widgetRows.isEmpty()) {
                match(this@findSettings[section].orEmpty(), "", false)
            } else {
                match(this@findSettings.getValue(section), "home", false)
                match(widgetRows, "widgets", true)
            }
        }
    }
}
