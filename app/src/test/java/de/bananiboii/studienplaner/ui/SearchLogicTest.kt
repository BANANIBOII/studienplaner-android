package de.bananiboii.studienplaner.ui

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.UserData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLogicTest {

    private val doc = UserData(
        events = listOf(Event(id = "e1", name = "Analysis Vorlesung", room = "HS1")),
        modules = mapOf(
            "Analysis" to Module(
                topics = listOf(Topic(id = "th1", title = "Grenzwerte")),
                notes = listOf(Note(id = "n1", done = "Satz von Bolzano")),
            ),
        ),
        todos = listOf(Todo(id = "td1", title = "Übungsblatt 3", module = "Analysis")),
    )

    @Test
    fun blankQueryReturnsNoGroups() {
        assertTrue(SearchLogic.search(doc, "   ").isEmpty())
        assertTrue(SearchLogic.search(doc, "").isEmpty())
    }

    @Test
    fun findsMatchesInTodosEventsAndModules() {
        val todoGroups = SearchLogic.search(doc, "Übungsblatt")
        assertEquals(listOf("To-Dos"), todoGroups.map { it.title })
        assertEquals(SearchKind.TODO, todoGroups.single().results.single().kind)

        val analysis = SearchLogic.search(doc, "analysis")
        assertTrue(analysis.any { group -> group.title == "Module" && group.results.any { it.kind == SearchKind.MODULE } })
        assertTrue(analysis.any { group -> group.title == "Termine" && group.results.single().id == "e1" })
        assertTrue(analysis.any { group -> group.title == "To-Dos" && group.results.single().id == "td1" })
    }

    @Test
    fun findsNotesTopicsAndSettings() {
        val notes = SearchLogic.search(doc, "Bolzano").first { it.title == "Mitschriften" }
        assertEquals(SearchKind.NOTE, notes.results.single().kind)
        assertEquals("Analysis", notes.results.single().moduleName)

        val topics = SearchLogic.search(doc, "Grenzwerte").first { it.title == "Themen" }
        assertEquals(SearchKind.TOPIC, topics.results.single().kind)
        assertEquals("th1", topics.results.single().id)

        val settings = SearchLogic.search(doc, "Backup").first { it.title == "Einstellungen" }
        assertEquals(SettingsLogic.SECTION_BACKUP, settings.results.single().id)
    }

    @Test
    fun limitsEachGroupToTwelveResultsAndSkipsUnknown() {
        val many = UserData(todos = (1..20).map { Todo(id = "t$it", title = "Aufgabe $it") })
        val group = SearchLogic.search(many, "Aufgabe").single()
        assertEquals(SearchLogic.MAX_PER_GROUP, group.results.size)
        assertTrue(SearchLogic.search(doc, "xyz123").isEmpty())
    }
}
