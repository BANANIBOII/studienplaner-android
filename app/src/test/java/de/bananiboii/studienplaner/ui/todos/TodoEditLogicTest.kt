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
    fun formatDateForInputPrefersEndDateWhenPresent() {
        val withEnd = Todo(id = "t1", title = "Alt", date = "2026-12-22", endDate = "2026-12-24")
        assertEquals("24.12.2026", TodoEditLogic.formatDateForInput(withEnd))
        val withoutEnd = Todo(id = "t2", title = "Alt", date = "2026-12-22", endDate = "")
        assertEquals("22.12.2026", TodoEditLogic.formatDateForInput(withoutEnd))
        val invalid = Todo(id = "t3", title = "Alt", date = "kein Datum")
        assertEquals("", TodoEditLogic.formatDateForInput(invalid))
    }

    @Test
    fun buildTodoCreatesNewTodoAndPreservesOtherFieldsOnEdit() {
        val draft = TodoDraft(
            title = "Blatt 2",
            category = TodoCategory.ABGABE,
            dateIso = "2026-12-23",
            module = "Mathe",
        )

        val created = TodoEditLogic.buildTodo(existing = null, draft = draft, newId = "todo-test")
        assertEquals("todo-test", created.id)
        assertEquals("Blatt 2", created.title)
        assertEquals("abgabe", created.type)
        assertEquals("2026-12-23", created.date)
        assertEquals("Mathe", created.module)
        assertFalse(created.done)
        assertNull(created.doneAt)
        assertTrue(TodoEditLogic.newTodoId().startsWith("todo-"))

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
        assertEquals("2026-12-23", edited.endDate)
        assertEquals("Mathe", edited.module)
        assertEquals("hoch", edited.priority)
        assertEquals("10:00", edited.time)
        assertEquals(90, edited.duration)
        assertTrue(edited.done)
        assertEquals("2026-12-20T10:00:00.000Z", edited.doneAt)
        assertEquals(listOf("s1"), edited.subs?.map { it.id })

        val withoutEnd = existing.copy(endDate = null)
        val editedWithoutEnd = TodoEditLogic.buildTodo(
            existing = withoutEnd,
            draft = draft.copy(module = null),
        )
        assertNull(editedWithoutEnd.endDate)
        assertNull(editedWithoutEnd.module)
    }
}
