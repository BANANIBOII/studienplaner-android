package de.bananiboii.studienplaner.ui.today

import org.junit.Assert.assertEquals
import org.junit.Test

class DashOrderTest {

    @Test
    fun defaultOrderIsNowEventsTasks() {
        assertEquals(listOf("now", "events", "tasks"), TodayLogic.dashSectionOrder(emptyList()))
    }

    @Test
    fun savedOrderKeepsKnownSectionsAndAppendsMissingOnes() {
        assertEquals(
            listOf("tasks", "now", "events"),
            TodayLogic.dashSectionOrder(listOf("tasks", "unbekannt", "tasks", "now")),
        )
        assertEquals(
            listOf("events", "now", "tasks"),
            TodayLogic.dashSectionOrder(listOf("events")),
        )
    }
}
