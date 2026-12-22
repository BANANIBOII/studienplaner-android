package de.bananiboii.studienplaner.ui.events

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventEditLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(utc, Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    @Test
    fun parseDateAcceptsGermanAndIsoFormatAndRejectsInvalidDates() {
        assertEquals("2026-12-22", EventEditLogic.parseDate("22.12.2026"))
        assertEquals("2026-12-22", EventEditLogic.parseDate(" 22.12.2026 "))
        assertEquals("2026-01-05", EventEditLogic.parseDate("5.1.2026"))
        assertEquals("2026-12-22", EventEditLogic.parseDate("2026-12-22"))
        assertNull(EventEditLogic.parseDate("31.02.2026"))
        assertNull(EventEditLogic.parseDate("22.12.26"))
        assertNull(EventEditLogic.parseDate("2026-13-01"))
        assertNull(EventEditLogic.parseDate(""))
        assertNull(EventEditLogic.parseDate("kein Datum"))
    }

    @Test
    fun formatDateForInputUsesGermanDots() {
        assertEquals("22.12.2026", EventEditLogic.formatDateForInput("2026-12-22"))
        assertEquals("05.01.2026", EventEditLogic.formatDateForInput("2026-01-05"))
        assertEquals("", EventEditLogic.formatDateForInput("kein Datum"))
        assertEquals("", EventEditLogic.formatDateForInput(null))
        assertEquals("", EventEditLogic.formatDateForInput(""))
    }

    @Test
    fun parseTimeAcceptsHoursAndMinutesAndRejectsOutOfRange() {
        assertEquals(8 * 60, EventEditLogic.parseTime("08:00"))
        assertEquals(8 * 60 + 5, EventEditLogic.parseTime("8:05"))
        assertEquals(23 * 60 + 59, EventEditLogic.parseTime("23:59"))
        assertNull(EventEditLogic.parseTime("24:00"))
        assertNull(EventEditLogic.parseTime("08:60"))
        assertNull(EventEditLogic.parseTime("8"))
        assertNull(EventEditLogic.parseTime("ab:cd"))
        assertNull(EventEditLogic.parseTime(""))
    }

    @Test
    fun formatTimeForInputUsesTwoDigits() {
        assertEquals("08:00", EventEditLogic.formatTimeForInput(8 * 60))
        assertEquals("09:05", EventEditLogic.formatTimeForInput(9 * 60 + 5))
        assertEquals("23:59", EventEditLogic.formatTimeForInput(24 * 60))
    }

    @Test
    fun moduleOptionsListActiveThenArchivedAndKeepExistingSubject() {
        val modules = mapOf(
            "Physik" to Module(),
            "Mathe" to Module(color = "#2dd4bf"),
            "Alt" to Module(archived = true),
            "Chemie" to Module(archived = true),
        )

        assertEquals(listOf("Mathe", "Physik", "Alt", "Chemie"), EventEditLogic.moduleOptions(modules))
        assertEquals(
            listOf("Sonderfach", "Mathe", "Physik", "Alt", "Chemie"),
            EventEditLogic.moduleOptions(modules, existingSubject = "Sonderfach"),
        )
        assertEquals(
            listOf("Mathe", "Physik", "Alt", "Chemie"),
            EventEditLogic.moduleOptions(modules, existingSubject = "Mathe"),
        )
        assertEquals(emptyList<String>(), EventEditLogic.moduleOptions(emptyMap()))
    }

    @Test
    fun validateAcceptsCompleteFormAndTrimsOptionalFields() {
        val validation = EventEditLogic.validate(
            subject = " Mathe ",
            moduleOptions = listOf("Mathe", "Physik"),
            dateText = "22.12.2026",
            startText = "08:00",
            endText = "09:30",
            roomText = " A1 ",
            noteText = " Übungsblatt mitbringen ",
        )

        assertFalse(validation.errors.hasErrors)
        val draft = validation.draft
        assertNotNull(draft)
        assertEquals("Mathe", draft!!.subject)
        assertEquals("2026-12-22", draft.dateIso)
        assertEquals(8 * 60, draft.startMin)
        assertEquals(9 * 60 + 30, draft.endMin)
        assertEquals("A1", draft.room)
        assertEquals("Übungsblatt mitbringen", draft.note)

        val withoutOptional = EventEditLogic.validate(
            subject = "Mathe",
            moduleOptions = listOf("Mathe"),
            dateText = "2026-12-22",
            startText = "8:00",
            endText = "9:00",
            roomText = "   ",
            noteText = "",
        )
        assertFalse(withoutOptional.errors.hasErrors)
        assertNull(withoutOptional.draft!!.room)
        assertNull(withoutOptional.draft!!.note)
    }

    @Test
    fun validateReportsEachInvalidFieldAndEndBeforeStart() {
        val empty = EventEditLogic.validate(
            subject = "",
            moduleOptions = listOf("Mathe"),
            dateText = "32.12.2026",
            startText = "25:00",
            endText = "abc",
            roomText = "",
            noteText = "",
        )
        assertNull(empty.draft)
        assertTrue(empty.errors.subject)
        assertTrue(empty.errors.date)
        assertTrue(empty.errors.start)
        assertTrue(empty.errors.end)
        assertFalse(empty.errors.endBeforeStart)

        val notInList = EventEditLogic.validate(
            subject = "Geschichte",
            moduleOptions = listOf("Mathe"),
            dateText = "22.12.2026",
            startText = "08:00",
            endText = "09:00",
            roomText = "",
            noteText = "",
        )
        assertNull(notInList.draft)
        assertTrue(notInList.errors.subject)
        assertFalse(notInList.errors.date)

        val reversed = EventEditLogic.validate(
            subject = "Mathe",
            moduleOptions = listOf("Mathe"),
            dateText = "22.12.2026",
            startText = "10:00",
            endText = "10:00",
            roomText = "",
            noteText = "",
        )
        assertNull(reversed.draft)
        assertTrue(reversed.errors.endBeforeStart)
        assertFalse(reversed.errors.start)
        assertFalse(reversed.errors.end)
    }

    @Test
    fun buildEventCreatesNewEventAndPreservesOtherFieldsOnEdit() {
        val draft = EventDraft(
            subject = "Mathe",
            dateIso = "2026-12-22",
            startMin = 8 * 60,
            endMin = 9 * 60 + 30,
            room = "A1",
            note = "Kurz",
        )

        val created = EventEditLogic.buildEvent(existing = null, draft = draft, newId = "evt-test")
        assertEquals("evt-test", created.id)
        assertEquals("Mathe", created.name)
        assertEquals("2026-12-22", created.date)
        assertEquals(480, created.start)
        assertEquals(570, created.end)
        assertEquals("A1", created.room)
        assertEquals("Kurz", created.desc)
        assertNull(created.cancelled)
        assertTrue(EventEditLogic.newEventId().isNotBlank())

        val existing = Event(
            id = "e1",
            name = "Alt",
            date = "2026-12-01",
            start = 600,
            end = 700,
            room = "B2",
            desc = "Altnotiz",
            topicId = "t1",
            cancelled = true,
            short = "ku",
            dozent = "D",
        )
        val edited = EventEditLogic.buildEvent(existing = existing, draft = draft)
        assertEquals("e1", edited.id)
        assertEquals("Mathe", edited.name)
        assertEquals("2026-12-22", edited.date)
        assertEquals(480, edited.start)
        assertEquals(570, edited.end)
        assertEquals("A1", edited.room)
        assertEquals("Kurz", edited.desc)
        assertEquals("t1", edited.topicId)
        assertEquals(false, edited.cancelled)
        assertEquals("ku", edited.short)
        assertEquals("D", edited.dozent)
    }

    @Test
    fun cancelledComesFromTheFormLikeWeb() {
        val cancelledDraft = EventDraft(
            subject = "Mathe",
            dateIso = "2026-12-22",
            startMin = 8 * 60,
            endMin = 9 * 60,
            room = null,
            note = null,
            cancelled = true,
        )
        val created = EventEditLogic.buildEvent(existing = null, draft = cancelledDraft, newId = "evt-c")
        assertEquals(true, created.cancelled)

        val validation = EventEditLogic.validate(
            subject = "Mathe",
            moduleOptions = listOf("Mathe"),
            dateText = "22.12.2026",
            startText = "08:00",
            endText = "09:00",
            roomText = "",
            noteText = "",
            cancelled = true,
        )
        assertEquals(true, validation.draft?.cancelled)

        val existing = Event(id = "e1", name = "Mathe", cancelled = true)
        val kept = EventEditLogic.buildEvent(existing, cancelledDraft.copy(cancelled = false))
        assertEquals(false, kept.cancelled)
        val marked = EventEditLogic.buildEvent(existing, cancelledDraft)
        assertEquals(true, marked.cancelled)
    }

    @Test
    fun todayIsoUsesLocalDate() {
        val now = millis(2026, 12, 22, 23, 30)
        assertEquals("2026-12-22", EventEditLogic.todayIso(now, utc))
    }

    @Test
    fun validateCancelRangeDefaultsToEventDayAndSwapsReversedDates() {
        val event = Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 8 * 60, end = 9 * 60 + 30)

        val sameDay = EventEditLogic.validateCancelRange(event, true, "", "", "", "")
        assertFalse(sameDay.errors.hasErrors)
        val draft = sameDay.draft!!
        assertTrue(draft.cancel)
        assertEquals("2026-12-22", draft.vonIso)
        assertEquals("2026-12-22", draft.bisIso)
        assertNull(draft.ersatzDatumIso)
        assertNull(draft.ersatzUhrzeitMin)

        val reversed = EventEditLogic.validateCancelRange(event, true, "10.01.2027", "05.01.2027", "", "")
        assertFalse(reversed.errors.hasErrors)
        assertEquals("2027-01-05", reversed.draft!!.vonIso)
        assertEquals("2027-01-10", reversed.draft!!.bisIso)

        val restore = EventEditLogic.validateCancelRange(event, false, "22.12.2026", "31.12.2026", "", "")
        assertFalse(restore.errors.hasErrors)
        assertFalse(restore.draft!!.cancel)
        assertEquals("2026-12-22", restore.draft!!.vonIso)
        assertEquals("2026-12-31", restore.draft!!.bisIso)
    }

    @Test
    fun validateCancelRangeAcceptsOptionalReplacementAndReportsInvalidFields() {
        val event = Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 8 * 60, end = 9 * 60 + 30)

        val withReplacement = EventEditLogic.validateCancelRange(event, true, "22.12.2026", "23.12.2026", "12.01.2027", "10:00")
        assertFalse(withReplacement.errors.hasErrors)
        assertEquals("2027-01-12", withReplacement.draft!!.ersatzDatumIso)
        assertEquals(10 * 60, withReplacement.draft!!.ersatzUhrzeitMin)

        val dateOnly = EventEditLogic.validateCancelRange(event, true, "", "", "12.01.2027", "")
        assertFalse(dateOnly.errors.hasErrors)
        assertEquals("2027-01-12", dateOnly.draft!!.ersatzDatumIso)
        assertNull(dateOnly.draft!!.ersatzUhrzeitMin)

        val invalid = EventEditLogic.validateCancelRange(event, true, "31.02.2027", "kein Datum", "31.02.2027", "25:00")
        assertNull(invalid.draft)
        assertTrue(invalid.errors.von)
        assertTrue(invalid.errors.bis)
        assertTrue(invalid.errors.ersatzDatum)
        assertTrue(invalid.errors.ersatzUhrzeit)

        val restoreIgnoresReplacement = EventEditLogic.validateCancelRange(event, false, "22.12.2026", "23.12.2026", "31.02.2027", "25:00")
        assertFalse(restoreIgnoresReplacement.errors.hasErrors)
        assertNull(restoreIgnoresReplacement.draft!!.ersatzDatumIso)
        assertNull(restoreIgnoresReplacement.draft!!.ersatzUhrzeitMin)
    }
}
