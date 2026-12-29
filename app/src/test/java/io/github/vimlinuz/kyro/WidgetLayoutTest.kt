package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLayoutTest {
    @Test fun resizeStopsAtBoundsAndReversesWithoutDeadSpace() {
        val drag =
            androidx.compose.ui.geometry
                .Offset(800f, -800f)
        val clamped = boundedDrag(drag, 100, 150, 48..200, 100..300, Placement.Center, false, 2f, true, true)
        assertEquals(100f, clamped.x)
        assertEquals(-100f, clamped.y)
        assertEquals(198, resizeWidth(100, (clamped.x - 2f) / 2f, Placement.Center, false, 48..200))
        assertEquals(0f, boundedDrag(drag, 100, 150, 48..200, 100..300, Placement.End, true, 2f, false, true).x)
    }

    @Test
    fun placementSurvivesReorderAndRestore() {
        val layout = listOf(Slot(1, 100, 80, placement = Placement.End), Slot(2, 140))
        val restored = slots(layout.encodeSlots()).moveGroup(1, 1).restoreIds(intArrayOf(1), intArrayOf(3))
        assertEquals(layout.first().copy(id = 3), restored.last())
    }

    @Test
    fun centerLegacyWidgetsAndPreserveExplicitPlacement() {
        val layout = slots("2:100:90:0,3:100:90:0:unknown,4:100:90:0:Start")
        assertEquals(listOf(Placement.Center, Placement.Center, Placement.Start), layout.map { it.placement })
        assertEquals(layout, slots(layout.encodeSlots()))
    }

    @Test
    fun resizeTracksTheMovingEdgeAndClampsToProviderLimits() {
        val limits = 48..180
        assertEquals(120, resizeWidth(100, 20f, Placement.Start, false, limits))
        assertEquals(80, resizeWidth(100, 20f, Placement.End, false, limits))
        assertEquals(120, resizeWidth(100, 20f, Placement.End, true, limits))
        assertEquals(140, resizeWidth(100, 20f, Placement.Center, false, limits))
        assertEquals(180, resizeWidth(100, 100f, Placement.Center, false, limits))
        assertEquals(48, resizeWidth(100, -100f, Placement.Start, false, limits))
    }

    @Test fun restorePreservesStacksSizeAndUnrelatedWidgets() {
        val layout = listOf(Slot(1, 160, 100, 1), Slot(2, 240, 0, 1), Slot(3, 96))
        assertEquals(listOf(Slot(7, 160, 100, 7), Slot(8, 240, 0, 7), Slot(3, 96)), layout.restoreIds(intArrayOf(1, 2), intArrayOf(7, 8)))
        assertEquals(layout, layout.restoreIds(intArrayOf(1), intArrayOf(3)))
        assertEquals(layout, layout.restoreIds(intArrayOf(1), intArrayOf()))
        assertEquals(layout, layout.restoreIds(intArrayOf(1, 1), intArrayOf(7, 8)))
        assertEquals(layout, layout.restoreIds(intArrayOf(1, 2), intArrayOf(7, 7)))
    }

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
        assertEquals(400f, dropOffset(sizes, 0, 2))
        assertEquals(-300f, dropOffset(sizes, 2, 0))
        assertEquals(0f, dropOffset(sizes, 1, 1))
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
