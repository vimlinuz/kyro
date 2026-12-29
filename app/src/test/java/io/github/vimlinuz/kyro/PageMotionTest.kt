package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageMotionTest {
    @Test
    fun notificationsRequireDominantDownwardDrag() {
        assertEquals(true, isSwipeDown(-60f, 80f, 48f))
        assertEquals(false, isSwipeDown(80f, 80f, 48f))
        assertEquals(false, isSwipeDown(0f, 48f, 48f))
        assertEquals(false, isSwipeDown(0f, -80f, 48f))
    }

    @Test
    fun horizontalPagesReturnWithTheOppositeSwipe() {
        assertEquals(-1, swipePage(80f, 0f, 48f)?.homeSwipeDirection)
        assertEquals(1, swipePage(-80f, 0f, 48f)?.homeSwipeDirection)
        assertEquals(1, Page.Drawer.homeSwipeDirection)
        assertEquals(1, Page.Settings.homeSwipeDirection)
    }

    @Test
    fun dominantAxisChoosesDestination() {
        assertEquals(Page.Drawer, swipePage(60f, -80f, 48f))
        assertEquals(Page.Search, swipePage(-80f, -60f, 48f))
        assertEquals(Page.Widgets, swipePage(80f, 60f, 48f))
    }

    @Test
    fun shortDiagonalAndDownwardDragsStayHome() {
        assertNull(swipePage(0f, -48f, 48f))
        assertNull(swipePage(64f, -64f, 48f))
        assertNull(swipePage(-60f, 80f, 48f))
    }
}
