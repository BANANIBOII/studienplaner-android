package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDataMergeTest {

    private fun event(id: String, name: String, extras: JsonObject = JsonObject(emptyMap())) = Event(
        id = id, name = name, date = "2026-12-22", start = 480, end = 570, room = "A1", desc = "", extras = extras,
    )

    private fun todo(id: String, title: String, done: Boolean = false) = Todo(
        id = id, title = title, type = "todo", priority = "mittel", date = "2026-12-22", time = "", duration = 60, done = done,
    )

    private fun card(id: String, title: String) = Card(id = id, title = title, url = "", note = "", color = "")

    private fun topic(id: String, title: String, stand: String = "offen") = Topic(id = id, title = title, stand = stand)

    private fun note(id: String, text: String, topicId: String? = null) = Note(
        id = id, date = "2026-12-22", done = text, todo = "", created = 1L, topicId = topicId,
    )

    private fun module(
        topics: List<Topic> = emptyList(),
        notes: List<Note> = emptyList(),
        color: String = "#2dd4bf",
        archived: Boolean = false,
    ) = Module(color = color, archived = archived, topics = topics, notes = notes, links = emptyList())

    private fun trashItem(id: String, title: String) = TrashItem(
        id = id, type = "card", data = JsonObject(mapOf("id" to JsonPrimitive(id), "title" to JsonPrimitive(title))),
        extra = null, deletedAt = 100L,
    )

    @Test
    fun localOnlyChangeWins() {
        val base = UserData(events = listOf(event("e1", "Alt")), updatedAt = 100L)
        val local = base.copy(events = listOf(event("e1", "Lokal neu")), updatedAt = 200L)
        val remote = base.copy(updatedAt = 150L)

        val result = UserDataMerge.merge(base, local, remote)

        assertEquals("Lokal neu", result.doc.events.single().name)
        assertTrue(result.conflicts.isEmpty())
        assertEquals(200L, result.doc.updatedAt)
    }

    @Test
    fun remoteOnlyChangeWins() {
        val base = UserData(events = listOf(event("e1", "Alt")), updatedAt = 100L)
        val local = base.copy(updatedAt = 150L)
        val remote = base.copy(events = listOf(event("e1", "Remote neu")), updatedAt = 300L)

        val result = UserDataMerge.merge(base, local, remote)

        assertEquals("Remote neu", result.doc.events.single().name)
        assertTrue(result.conflicts.isEmpty())
        assertEquals(300L, result.doc.updatedAt)
    }

    @Test
    fun sameChangeOnBothSidesIsNoConflict() {
        val base = UserData(todos = listOf(todo("t1", "Alt")), updatedAt = 100L)
        val local = base.copy(todos = listOf(todo("t1", "Gleich", done = true)), updatedAt = 200L)
        val remote = base.copy(todos = listOf(todo("t1", "Gleich", done = true)), updatedAt = 300L)

        val result = UserDataMerge.merge(base, local, remote)

        assertEquals("Gleich", result.doc.todos.single().title)
        assertTrue(result.doc.todos.single().done)
        assertTrue(result.conflicts.isEmpty())
    }

    @Test
    fun bothChangedTodoDifferentlyKeepsLocalAndReportsConflict() {
        val base = UserData(todos = listOf(todo("t1", "Alt")), updatedAt = 100L)
        val local = base.copy(todos = listOf(todo("t1", "Lokal neu", done = true)), updatedAt = 200L)
        val remote = base.copy(todos = listOf(todo("t1", "Remote neu")), updatedAt = 300L)

        val result = UserDataMerge.merge(base, local, remote)

        assertEquals("Lokal neu", result.doc.todos.single().title)
        assertTrue(result.doc.todos.single().done)
        val conflict = result.conflicts.single()
        assertEquals("todo", conflict.kind)
        assertEquals("t1", conflict.id)
        assertEquals("Lokal neu", conflict.localTitle())
        assertEquals("Remote neu", conflict.remoteTitle())
        assertEquals("Aufgabe", conflict.kindLabel())
    }

    @Test
    fun bothChangedCardDifferentlyReportsConflict() {
        val base = UserData(cards = listOf(card("c1", "Alt")))
        val local = base.copy(cards = listOf(card("c1", "Lokal")))
        val remote = base.copy(cards = listOf(card("c1", "Remote")))

        val result = UserDataMerge.merge(base, local, remote)

        assertEquals("Lokal", result.doc.cards.single().title)
        assertEquals("card", result.conflicts.single().kind)
        assertEquals("Lokal", result.conflicts.single().localTitle())
    }

    @Test
    fun deletePropagatesWhenOtherSideDidNotChange() {
        val base = UserData(todos = listOf(todo("t1", "Alt"), todo("t2", "Bleibt")))
        val local = base.copy(todos = listOf(todo("t2", "Bleibt"))) // lokal gelöscht
        val remote = base.copy()

        val localDelete = UserDataMerge.merge(base, local, remote)
        assertEquals(listOf("t2"), localDelete.doc.todos.map { it.id })

        val remoteDelete = UserDataMerge.merge(base, remote, local)
        assertEquals(listOf("t2"), remoteDelete.doc.todos.map { it.id })
    }

    @Test
    fun deleteLosesAgainstChangeOnOtherSide() {
        val base = UserData(todos = listOf(todo("t1", "Alt")))
        val localDeleted = base.copy(todos = emptyList())
        val remoteChanged = base.copy(todos = listOf(todo("t1", "Alt", done = true)))

        val result = UserDataMerge.merge(base, localDeleted, remoteChanged)
        assertEquals("t1", result.doc.todos.single().id)
        assertTrue(result.doc.todos.single().done)
        assertTrue(result.conflicts.isEmpty())

        val other = UserDataMerge.merge(base, remoteChanged, localDeleted)
        assertEquals("t1", other.doc.todos.single().id)
    }

    @Test
    fun addedAndRemoteOnlyItemsAreKept() {
        val base = UserData(todos = listOf(todo("t1", "Basis")))
        val local = base.copy(todos = listOf(todo("t1", "Basis"), todo("t2", "Lokal dazu")))
        val remote = base.copy(todos = listOf(todo("t1", "Basis"), todo("t3", "Remote dazu")))

        val result = UserDataMerge.merge(base, local, remote)

        assertEquals(listOf("t1", "t2", "t3"), result.doc.todos.map { it.id })
        assertTrue(result.conflicts.isEmpty())
    }

    @Test
    fun modulesMergeNotesAndTopicsPerItem() {
        val baseModule = module(
            topics = listOf(topic("t1", "Thema 1", "offen")),
            notes = listOf(note("n1", "alt", "t1")),
        )
        val base = UserData(modules = mapOf("Mathe" to baseModule), updatedAt = 100L)
        val localModule = baseModule.copy(
            notes = listOf(note("n1", "lokal neu", "t1"), note("n2", "lokal dazu", "t1")),
        )
        val remoteModule = baseModule.copy(
            topics = listOf(topic("t1", "Thema 1", "fertig"), topic("t2", "Thema 2", "offen")),
            notes = listOf(note("n1", "alt", "t1"), note("n3", "remote dazu", "t1")),
        )
        val local = base.copy(modules = mapOf("Mathe" to localModule), updatedAt = 200L)
        val remote = base.copy(modules = mapOf("Mathe" to remoteModule), updatedAt = 300L)

        val result = UserDataMerge.merge(base, local, remote)

        val merged = result.doc.modules.getValue("Mathe")
        assertEquals("#2dd4bf", merged.color)
        assertEquals(listOf("t1", "t2"), merged.topics.map { it.id })
        assertEquals("fertig", merged.topics.first { it.id == "t1" }.stand)
        assertEquals("Thema 2", merged.topics.first { it.id == "t2" }.title)
        assertEquals(listOf("n1", "n2", "n3"), merged.notes.map { it.id })
        assertEquals("lokal neu", merged.notes.first { it.id == "n1" }.done)
        assertTrue(result.conflicts.isEmpty())
        assertEquals(300L, result.doc.updatedAt)
    }

    @Test
    fun moduleScalarFieldsComeFromChangedSide() {
        val baseModule = module(topics = listOf(topic("t1", "Thema", "offen")), color = "#2dd4bf")
        val base = UserData(modules = mapOf("Mathe" to baseModule))
        val remoteModule = baseModule.copy(color = "#f59e0b", archived = true)
        val local = base.copy(todos = listOf(todo("x", "Nur lokal")))
        val remote = base.copy(modules = mapOf("Mathe" to remoteModule))

        val result = UserDataMerge.merge(base, local, remote)

        assertEquals("#f59e0b", result.doc.modules.getValue("Mathe").color)
        assertEquals(true, result.doc.modules.getValue("Mathe").archived)
        assertEquals(listOf("x"), result.doc.todos.map { it.id })
    }

    @Test
    fun sameNoteChangedDifferentlyReportsConflictWithModule() {
        val baseModule = module(notes = listOf(note("n1", "alt", "t1")))
        val base = UserData(modules = mapOf("Mathe" to baseModule))
        val local = base.copy(modules = mapOf("Mathe" to baseModule.copy(notes = listOf(note("n1", "lokal", "t1")))))
        val remote = base.copy(modules = mapOf("Mathe" to baseModule.copy(notes = listOf(note("n1", "remote", "t1")))))

        val result = UserDataMerge.merge(base, local, remote)

        assertEquals("lokal", result.doc.modules.getValue("Mathe").notes.single().done)
        val conflict = result.conflicts.single()
        assertEquals("note", conflict.kind)
        assertEquals("Mathe", conflict.mod)
        assertEquals("n1", conflict.id)
        assertEquals("lokal", conflict.localTitle())
        assertEquals("remote", conflict.remoteTitle())
    }

    @Test
    fun emptyLocalModulesDoNotWipeRemoteModules() {
        val remote = UserData(
            modules = mapOf("Mathe" to module(topics = listOf(topic("t1", "Thema")), notes = listOf(note("n1", "Text")))),
        )
        val result = UserDataMerge.merge(null, UserData(), remote)
        assertEquals("t1", result.doc.modules.getValue("Mathe").topics.single().id)

        val local = UserData(modules = mapOf("Mathe" to module(topics = listOf(topic("t1", "Thema")))))
        val result2 = UserDataMerge.merge(null, local, UserData())
        assertEquals("Mathe", result2.doc.modules.keys.single())
    }

    @Test
    fun unknownFieldsSurviveMerge() {
        val extra = JsonObject(mapOf("custom" to JsonPrimitive("bleibt")))
        val base = UserData(events = listOf(event("e1", "Alt", extra)))
        val local = base.copy(events = listOf(event("e1", "Lokal", extra)))
        val remote = base.copy(events = listOf(event("e1", "Alt", extra)))

        val result = UserDataMerge.merge(base, local, remote)
        val merged = result.doc.events.single()
        assertEquals("Lokal", merged.name)
        assertEquals("bleibt", (merged.extras["custom"] as JsonPrimitive).content)

        val rootLocal = UserData(extras = JsonObject(mapOf("nurLokal" to JsonPrimitive(1))))
        val rootRemote = UserData(extras = JsonObject(mapOf("nurRemote" to JsonPrimitive(2))))
        val rootResult = UserDataMerge.merge(null, rootLocal, rootRemote)
        assertTrue(rootResult.doc.extras.containsKey("nurLokal"))
        assertTrue(rootResult.doc.extras.containsKey("nurRemote"))
    }

    @Test
    fun settingsAreMergedAsOneBlock() {
        val base = UserData(settings = Settings(semester = "Alt", plan = PlanColors(), presets = emptyList(), coachGoal = 3))
        val localUnchanged = base.copy(updatedAt = 200L)
        val remoteChanged = base.copy(
            settings = base.settings.copy(semester = "Remote"),
            updatedAt = 150L,
        )
        val resultRemote = UserDataMerge.merge(base, localUnchanged, remoteChanged)
        assertEquals("Remote", resultRemote.doc.settings.semester)
        assertTrue(resultRemote.conflicts.isEmpty())

        val localChanged = base.copy(settings = base.settings.copy(semester = "Lokal"), updatedAt = 300L)
        val resultLocal = UserDataMerge.merge(base, localChanged, remoteChanged)
        assertEquals("Lokal", resultLocal.doc.settings.semester)
        assertTrue(resultLocal.conflicts.isEmpty())
    }

    @Test
    fun trashIsUnionedByIdLocalWinsWithoutConflict() {
        val local = UserData(trash = listOf(trashItem("x", "Lokal"), trashItem("y", "Nur lokal")))
        val remote = UserData(trash = listOf(trashItem("x", "Remote"), trashItem("z", "Nur remote")))

        val result = UserDataMerge.merge(null, local, remote)

        assertEquals(listOf("x", "y", "z"), result.doc.trash.map { it.id })
        val x = result.doc.trash.first { it.id == "x" }
        assertEquals("Lokal", (x.data as JsonObject)["title"]?.let { (it as JsonPrimitive).content })
        assertTrue(result.conflicts.isEmpty())
    }

    @Test
    fun deviceStateFromRemoteIsKeptWhenLocalHasNone() {
        val remote = UserData(extras = JsonObject(mapOf("geraetStand" to JsonObject(mapOf("dark" to JsonPrimitive(true))))))
        val result = UserDataMerge.merge(null, UserData(), remote)
        assertNotNull(result.doc.extras["geraetStand"])
        assertNull(UserData().extras["geraetStand"])
        assertFalse(coreOf(result.doc).extras.containsKey("geraetStand"))
    }

    @Test
    fun remoteNewTodoAndLocalChangeOnOtherTodoAreBothKept() {
        val base = UserData(todos = listOf(todo("t1", "Eins"), todo("t2", "Zwei")))
        val local = base.copy(todos = listOf(todo("t1", "Eins", done = true), todo("t2", "Zwei")))
        val remote = base.copy(todos = listOf(todo("t1", "Eins"), todo("t2", "Zwei neu"), todo("t3", "Drei")))

        val result = UserDataMerge.merge(base, local, remote)

        val byId = result.doc.todos.associateBy { it.id }
        assertEquals(true, byId.getValue("t1").done)
        assertEquals("Zwei neu", byId.getValue("t2").title)
        assertEquals("Drei", byId.getValue("t3").title)
        assertTrue(result.conflicts.isEmpty())
    }
}
