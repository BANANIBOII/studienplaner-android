package de.bananiboii.studienplaner.ui.todos

import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Subtask
import de.bananiboii.studienplaner.data.Todo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoEditLogicTest {

    @Test
    fun categoryOfMapsKnownTypesAndFallsBackToTodo() {
        assertEquals(TodoCategory.TODO, TodoEditLogic.categoryOf("todo"))
        assertEquals(TodoCategory.ABGABE, TodoEditLogic.categoryOf("ABGABE"))
        assertEquals(TodoCategory.KLAUSUR, TodoEditLogic.categoryOf(" klausur "))
        assertEquals(TodoCategory.TODO, TodoEditLogic.categoryOf(null))
        assertEquals(TodoCategory.TODO, TodoEditLogic.categoryOf("etwas"))
        // Reihenfolge im Formular wie im Web: To-Do, Klausur, Abgabe.
        assertEquals(listOf("todo", "klausur", "abgabe"), TodoCategory.entries.map { it.value })
    }

    @Test
    fun moduleOptionsListActiveThenArchivedAndKeepExistingModule() {
        val modules = mapOf(
            "Physik" to Module(),
            "Mathe" to Module(color = "#2dd4bf"),
            "Alt" to Module(archived = true),
        )
        assertEquals(listOf("Mathe", "Physik", "Alt"), TodoEditLogic.moduleOptions(modules))
        assertEquals(
            listOf("Sonderfach", "Mathe", "Physik", "Alt"),
            TodoEditLogic.moduleOptions(modules, existingModule = "Sonderfach"),
        )
    }

    @Test
    fun validateAcceptsOptionalModuleAndTrimsTitle() {
        val withoutModule = TodoEditLogic.validate(
            titleText = "  Blatt 1  ",
            category = TodoCategory.TODO,
            dateText = "22.12.2026",
            module = "   ",
            moduleOptions = listOf("Mathe"),
        )
        assertFalse(withoutModule.errors.hasErrors)
        val draft = withoutModule.draft
        assertNotNull(draft)
        assertEquals("Blatt 1", draft!!.title)
        assertEquals(TodoCategory.TODO, draft.category)
        assertEquals("2026-12-22", draft.dateIso)
        assertNull(draft.module)
        assertEquals("mittel", draft.priority)
        assertEquals("", draft.endDateIso)
        assertEquals("", draft.time)
        assertEquals(60, draft.duration)

        val withModule = TodoEditLogic.validate(
            titleText = "Projekt",
            category = TodoCategory.ABGABE,
            dateText = "2026-12-24",
            module = " Mathe ",
            moduleOptions = listOf("Mathe", "Physik"),
        )
        assertFalse(withModule.errors.hasErrors)
        assertEquals(TodoCategory.ABGABE, withModule.draft!!.category)
        assertEquals("Mathe", withModule.draft!!.module)
    }

    @Test
    fun validateReportsMissingTitleInvalidDateAndUnknownModule() {
        val empty = TodoEditLogic.validate(
            titleText = "   ",
            category = TodoCategory.KLAUSUR,
            dateText = "32.12.2026",
            module = "Geschichte",
            moduleOptions = listOf("Mathe"),
        )
        assertNull(empty.draft)
        assertTrue(empty.errors.title)
        assertTrue(empty.errors.date)
        assertTrue(empty.errors.module)

        val validExceptModule = TodoEditLogic.validate(
            titleText = "Klausur Mathe",
            category = TodoCategory.KLAUSUR,
            dateText = "20.01.2027",
            module = "Chemie",
            moduleOptions = listOf("Mathe"),
        )
        assertNull(validExceptModule.draft)
        assertFalse(validExceptModule.errors.title)
        assertFalse(validExceptModule.errors.date)
        assertTrue(validExceptModule.errors.module)
    }

    @Test
    fun validateAllowsEmptyDateAndChecksEndDateAndTime() {
        // Datum ist im Web optional; leer ergibt "".
        val noDate = TodoEditLogic.validate(
            titleText = "Ohne Termin",
            category = TodoCategory.KLAUSUR,
            dateText = "   ",
            module = "",
            moduleOptions = emptyList(),
        )
        assertFalse(noDate.errors.hasErrors)
        assertEquals("", noDate.draft!!.dateIso)

        val badEnd = TodoEditLogic.validate(
            titleText = "Klausur",
            category = TodoCategory.KLAUSUR,
            dateText = "20.01.2027",
            module = "",
            moduleOptions = emptyList(),
            endDateText = "31.02.2027",
            timeText = "25:99",
        )
        assertNull(badEnd.draft)
        assertTrue(badEnd.errors.endDate)
        assertTrue(badEnd.errors.time)
        assertFalse(badEnd.errors.date)
    }

    @Test
    fun validateNormalizesPriorityEndDateTimeAndDuration() {
        val full = TodoEditLogic.validate(
            titleText = "Klausur Analysis",
            category = TodoCategory.KLAUSUR,
            dateText = "20.01.2027",
            module = "Mathe",
            moduleOptions = listOf("Mathe"),
            priority = " HOCH ",
            endDateText = "21.01.2027",
            timeText = "9:05",
            durationText = "90",
        )
        assertFalse(full.errors.hasErrors)
        val draft = full.draft!!
        assertEquals("hoch", draft.priority)
        assertEquals("2027-01-20", draft.dateIso)
        assertEquals("2027-01-21", draft.endDateIso)
        assertEquals("09:05", draft.time)
        assertEquals(90, draft.duration)

        // „Bis“ nur speichern, wenn es nach „Datum“ liegt.
        val endNotAfter = TodoEditLogic.validate(
            titleText = "Klausur",
            category = TodoCategory.KLAUSUR,
            dateText = "20.01.2027",
            module = "",
            moduleOptions = emptyList(),
            endDateText = "20.01.2027",
        )
        assertEquals("", endNotAfter.draft!!.endDateIso)
        val endBefore = TodoEditLogic.validate(
            titleText = "Klausur",
            category = TodoCategory.KLAUSUR,
            dateText = "20.01.2027",
            module = "",
            moduleOptions = emptyList(),
            endDateText = "19.01.2027",
        )
        assertEquals("", endBefore.draft!!.endDateIso)

        // Dauer: leer/0/Text → 60, unter 15 → 15 (wie Math.max(15, … || 60)).
        listOf("", "0", "abc").forEach { text ->
            val d = TodoEditLogic.validate(
                titleText = "T",
                category = TodoCategory.TODO,
                dateText = "",
                module = "",
                moduleOptions = emptyList(),
                durationText = text,
            )
            assertEquals(60, d.draft!!.duration)
        }
        val tooShort = TodoEditLogic.validate(
            titleText = "T",
            category = TodoCategory.TODO,
            dateText = "",
            module = "",
            moduleOptions = emptyList(),
            durationText = "10",
        )
        assertEquals(15, tooShort.draft!!.duration)

        // Unbekannte Priorität wird „mittel“.
        val fallbackPriority = TodoEditLogic.validate(
            titleText = "T",
            category = TodoCategory.TODO,
            dateText = "",
            module = "",
            moduleOptions = emptyList(),
            priority = "dringend",
        )
        assertEquals("mittel", fallbackPriority.draft!!.priority)
    }

    @Test
    fun formatInputsUseStartDateEndDateTimeDurationAndPriority() {
        val todo = Todo(
            id = "t1",
            title = "Klausur",
            type = "klausur",
            date = "2026-12-22",
            endDate = "2026-12-24",
            time = "9:05",
            duration = 90,
            priority = "hoch",
        )
        assertEquals("22.12.2026", TodoEditLogic.formatDateForInput(todo))
        assertEquals("24.12.2026", TodoEditLogic.formatEndDateForInput(todo))
        assertEquals("09:05", TodoEditLogic.formatTimeForInput(todo))
        assertEquals("90", TodoEditLogic.formatDurationForInput(todo))
        assertEquals("hoch", TodoEditLogic.formatPriorityForInput(todo))

        val empty = Todo(id = "t2", title = "Alt", date = "", endDate = "", time = "", duration = 0, priority = null)
        assertEquals("", TodoEditLogic.formatDateForInput(empty))
        assertEquals("", TodoEditLogic.formatEndDateForInput(empty))
        assertEquals("", TodoEditLogic.formatTimeForInput(empty))
        assertEquals("60", TodoEditLogic.formatDurationForInput(empty))
        assertEquals("mittel", TodoEditLogic.formatPriorityForInput(empty))

        val invalidDate = Todo(id = "t3", title = "Alt", date = "kein Datum")
        assertEquals("", TodoEditLogic.formatDateForInput(invalidDate))
        assertEquals("60", TodoEditLogic.formatDurationForInput(null))
        assertEquals("mittel", TodoEditLogic.formatPriorityForInput(null))
    }

    @Test
    fun buildTodoCreatesNewEntryWithAllWebFields() {
        val draft = TodoDraft(
            title = "Klausur Analysis",
            category = TodoCategory.KLAUSUR,
            dateIso = "2027-01-20",
            module = "Mathe",
            priority = "hoch",
            endDateIso = "",
            time = "09:00",
            duration = 90,
        )

        val created = TodoEditLogic.buildTodo(existing = null, draft = draft, newId = "todo-test")
        assertEquals("todo-test", created.id)
        assertEquals("Klausur Analysis", created.title)
        assertEquals("klausur", created.type)
        assertEquals("2027-01-20", created.date)
        assertEquals("", created.endDate)
        assertEquals("09:00", created.time)
        assertEquals(90, created.duration)
        assertEquals("hoch", created.priority)
        assertEquals("Mathe", created.module)
        assertFalse(created.done)
        assertNull(created.doneAt)
        assertTrue(TodoEditLogic.newTodoId().startsWith("todo-"))
    }

    @Test
    fun buildTodoKeepsOtherFieldsOnEditAndAppliesFormValues() {
        val draft = TodoDraft(
            title = "Blatt 2",
            category = TodoCategory.ABGABE,
            dateIso = "2026-12-23",
            module = "Mathe",
            priority = "niedrig",
            endDateIso = "2026-12-27",
            time = "14:30",
            duration = 45,
        )
        val existing = Todo(
            id = "t1",
            title = "Alt",
            type = "todo",
            module = "Physik",
            priority = "hoch",
            date = "2026-12-20",
            endDate = "2026-12-21",
            time = "10:00",
            duration = 90,
            done = true,
            doneAt = "2026-12-20T10:00:00.000Z",
            subs = listOf(Subtask(id = "s1", title = "Teil 1", done = true)),
        )
        val edited = TodoEditLogic.buildTodo(existing = existing, draft = draft)
        assertEquals("t1", edited.id)
        assertEquals("Blatt 2", edited.title)
        assertEquals("abgabe", edited.type)
        assertEquals("2026-12-23", edited.date)
        assertEquals("2026-12-27", edited.endDate)
        assertEquals("14:30", edited.time)
        assertEquals(45, edited.duration)
        assertEquals("niedrig", edited.priority)
        assertEquals("Mathe", edited.module)
        assertTrue(edited.done)
        assertEquals("2026-12-20T10:00:00.000Z", edited.doneAt)
        assertEquals(listOf("s1"), edited.subs?.map { it.id })

        // Leeres Formularfeld löscht Modul und „Bis“ (Web schreibt dann "").
        val cleared = TodoEditLogic.buildTodo(
            existing = existing,
            draft = draft.copy(module = null, endDateIso = "", dateIso = "", time = "", duration = 60),
        )
        assertNull(cleared.module)
        assertEquals("", cleared.endDate)
        assertEquals("", cleared.date)
        assertEquals("", cleared.time)
        assertEquals(60, cleared.duration)
    }

    @Test
    fun actionSubtitleMatchesWeb() {
        val exam = Todo(
            id = "k1",
            title = "Klausur",
            type = "klausur",
            date = "2026-12-12",
            time = "09:00",
        )
        assertEquals("Klausur · 12.12.2026 · 09:00", TodoEditLogic.actionSubtitle(exam))
        assertEquals("To-Do · 09:00", TodoEditLogic.actionSubtitle(Todo(id = "t", type = "todo", time = "09:00")))
        assertEquals("Abgabe", TodoEditLogic.actionSubtitle(Todo(id = "a", type = "abgabe", date = "")))
        assertEquals("Aufgabe", TodoEditLogic.actionSubtitle(Todo(id = "x", type = "etwas")))
    }

    @Test
    fun canCheckAllowsExamsOnlyFromExamDay() {
        val today = "2026-12-25"
        val examToday = Todo(id = "k1", type = "klausur", date = today)
        val examPast = Todo(id = "k2", type = "klausur", date = "2026-12-20")
        val examFuture = Todo(id = "k3", type = "klausur", date = "2026-12-26")
        val examNoDate = Todo(id = "k4", type = "klausur", date = "")
        assertTrue(TodoEditLogic.canCheck(examToday, today))
        assertTrue(TodoEditLogic.canCheck(examPast, today))
        assertFalse(TodoEditLogic.canCheck(examFuture, today))
        assertFalse(TodoEditLogic.canCheck(examNoDate, today))
        assertTrue(TodoEditLogic.canCheck(Todo(id = "t", type = "todo", done = false), today))
        assertTrue(TodoEditLogic.canCheck(Todo(id = "a", type = "abgabe", date = "2027-01-01"), today))
    }

    @Test
    fun newSubtaskTrimsLimitsTitleAndRejectsEmpty() {
        assertNull(TodoEditLogic.newSubtask("   "))
        val created = TodoEditLogic.newSubtask("  Kapitel 1  ", id = "s1")
        assertEquals(Subtask(id = "s1", title = "Kapitel 1", done = false), created)
        val long = TodoEditLogic.newSubtask("x".repeat(200), id = "s2")
        assertEquals(TodoEditLogic.MAX_SUBTASK_TITLE, long!!.title.length)
        assertTrue(TodoEditLogic.newSubtaskId().startsWith("sub-"))
    }
}
