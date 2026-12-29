package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageMotionTest {
    @Test
    fun quickRecentsOnlyStartsAboveTheCenterOfTheNavigationBar() {
        assertEquals(true, startsQuickRecents(Gesture.Up, 0f, 1f))
        assertEquals(true, startsQuickRecents(Gesture.Up, -80f, 48f))
        assertEquals(false, startsQuickRecents(Gesture.Up, 81f, 12f))
        assertEquals(false, startsQuickRecents(Gesture.Up, 0f, 49f))
        assertEquals(false, startsQuickRecents(Gesture.Left, 0f, 20f))
    }

    @Test
    fun onlyDownwardNotificationSwipesTriggerEarly() {
        assertEquals(true, opensShadeImmediately(Gesture.Down, Action.Notifications, 4f, 24f))
        assertEquals(false, opensShadeImmediately(Gesture.Down, Action.Notifications, 0f, 23f))
        assertEquals(false, opensShadeImmediately(Gesture.Down, Action.Notifications, -32f, 24f))
        assertEquals(false, opensShadeImmediately(Gesture.Down, Action.Search, 0f, 40f))
        assertEquals(false, opensShadeImmediately(Gesture.Left, Action.Notifications, 0f, 40f))
    }

    @Test fun acceptsFlicksButRejectsNoiseAndReversals() {
        assertEquals(true, commits(80f, 0f))
        assertEquals(true, commits(24f, 900f))
        assertEquals(false, commits(12f, 1600f))
        assertEquals(false, commits(90f, -700f))
        assertEquals(false, commits(24f, 60f))
    }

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
