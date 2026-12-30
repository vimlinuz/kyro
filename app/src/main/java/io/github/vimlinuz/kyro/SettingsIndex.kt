package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.Preferences

internal enum class Section(
    val title: String,
    val group: String,
    val icon: Int,
    val keywords: String = "",
) {
    Home("Home and clock", "Appearance", R.drawable.settings_home),
    Drawer("App drawer", "Appearance", R.drawable.settings_grid),
    Gestures("Gestures", "Interaction", R.drawable.settings_gestures),
    Search(
        "Search and history",
        "Interaction",
        R.drawable.settings_search,
        "contacts providers app actions shortcuts order system settings clear usage history recent frequent apps",
    ),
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

internal val railHeight = Scale("railHeight", "Alphabet rail height", 100, 50..100, "%")

internal object AddWidget : Setting("Add widget")

internal class DateEditor(
    val key: String,
) : Setting("Custom date format")

internal class FontImport(
    val key: String,
) : Setting("Import font", "typeface ttf otf")

internal fun settingsIndex(sdk: Int): Map<Section, List<Setting>> {
    val fonts = listOf("System", "Mono", "Serif")
    val dates = listOf("EEEE · dd MMM", "EEE, MMM d", "dd/MM/yyyy", "yyyy-MM-dd", "MMMM d, yyyy", "EEEE")
    val actions = Action.entries.map { it.name }
    return mapOf(
        Section.Home to
            buildList {
                add(Scale("clockSize", "Clock size", 80, 56..112, "sp"))
                add(Pick("clockFont", "Clock typeface", "Mono", fonts, "font"))
                add(FontImport("clockFont"))
                add(Toggle(twentyFour, "24-hour clock"))
                add(
                    Pick(
                        "date",
                        "Date format",
                        "EEEE · dd MMM",
                        dates + "Hidden",
                    ),
                )
                add(DateEditor("date"))
                add(Pick("position", "Content position", "Center", listOf("Top", "Upper", "Center", "Lower", "Bottom")))
                add(Pick("alignment", "Clock alignment", "Center", listOf("Start", "Center", "End")))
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
                add(Pick("rail", "Alphabet edge", "Both", listOf("Both", "Left", "Right", "Off"), "rail"))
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
                add(Toggle(vibrate, "Gesture feedback"))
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
        Section.Music to MusicPage.Home.settings + pauseTimeout,
        Section.Widgets to
            listOf(
                AddWidget,
                Toggle(widgetEditButton, "Show Edit button"),
                Toggle(widgetClock, "Show clock"),
                Pick("widgetLayout", "Clock layout", "Inline", listOf("Inline", "Stacked")),
                Scale("widgetClockSize", "Clock size", 44, 24..80, "sp"),
                Pick("widgetClockFont", "Clock typeface", FOLLOW_HOME, listOf(FOLLOW_HOME) + fonts, "font"),
                FontImport("widgetClockFont"),
                Pick("widgetAlignment", "Clock alignment", "Center", listOf("Start", "Center", "End")),
                Pick("widgetTime", "Time format", FOLLOW_HOME, listOf(FOLLOW_HOME, "12-hour", "24-hour"), "clock"),
                Toggle(widgetDate, "Show date"),
                Pick("widgetDateFormat", "Date format", FOLLOW_HOME, listOf(FOLLOW_HOME) + dates),
                DateEditor("widgetDateFormat"),
                Scale("widgetRadius", "Corner radius", 0, 0..32, "dp"),
                Scale("widgetOpacity", "Background opacity", 100, 0..100, "%"),
                Scale("widgetGap", "Widget spacing", 16, 0..32, "dp"),
                Toggle(widgetsPaused, "Pause Android widgets", false),
                Toggle(showAlarm, "Next alarm"),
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
                    val category = if (setting == chargingSize || setting == chargingAnimation) "home" else prefix
                    val text = "$category ${setting.title} ${setting.terms}".lowercase()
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
