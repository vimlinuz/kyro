package io.github.vimlinuz.kyro

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PersistenceTest {
    @get:Rule val directory = TemporaryFolder()
    private val file get() = directory.root.resolve("kyro.preferences_pb")

    private suspend fun reopen(write: Boolean = false): Preferences {
        val job = Job()
        val store =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(Dispatchers.IO + job),
            ) { file }
        try {
            if (write) {
                store.edit {
                    it[twentyFour] = false
                    it[widgetOrder] = listOf(Slot(41, 124, 96), Slot(18, 160)).encodeSlots()
                    it[hiddenApps] = setOf("private")
                }
            }
            return store.data.first()
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test fun settingsAndRestoredWidgetIdsSurviveReopening() =
        runBlocking {
            val original = reopen(true)
            val current = reopen()
            assertEquals(original, current)
            val restored = slots(current[widgetOrder]).restoreIds(intArrayOf(41), intArrayOf(75))
            assertEquals(listOf(Slot(75, 124, 96), Slot(18, 160)), restored)
        }

    @Test fun brokenStoreCanBeOpenedAndWrittenAgain() =
        runBlocking {
            file.writeBytes(byteArrayOf(0x0a, 0x7f, 0x01))
            assertEquals(emptyPreferences(), reopen())
            assertEquals(reopen(true), reopen())
        }
}
