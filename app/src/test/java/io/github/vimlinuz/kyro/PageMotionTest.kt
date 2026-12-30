package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageMotionTest {
    @Test fun keyboardTracksOpeningClosingAndReversal() {
        assertEquals(0.25f, keyboardProgress(100, 200, 500))
        assertEquals(0.75f, keyboardProgress(500, 200, 100))
        assertEquals(0.5f, keyboardProgress(500, 300, 100))
        assertEquals(0f, keyboardProgress(500, 550, 100))
        assertEquals(1f, keyboardProgress(500, 0, 100))
        assertEquals(1f, keyboardProgress(0, 0, 0))
    }

    @Test fun reverseAcrossHomeRetainsTheClosingOffset() {
        assertEquals(-0.25f, dragProgress(-0.5f, 25f, 100))
        assertEquals(0f, dragProgress(-0.5f, 50f, 100))
        assertEquals(0.25f, dragProgress(-0.5f, 75f, 100))
        assertEquals(1f, dragProgress(0.5f, 100f, 100))
    }

    @Test fun releaseMomentumNeverPushesAwayFromTheDestination() {
        assertEquals(0f, settleVelocity(3f, 0f))
        assertEquals(-3f, settleVelocity(-3f, 0f))
        assertEquals(0f, settleVelocity(-3f, 1f))
        assertEquals(3f, settleVelocity(3f, 1f))
    }

    @Test fun interruptedSpringKeepsMinimumSlopAndRejectsReverseFlings() {
        assertEquals(true, commits(24f, 0f, 0.3f))
        assertEquals(false, commits(12f, 0f, 0.1f))
        assertEquals(false, commits(24f, -900f, 0.3f))
    }

    @Test
    fun swipeUpDefaultsToRecentsAndRespectsRemapping() {
        val up = requireNotNull(swipeGesture(0f, -80f, 48f))
        assertEquals(Action.Recents, emptyPreferences().action(up))
        val custom = preferencesOf(stringPreferencesKey("Up") to "Apps")
        assertEquals(Action.Apps, custom.action(up))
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
    fun downwardDragMustClearThreshold() {
        assertEquals(Gesture.Down, swipeGesture(-60f, 80f, 48f))
        assertNull(swipeGesture(80f, 80f, 48f))
        assertNull(swipeGesture(0f, 48f, 48f))
    }

    @Test
    fun horizontalPagesReturnWithTheOppositeSwipe() {
        assertEquals(listOf(Gesture.Left), Gesture.entries.filter(Page.Widgets::canSwipeHome))
        assertEquals(listOf(Gesture.Right), Gesture.entries.filter(Page.Search::canSwipeHome))
        assertEquals(listOf(Gesture.Right), Gesture.entries.filter(Page.Drawer::canSwipeHome))
    }

    @Test
    fun settingsAcceptsBothHorizontalDismissalsOnly() {
        assertEquals(setOf(Gesture.Left, Gesture.Right), Gesture.entries.filter(Page.Settings::canSwipeHome).toSet())
    }

    @Test
    fun dominantAxisChoosesGesture() {
        assertEquals(Gesture.Up, swipeGesture(60f, -80f, 48f))
        assertEquals(Gesture.Left, swipeGesture(-80f, -60f, 48f))
        assertEquals(Gesture.Right, swipeGesture(80f, 60f, 48f))
    }

    @Test
    fun shortAndDiagonalDragsStayHome() {
        assertNull(swipeGesture(0f, -48f, 48f))
        assertNull(swipeGesture(64f, -64f, 48f))
    }

    @Test fun onlyTransitionParticipantsStayMounted() {
        for (page in Page.entries - Page.Home) {
            fun visible(
                active: Page,
                other: Page?,
                dragging: Boolean,
                settled: Boolean,
            ) = Page.entries.filter { pageVisible(it, active, other, dragging, settled) }.toSet()
            org.junit.Assert.assertEquals(setOf(page), visible(page, page, false, true))
            org.junit.Assert.assertEquals(setOf(Page.Home, page), visible(page, page, true, true))
            org.junit.Assert.assertEquals(setOf(Page.Home, page), visible(Page.Home, page, false, false))
            org.junit.Assert.assertEquals(setOf(Page.Home), visible(Page.Home, null, false, false))
        }
    }
}
