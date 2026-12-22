package de.bananiboii.studienplaner.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabSwipeLogicTest {
    @Test
    fun swipeLeftMovesToNextTabAndSwipeRightToPrevious() {
        assertEquals(2, TabSwipeLogic.headerTarget(1, 4, dx = -60f, dy = 10f, minPx = 48f))
        assertEquals(0, TabSwipeLogic.headerTarget(1, 4, dx = 60f, dy = -10f, minPx = 48f))
    }

    @Test
    fun shortOrVerticalOrEdgeSwipesDoNothing() {
        assertNull(TabSwipeLogic.headerTarget(1, 4, dx = -47f, dy = 0f, minPx = 48f))
        assertNull(TabSwipeLogic.headerTarget(1, 4, dx = -70f, dy = 60f, minPx = 48f))
        assertNull(TabSwipeLogic.headerTarget(0, 4, dx = 120f, dy = 0f, minPx = 48f))
        assertNull(TabSwipeLogic.headerTarget(3, 4, dx = -120f, dy = 0f, minPx = 48f))
        assertNull(TabSwipeLogic.headerTarget(5, 4, dx = -120f, dy = 0f, minPx = 48f))
    }

    @Test
    fun swipeAtExactThresholdAndSlopeBoundaryWorks() {
        assertEquals(0, TabSwipeLogic.headerTarget(1, 4, dx = 48f, dy = 30f, minPx = 48f))
        assertNull(TabSwipeLogic.headerTarget(1, 4, dx = 48f, dy = 41f, minPx = 48f))
        assertNull(TabSwipeLogic.headerTarget(1, 4, dx = 47f, dy = 0f, minPx = 48f))
        assertNull(TabSwipeLogic.headerTarget(0, 0, dx = 60f, dy = 0f, minPx = 48f))
        assertNull(TabSwipeLogic.headerTarget(-1, 4, dx = 60f, dy = 0f, minPx = 48f))
    }

    @Test
    fun tabIndexAtFindsTabUnderFingerAndClampsToEdges() {
        assertEquals(0, TabSwipeLogic.tabIndexAt(0f, 400f, 4))
        assertEquals(0, TabSwipeLogic.tabIndexAt(99f, 400f, 4))
        assertEquals(1, TabSwipeLogic.tabIndexAt(100f, 400f, 4))
        assertEquals(2, TabSwipeLogic.tabIndexAt(250f, 400f, 4))
        assertEquals(3, TabSwipeLogic.tabIndexAt(399f, 400f, 4))
        assertEquals(0, TabSwipeLogic.tabIndexAt(-30f, 400f, 4))
        assertEquals(3, TabSwipeLogic.tabIndexAt(520f, 400f, 4))
        assertNull(TabSwipeLogic.tabIndexAt(10f, 400f, 0))
        assertNull(TabSwipeLogic.tabIndexAt(10f, 0f, 4))
    }
}
