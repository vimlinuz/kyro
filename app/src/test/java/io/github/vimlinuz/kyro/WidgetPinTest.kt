package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WidgetPinTest {
    @get:Rule val temp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO)
    private val store = PreferenceDataStoreFactory.create(scope = scope) { temp.root.resolve("pin.preferences_pb") }
    private val slot = Slot(42, 128)

    @After fun close() = scope.cancel()

    @Test fun acceptsAfterSavingTheBoundId() =
        runBlocking {
            val calls = mutableListOf<Int>()
            assertTrue(
                store.savePin(slot) { id ->
                    calls.add(id)
                    runBlocking { slots(store.data.first()[widgetOrder]) == listOf(slot) }
                },
            )
            assertEquals(listOf(42), calls)
        }

    @Test fun refusalOrExpiredRequestPreservesExistingWidgets() =
        runBlocking {
            val existing = listOf(Slot(9, 100))
            store.edit { it[widgetOrder] = existing.encodeSlots() }
            assertFalse(store.savePin(slot) { false })
            assertEquals(existing, slots(store.data.first()[widgetOrder]))
            assertFalse(store.savePin(slot) { error("Expired") })
            assertEquals(existing, slots(store.data.first()[widgetOrder]))
        }

    @Test fun pausedHostDoesNotSaveOrNotify() =
        runBlocking {
            store.edit { it[widgetsPaused] = true }
            var called = false
            assertFalse(
                store.savePin(slot) {
                    called = true
                    true
                },
            )
            assertFalse(called)
            assertTrue(slots(store.data.first()[widgetOrder]).isEmpty())
        }
}
