package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLayoutTest {
    @Test fun stackRoundTripMoveAndSplit() {
        val a = Slot(1, 100)
        val b = Slot(2, 200)
        val c = Slot(3, 300)
        val stacked = listOf(a, b, c).stackAbove(2)
        assertEquals(2, stacked.groups().size)
        assertEquals(stacked, slots(stacked.encodeSlots()))
        assertEquals(listOf(c, a, b), stacked.moveGroup(2, 1).detach(2))
        assertEquals(listOf(b, a, c), stacked.detach(1))
        assertEquals(listOf(a), slots("1:100:0"))
    }

    @Test fun dropUsesMeasuredNeighborHeights() {
        val sizes = intArrayOf(200, 100, 300)
        assertEquals(0, dropIndex(sizes, 0, 49f))
        assertEquals(1, dropIndex(sizes, 0, 50f))
        assertEquals(2, dropIndex(sizes, 0, 250f))
        assertEquals(0, dropIndex(sizes, 2, -250f))
    }

    @Test fun restoresOrderAndBounds() {
        val initial = listOf(Slot(11, 96), Slot(22, 240, 180))
        assertEquals(initial, slots(initial.encodeSlots()))
        assertEquals(initial.reversed(), initial.move(22, -1))
        assertEquals(initial, initial.move(22, 1))
        assertEquals(initial, initial.move(111, -1))
        assertEquals(listOf(Slot(1, 48), Slot(3, 900)), slots("1:0,invalid,1:48,0:100,2:,3:12345"))
    }
}
