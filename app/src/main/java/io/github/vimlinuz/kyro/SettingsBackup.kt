package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.CRC32

// Versioned, length-delimited and bounded even when a document provider returns a stream.
internal object SettingsBackup {
    private const val MAGIC = "Kyro settings 1"
    private const val LIMIT = 1024 * 1024
    private val controls = settingsIndex(33).values.flatten() + Section.entries.flatMap { it.widgetSettings() }
    private val toggles =
        controls.filterIsInstance<Toggle>().map { it.key.name } - widgetsPaused.name +
            listOf(searchPrefixes.name) + SearchPrefix.entries.map { it.key.name } +
            Provider.entries.map { it.key.name } + MusicPage.entries.flatMap { listOf(it.legacyTap.name, it.legacySwipe.name) }
    private val choices = controls.filterIsInstance<Pick>().associateBy { it.key }
    private val scales = controls.filterIsInstance<Scale>().associateBy { it.key }

    private fun recognized(name: String) =
        name in toggles || name in choices || name in scales ||
            name == "providerOrder" || name == hiddenApps.name || name.startsWith("aliases:")

    // Parse old backups, but keep identity data and access decisions device-local.
    private val local =
        setOf(
            hiddenApps.name,
            MusicPage.Home.visual.reactive.key.name,
            MusicPage.Widgets.visual.reactive.key.name,
            Provider.Contacts.key.name,
            SearchPrefix.Web.key.name,
            Provider.Shortcuts.key.name,
            previews.key.name,
            notificationActions.key.name,
            dismissal.key.name,
            conversations.key.name,
            drawerBadge.key,
            searchBadge.key,
        )

    private fun portable(name: String) = recognized(name) && name !in local && !name.startsWith("aliases:")

    private fun valid(
        name: String,
        value: String,
    ): Boolean =
        when (name) {
            "widgetDateFormat" -> {
                value == FOLLOW_HOME || (value != "Hidden" && valid("date", value))
            }

            "date" -> {
                value == "Hidden" ||
                    (
                        value.length <= 40 &&
                            LocalDate.now().format(DateTimeFormatter.ofPattern(value)).let { it.isNotBlank() && it.length <= 48 }
                    )
            }

            "providerOrder" -> {
                val names = value.split(',').sorted()
                val current = Provider.entries.map { it.name }.sorted()
                names == current || names == current - Provider.Shortcuts.name
            }

            in choices -> {
                value in choices.getValue(name).options
            }

            in scales -> {
                value.toInt() in scales.getValue(name).range
            }

            else -> {
                false
            }
        }

    fun encode(values: Preferences): ByteArray {
        val payload = ByteArrayOutputStream()
        val entries =
            values.asMap().filter { (key, value) ->
                portable(key.name) && !(key.name in listOf("font", "clockFont", "widgetClockFont") && value == "Imported")
            }
        DataOutputStream(payload).use { out ->
            out.writeInt(entries.size)
            for ((key, value) in entries) {
                out.writeUTF(key.name)
                when (value) {
                    is Boolean -> {
                        out.writeBoolean(value)
                    }

                    is String -> {
                        out.writeUTF(value)
                    }

                    is Set<*> -> {
                        out.writeInt(value.size)
                        value.forEach { out.writeUTF(it as String) }
                    }

                    else -> {
                        error("Unexpected setting")
                    }
                }
                require(payload.size() <= LIMIT)
            }
        }
        val bytes = payload.toByteArray()
        return ByteArrayOutputStream()
            .also { buffer ->
                DataOutputStream(buffer).use {
                    it.writeUTF(MAGIC)
                    it.writeInt(bytes.size)
                    it.writeLong(CRC32().apply { update(bytes) }.value)
                    it.write(bytes)
                }
            }.toByteArray()
    }

    fun decode(input: InputStream): Preferences {
        val file = DataInputStream(input)
        require(file.readUTF() == MAGIC)
        val size = file.readInt()
        require(size in 4..LIMIT)
        val checksum = file.readLong()
        val bytes = ByteArray(size)
        file.readFully(bytes)
        require(file.read() == -1 && checksum == CRC32().apply { update(bytes) }.value)
        val stream = DataInputStream(bytes.inputStream())
        val output =
            androidx.datastore.preferences.core
                .mutablePreferencesOf()
        val seen = mutableSetOf<String>()
        repeat(stream.readInt().also { require(it in 0..size / 3) }) {
            val name = stream.readUTF()
            // Older exports may include retired prefix switches. Consume them without restoring them.
            if (name == "prefixActions" || name == "prefixTags") {
                require(seen.add(name) && stream.readUnsignedByte() <= 1)
                return@repeat
            }
            require(recognized(name) && seen.add(name))
            when {
                name in toggles -> {
                    output[booleanPreferencesKey(name)] = stream.readUnsignedByte().also { require(it <= 1) } == 1
                }

                name == hiddenApps.name || name.startsWith("aliases:") -> {
                    val count = stream.readInt()
                    require(count in 0..stream.available() / 2)
                    output[stringSetPreferencesKey(name)] = buildSet { repeat(count) { add(stream.readUTF()) } }
                }

                else -> {
                    output[stringPreferencesKey(name)] = stream.readUTF().also { require(valid(name, it)) }
                }
            }
        }
        require(stream.available() == 0)
        return output.apply { asMap().keys.filterNot { portable(it.name) }.forEach { remove(it) } }
    }

    fun restore(
        current: Preferences,
        backup: Preferences,
    ): Preferences =
        DateVisibilityMigration.splitVisibility(
            current.toMutablePreferences().apply {
                current
                    .asMap()
                    .keys
                    .filter { portable(it.name) }
                    .forEach { remove(it) }
                putAll(
                    *backup
                        .asMap()
                        .filterKeys { portable(it.name) }
                        .map { (key, value) ->
                            @Suppress("UNCHECKED_CAST")
                            (key as Preferences.Key<Any>) to value
                        }.toTypedArray(),
                )
            },
        )
}
