package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLayoutTest {
    @Test fun restoresOrderAndBounds() {
        val initial = listOf(Slot(11, 96), Slot(22, 240, 180))
        assertEquals(initial, slots(initial.encodeSlots()))
        assertEquals(initial.reversed(), initial.move(22, -1))
        assertEquals(initial, initial.move(22, 1))
        assertEquals(initial, initial.move(111, -1))
        assertEquals(listOf(Slot(1, 48), Slot(3, 900)), slots("1:0,invalid,1:48,0:100,2:,3:12345"))
    }
}
