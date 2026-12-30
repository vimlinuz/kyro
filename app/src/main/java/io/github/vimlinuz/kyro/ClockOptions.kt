package io.github.vimlinuz.kyro

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

internal val homeClock = booleanPreferencesKey("homeClock")
internal val homeDate = booleanPreferencesKey("homeDate")
internal val homeAlarm = booleanPreferencesKey("homeAlarm")
internal val linkClock = Toggle(booleanPreferencesKey("linkWidgetClock"), "Use Home settings", false)
private val fonts = listOf("System", "Mono", "Serif")
private val dates = listOf("EEEE · dd MMM", "EEE, MMM d", "dd/MM/yyyy", "yyyy-MM-dd", "MMMM d, yyyy", "EEEE")
private val alignments = listOf("Start", "Center", "End")
private val layouts = listOf("Inline", "Stacked")

private val homeClockVisibility =
    listOf(
        Toggle(homeClock, "Show clock"),
        Toggle(homeDate, "Show date"),
        Toggle(homeAlarm, "Next alarm", false),
    )
private val homeClockStyle =
    listOf(
        Toggle(twentyFour, "24-hour clock"),
        Pick("clockLayout", "Clock layout", "Stacked", layouts),
        Scale("clockSize", "Clock size", 80, 56..112, "sp"),
        Pick("clockFont", "Clock typeface", "Mono", fonts, "font"),
        FontImport("clockFont"),
        Pick("alignment", "Clock alignment", "Center", alignments),
    )
private val homeDateStyle =
    listOf(
        Pick("date", "Date format", dates.first(), dates),
        DateEditor("date"),
    )

internal val widgetClockVisibility =
    listOf(
        Toggle(widgetClock, "Show clock"),
        Toggle(widgetDate, "Show date"),
        Toggle(showAlarm, "Next alarm"),
        linkClock,
    )
private val widgetClockStyle =
    listOf(
        Pick("widgetTime", "Time format", FOLLOW_HOME, listOf(FOLLOW_HOME, "12-hour", "24-hour"), "clock"),
        Pick("widgetLayout", "Clock layout", "Inline", layouts),
        Scale("widgetClockSize", "Clock size", 44, 24..80, "sp"),
        Pick("widgetClockFont", "Clock typeface", FOLLOW_HOME, listOf(FOLLOW_HOME) + fonts, "font"),
        FontImport("widgetClockFont"),
        Pick("widgetAlignment", "Clock alignment", "Center", alignments),
    )
private val widgetDateStyle =
    listOf(
        Pick("widgetDateFormat", "Date format", FOLLOW_HOME, listOf(FOLLOW_HOME) + dates),
        DateEditor("widgetDateFormat"),
    )

internal val homeClockSettings = homeClockVisibility + homeClockStyle + homeDateStyle
internal val widgetClockSettings = widgetClockVisibility + widgetClockStyle + widgetDateStyle

internal fun clockOverview(
    widgets: Boolean,
    linked: Boolean,
): List<Setting> {
    if (widgets && linked) return widgetClockVisibility
    val visibility = if (widgets) widgetClockVisibility else homeClockVisibility
    return visibility +
        listOf(
            SettingGroup("Clock style", "Time format, layout, size and font", if (widgets) widgetClockStyle else homeClockStyle),
            SettingGroup("Date style", "Format and custom pattern", if (widgets) widgetDateStyle else homeDateStyle),
        )
}

internal val Preferences.linkedClock get() = this[linkClock.key] == true

internal fun Preferences.clockSize(widgets: Boolean) =
    if (widgets && !linkedClock) {
        (choice("widgetClockSize", "44").toIntOrNull() ?: 44).coerceIn(24, 80)
    } else {
        (choice("clockSize", "80").toIntOrNull() ?: 80).coerceIn(56, 112)
    }

internal fun Preferences.clockAlignment(widgets: Boolean) =
    choice(if (widgets && !linkedClock) "widgetAlignment" else "alignment", "Center")

internal fun Preferences.stackedClock(widgets: Boolean) =
    if (widgets && !linkedClock) choice("widgetLayout", "Inline") == "Stacked" else choice("clockLayout", "Stacked") == "Stacked"

// Earlier versions stored date visibility as a format. Preserve both pages on upgrade and restore.
internal object DateVisibilityMigration : DataMigration<Preferences> {
    private val date = stringPreferencesKey("date")

    override suspend fun shouldMigrate(currentData: Preferences) = currentData[date] == "Hidden"

    override suspend fun migrate(currentData: Preferences) = splitVisibility(currentData)

    override suspend fun cleanUp() = Unit

    fun splitVisibility(values: Preferences): Preferences {
        if (values[date] != "Hidden") return values
        return values.toMutablePreferences().apply {
            remove(date)
            this[homeDate] = false
            if (choice("widgetDateFormat", FOLLOW_HOME) == FOLLOW_HOME) this[widgetDate] = false
        }
    }
}
