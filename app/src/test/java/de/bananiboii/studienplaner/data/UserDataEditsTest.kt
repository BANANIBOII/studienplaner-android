package de.bananiboii.studienplaner.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDataEditsTest {

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    private fun todo(id: String, done: Boolean = false) = Todo(
        id = id,
        title = "Blatt $id",
        type = "todo",
        module = "Mathe",
        priority = "hoch",
        date = "2026-12-22",
        endDate = "2026-12-23",
        time = "23:59",
        duration = 60,
        done = done,
        doneAt = null,
        subs = listOf(Subtask(id = "s1", title = "Teil 1")),
    )

    @Test
    fun toggleTodoDoneMarksDoneAndReopensWithoutLosingFields() {
        val now = utcMillis(2026, 12, 22, 10, 0)
        val data = UserData(
            events = listOf(Event(id = "e1", name = "Mathe")),
            todos = listOf(todo("t1"), todo("t2")),
            updatedAt = 100L,
        )

        val checked = UserDataEdits.toggleTodoDone(data, "t1", now)

        assertEquals(now, checked.updatedAt)
        assertEquals(listOf("e1"), checked.events.map { it.id })
        val first = checked.todos[0]
        assertTrue(first.done)
        assertEquals("2026-12-22T10:00:00.000Z", first.doneAt)
        assertEquals("Blatt t1", first.title)
        assertEquals("Mathe", first.module)
        assertEquals("hoch", first.priority)
        assertEquals("2026-12-23", first.endDate)
        assertEquals(60, first.duration)
        assertEquals(listOf("s1"), first.subs?.map { it.id })
        assertFalse(checked.todos[1].done)

        val reopened = UserDataEdits.toggleTodoDone(checked, "t1", now + 5000)

        assertEquals(now + 5000, reopened.updatedAt)
        val again = reopened.todos[0]
        assertFalse(again.done)
        assertNull(again.doneAt)
        assertEquals("Blatt t1", again.title)
        assertEquals(listOf("s1"), again.subs?.map { it.id })
    }

    @Test
    fun updateGradeGoalWritesWebFormatAndKeepsSettings() {
        val now = utcMillis(2026, 12, 22, 12, 0)
        val data = UserData(
            settings = Settings(
                semester = "WiSe 2026/27",
                gradeGoal = GradeGoal(
                    avg = 2.5,
                    ects = 180,
                    scenario = 2.0,
                    extras = JsonObject(mapOf("keep" to JsonPrimitive("ja"))),
                ),
                extras = JsonObject(mapOf("unknownSetting" to JsonPrimitive(1))),
            ),
            updatedAt = 100L,
        )

        val updated = UserDataEdits.updateGradeGoal(data, 2.46, 150, 1.8, now)
        assertEquals(now, updated.updatedAt)
        val goal = updated.settings.gradeGoal!!
        assertEquals(2.5, goal.avg, 0.0001)
        assertEquals(150, goal.ects)
        assertEquals(1.8, goal.scenario, 0.0001)
        assertEquals("ja", (goal.extras["keep"] as JsonPrimitive).content)
        assertEquals("WiSe 2026/27", updated.settings.semester)
        assertEquals("1", (updated.settings.extras["unknownSetting"] as JsonPrimitive).content)

        val json = UserDataJson.toJson(updated)
        val settingsJson = json["settings"] as JsonObject
        val goalJson = settingsJson["gradeGoal"] as JsonObject
        assertEquals("2.5", (goalJson["avg"] as JsonPrimitive).content)
        assertEquals("150", (goalJson["ects"] as JsonPrimitive).content)
        assertEquals("1.8", (goalJson["scenario"] as JsonPrimitive).content)
        assertEquals("ja", (goalJson["keep"] as JsonPrimitive).content)

        val parsed = UserDataJson.parse(json.toString())
        assertEquals(150, parsed.settings.gradeGoal!!.ects)
        assertEquals(1.8, parsed.settings.gradeGoal!!.scenario, 0.0001)
        assertEquals(2.5, parsed.settings.gradeGoal!!.avg, 0.0001)

        assertSame(updated, UserDataEdits.updateGradeGoal(updated, 6.0, 150, 2.0, now + 1))
        assertSame(updated, UserDataEdits.updateGradeGoal(updated, 2.0, 0, 2.0, now + 1))
        assertSame(updated, UserDataEdits.updateGradeGoal(updated, 2.5, 150, 1.8, now + 1))
    }

    @Test
    fun toggleTodoWithUnknownIdReturnsSameDocument() {
        val data = UserData(todos = listOf(todo("t1")), updatedAt = 100L)
        val result = UserDataEdits.toggleTodoDone(data, "fehlt", 200L)
        assertSame(data, result)
    }

    @Test
    fun upsertEventAddsNewEventAndReplacesExistingInPlace() {
        val now = utcMillis(2026, 12, 22, 11, 0)
        val original = Event(
            id = "e1",
            name = "Mathe",
            date = "2026-12-22",
            start = 480,
            end = 540,
            room = "A1",
            topicId = "t1",
            cancelled = false,
        )
        val other = Event(id = "e2", name = "Physik", date = "2026-12-23", start = 600, end = 660)
        val data = UserData(events = listOf(original, other), updatedAt = 100L)

        val edited = original.copy(name = "Mathe II", date = "2026-12-24", start = 540, end = 630, room = "B1", desc = "Notiz")
        val updated = UserDataEdits.upsertEvent(data, edited, now)

        assertEquals(now, updated.updatedAt)
        assertEquals(listOf("e1", "e2"), updated.events.map { it.id })
        assertEquals("Mathe II", updated.events[0].name)
        assertEquals("2026-12-24", updated.events[0].date)
        assertEquals(540, updated.events[0].start)
        assertEquals(630, updated.events[0].end)
        assertEquals("B1", updated.events[0].room)
        assertEquals("Notiz", updated.events[0].desc)
        assertEquals("t1", updated.events[0].topicId)
        assertEquals(false, updated.events[0].cancelled)
        assertEquals(other, updated.events[1])

        val created = Event(id = "evt-neu", name = "Chemie", date = "2026-12-25", start = 480, end = 570, room = "C3", desc = "Kurz")
        val added = UserDataEdits.upsertEvent(updated, created, now + 1000)

        assertEquals(now + 1000, added.updatedAt)
        assertEquals(listOf("e1", "e2", "evt-neu"), added.events.map { it.id })
        assertEquals(created, added.events[2])
    }

    @Test
    fun applyCancelRangeMarksOnlyEventsOfLectureInRangeAsCancelledAndKeepsAll() {
        val now = utcMillis(2026, 12, 23, 9, 0)
        val reminder = EventReminder(id = "r1", before = 15, title = "Mathe")
        val events = listOf(
            Event(id = "e1", name = "Mathe", date = "2026-12-21", start = 480, end = 570, cancelled = null),
            Event(
                id = "e2",
                name = "Mathe",
                date = "2026-12-22",
                start = 480,
                end = 570,
                room = "A1",
                desc = "Notiz",
                topicId = "t1",
                short = "MA",
                dozent = "Dr. X",
                reminders = listOf(reminder),
            ),
            Event(id = "e3", name = "Mathe", date = "2026-12-23", start = 600, end = 690, cancelled = false),
            Event(id = "e4", name = "Mathe", date = "2026-12-24", start = 480, end = 570),
            Event(id = "e5", name = "Physik", date = "2026-12-22", start = 480, end = 570),
        )
        val data = UserData(events = events, updatedAt = 100L)

        val updated = UserDataEdits.applyCancelRange(
            data,
            eventId = "e2",
            edit = CancelRangeEdit(cancel = true, vonIso = "2026-12-22", bisIso = "2026-12-23"),
            nowMillis = now,
            newId = "evt-neu",
        )

        assertEquals(now, updated.updatedAt)
        assertEquals(5, updated.events.size)
        assertEquals(listOf("e1", "e2", "e3", "e4", "e5"), updated.events.map { it.id })
        assertNull(updated.events.first { it.id == "e1" }.cancelled)
        val e2 = updated.events.first { it.id == "e2" }
        assertEquals(true, e2.cancelled)
        assertEquals("A1", e2.room)
        assertEquals("Notiz", e2.desc)
        assertEquals("t1", e2.topicId)
        assertEquals("MA", e2.short)
        assertEquals("Dr. X", e2.dozent)
        assertEquals(listOf(reminder), e2.reminders)
        assertEquals(true, updated.events.first { it.id == "e3" }.cancelled)
        assertNull(updated.events.first { it.id == "e4" }.cancelled)
        assertNull(updated.events.first { it.id == "e5" }.cancelled)
    }

    @Test
    fun applyCancelRangeSwapsReversedDatesAndRestoreSetsCancelledFalse() {
        val now = utcMillis(2026, 12, 23, 9, 0)
        val data = UserData(
            events = listOf(
                Event(id = "e1", name = "Mathe", date = "2026-12-21", start = 480, end = 570, cancelled = true),
                Event(id = "e2", name = "Mathe", date = "2026-12-22", start = 480, end = 570, cancelled = false),
                Event(id = "e3", name = "Mathe", date = "2026-12-25", start = 480, end = 570, cancelled = null),
            ),
            updatedAt = 100L,
        )

        val cancelled = UserDataEdits.applyCancelRange(
            data,
            eventId = "e1",
            edit = CancelRangeEdit(cancel = true, vonIso = "2026-12-23", bisIso = "2026-12-21"),
            nowMillis = now,
        )
        assertEquals(true, cancelled.events.first { it.id == "e1" }.cancelled)
        assertEquals(true, cancelled.events.first { it.id == "e2" }.cancelled)
        assertNull(cancelled.events.first { it.id == "e3" }.cancelled)

        val restored = UserDataEdits.applyCancelRange(
            cancelled,
            eventId = "e1",
            edit = CancelRangeEdit(cancel = false, vonIso = "2026-12-21", bisIso = "2026-12-22"),
            nowMillis = now + 1000,
        )
        assertEquals(now + 1000, restored.updatedAt)
        assertEquals(false, restored.events.first { it.id == "e1" }.cancelled)
        assertEquals(false, restored.events.first { it.id == "e2" }.cancelled)
        assertNull(restored.events.first { it.id == "e3" }.cancelled)
    }

    @Test
    fun applyCancelRangeAddsReplacementLikeWebAndSkipsWhenNothingChanges() {
        val now = utcMillis(2026, 12, 23, 9, 0)
        val template = Event(
            id = "e2",
            name = "Mathe",
            date = "2026-12-22",
            start = 480,
            end = 570,
            room = "A1",
            topicId = "t1",
            cancelled = null,
        )
        val data = UserData(events = listOf(template), updatedAt = 100L)

        val withTime = UserDataEdits.applyCancelRange(
            data,
            eventId = "e2",
            edit = CancelRangeEdit(
                cancel = true,
                vonIso = "2026-12-22",
                bisIso = "2026-12-23",
                ersatzDatumIso = "2027-01-12",
                ersatzUhrzeitMin = 10 * 60,
            ),
            nowMillis = now,
            newId = "evt-ersatz",
        )
        assertEquals(listOf("e2", "evt-ersatz"), withTime.events.map { it.id })
        assertEquals(true, withTime.events[0].cancelled)
        val replacement = withTime.events[1]
        assertEquals("Mathe", replacement.name)
        assertEquals("2027-01-12", replacement.date)
        assertEquals(10 * 60, replacement.start)
        assertEquals(10 * 60 + 90, replacement.end)
        assertEquals(false, replacement.cancelled)
        assertEquals("A1", replacement.room)
        assertEquals("t1", replacement.topicId)

        val cancelledOnly = UserDataEdits.applyCancelRange(
            data,
            eventId = "e2",
            edit = CancelRangeEdit(cancel = true, vonIso = "2026-12-22", bisIso = "2026-12-22", ersatzDatumIso = "2027-01-12"),
            nowMillis = now,
            newId = "evt-ersatz2",
        )
        assertEquals(480, cancelledOnly.events[1].start)
        assertEquals(570, cancelledOnly.events[1].end)

        val unchangedRestore = UserDataEdits.applyCancelRange(
            data,
            eventId = "e2",
            edit = CancelRangeEdit(cancel = false, vonIso = "2027-02-01", bisIso = "2027-02-02"),
            nowMillis = now,
        )
        assertSame(data, unchangedRestore)
        assertSame(
            data,
            UserDataEdits.applyCancelRange(
                data,
                eventId = "fehlt",
                edit = CancelRangeEdit(cancel = true, vonIso = "2026-12-22", bisIso = "2026-12-23"),
                nowMillis = now,
            ),
        )
    }

    @Test
    fun upsertTodoAddsNewTodoAndEditsExistingWithoutLosingFields() {
        val now = utcMillis(2026, 12, 22, 12, 0)
        val existing = todo("t1", done = true).copy(
            doneAt = "2026-12-22T09:00:00.000Z",
            priority = "hoch",
            endDate = "2026-12-23",
            subs = listOf(Subtask(id = "s1", title = "Teil 1")),
            extras = JsonObject(mapOf("extraTodo" to JsonPrimitive("bleibt"))),
        )
        val data = UserData(todos = listOf(existing, todo("t2")), updatedAt = 100L)
        val edited = existing.copy(title = "Blatt neu", type = "abgabe", date = "2026-12-24", module = "Physik")

        val updated = UserDataEdits.upsertTodo(data, edited, now)

        assertEquals(now, updated.updatedAt)
        assertEquals(listOf("t1", "t2"), updated.todos.map { it.id })
        val first = updated.todos[0]
        assertEquals("Blatt neu", first.title)
        assertEquals("abgabe", first.type)
        assertEquals("2026-12-24", first.date)
        assertEquals("Physik", first.module)
        assertTrue(first.done)
        assertEquals("2026-12-22T09:00:00.000Z", first.doneAt)
        assertEquals("hoch", first.priority)
        assertEquals(listOf("s1"), first.subs?.map { it.id })
        assertEquals("bleibt", (first.extras["extraTodo"] as JsonPrimitive).content)

        val created = Todo(
            id = "todo-neu",
            title = "Neu",
            type = "klausur",
            date = "2026-12-25",
            module = null,
            done = false,
        )
        val added = UserDataEdits.upsertTodo(updated, created, now + 1000)

        assertEquals(now + 1000, added.updatedAt)
        assertEquals(listOf("t1", "t2", "todo-neu"), added.todos.map { it.id })
        assertEquals(created, added.todos[2])
    }

    @Test
    fun applyTodoDateDropChangesOnlyDateLikeWeb() {
        val now = utcMillis(2026, 12, 28, 10, 0)
        val original = todo("t1", done = true).copy(
            doneAt = "2026-12-22T09:00:00.000Z",
            extras = JsonObject(mapOf("extraTodo" to JsonPrimitive("bleibt"))),
        )
        val other = todo("t2")
        val data = UserData(todos = listOf(original, other), updatedAt = 100L)

        val dropped = UserDataEdits.applyTodoDateDrop(data, "t1", "2026-12-28", now)

        assertEquals(now, dropped.updatedAt)
        assertEquals(listOf("t1", "t2"), dropped.todos.map { it.id })
        val changed = dropped.todos[0]
        // Nur `date` ändert sich; `endDate`, `time`, Rest und das ISO-Format bleiben unverändert.
        assertEquals(original.copy(date = "2026-12-28"), changed)
        assertEquals("2026-12-28", changed.date)
        assertEquals("2026-12-23", changed.endDate)
        assertEquals("23:59", changed.time)
        assertEquals("hoch", changed.priority)
        assertEquals("Mathe", changed.module)
        assertEquals(60, changed.duration)
        assertTrue(changed.done)
        assertEquals("2026-12-22T09:00:00.000Z", changed.doneAt)
        assertEquals(listOf("s1"), changed.subs?.map { it.id })
        assertEquals("bleibt", (changed.extras["extraTodo"] as JsonPrimitive).content)
        assertEquals(other, dropped.todos[1])
        val json = UserDataJson.todoToJson(changed)
        assertEquals("2026-12-28", (json["date"] as JsonPrimitive).content)
        assertEquals("2026-12-23", (json["endDate"] as JsonPrimitive).content)

        // Gleiches Ziel oder unbekannte id: keine Änderung, dasselbe Dokument.
        assertSame(data, UserDataEdits.applyTodoDateDrop(data, "t1", "2026-12-22", now + 1))
        assertSame(data, UserDataEdits.applyTodoDateDrop(data, "fehlt", "2026-12-28", now + 2))
        val cleared = UserDataEdits.applyTodoDateDrop(data, "t1", "", now + 3)
        assertEquals("", cleared.todos[0].date)
        assertEquals(original.endDate, cleared.todos[0].endDate)
    }

    @Test
    fun deleteEventMovesToTrashAndRestoreBringsItBack() {
        val now = utcMillis(2026, 12, 22, 13, 0)
        val event = Event(
            id = "e1",
            name = "Mathe",
            date = "2026-12-22",
            start = 480,
            end = 540,
            room = "A1",
            desc = "Kurz",
            topicId = "top1",
            cancelled = true,
        )
        val data = UserData(events = listOf(event), todos = listOf(todo("t1")), updatedAt = 100L)

        val deleted = UserDataEdits.deleteEvent(data, "e1", now)

        assertEquals(now, deleted.updatedAt)
        assertTrue(deleted.events.isEmpty())
        assertEquals(listOf("t1"), deleted.todos.map { it.id })
        val item = deleted.trash.single()
        assertEquals("event", item.type)
        assertEquals(now, item.deletedAt)
        assertNull(item.extra)
        assertTrue(item.data is JsonObject)

        val stored = UserDataJson.parse(UserDataJson.toJson(deleted))
        val trashId = stored.trash.single().id
        val restored = UserDataEdits.restoreTrash(stored, trashId, now + 1000)

        assertEquals(now + 1000, restored.updatedAt)
        assertTrue(restored.trash.isEmpty())
        assertEquals(listOf("e1"), restored.events.map { it.id })
        val back = restored.events.single()
        assertEquals("Mathe", back.name)
        assertEquals("2026-12-22", back.date)
        assertEquals(480, back.start)
        assertEquals(540, back.end)
        assertEquals("A1", back.room)
        assertEquals("Kurz", back.desc)
        assertEquals("top1", back.topicId)
        assertEquals(true, back.cancelled)
    }

    @Test
    fun deleteTodoMovesToTrashRestoresAndCanBeDeletedForever() {
        val now = utcMillis(2026, 12, 22, 14, 0)
        val data = UserData(todos = listOf(todo("t1"), todo("t2")), updatedAt = 100L)

        val deleted = UserDataEdits.deleteTodo(data, "t1", now)

        assertEquals(now, deleted.updatedAt)
        assertEquals(listOf("t2"), deleted.todos.map { it.id })
        val item = deleted.trash.single()
        assertEquals("todo", item.type)
        assertEquals(now, item.deletedAt)
        assertNull(item.extra)

        val stored = UserDataJson.parse(UserDataJson.toJson(deleted))
        val trashId = stored.trash.single().id
        val restored = UserDataEdits.restoreTrash(stored, trashId, now + 1000)

        assertEquals(now + 1000, restored.updatedAt)
        assertTrue(restored.trash.isEmpty())
        assertEquals(listOf("t2", "t1"), restored.todos.map { it.id })
        val back = restored.todos.first { it.id == "t1" }
        assertEquals("Blatt t1", back.title)
        assertEquals("todo", back.type)
        assertEquals("2026-12-22", back.date)
        assertFalse(back.done)

        val deletedAgain = UserDataEdits.deleteTodo(restored, "t1", now + 2000)
        val secondTrashId = deletedAgain.trash.single().id
        val permanent = UserDataEdits.deleteTrashItem(deletedAgain, secondTrashId, now + 3000)

        assertEquals(now + 3000, permanent.updatedAt)
        assertTrue(permanent.trash.isEmpty())
        assertEquals(listOf("t2"), permanent.todos.map { it.id })
    }

    @Test
    fun restoreTrashIgnoresUnsupportedTypesAndPermanentDeleteRemovesThem() {
        val now = utcMillis(2026, 12, 22, 15, 0)
        val item = TrashItem(
            id = "tr-card",
            type = "card",
            data = JsonObject(mapOf("id" to JsonPrimitive("c1"), "title" to JsonPrimitive("Moodle"))),
            deletedAt = now,
        )
        val data = UserData(trash = listOf(item), updatedAt = 100L)

        assertSame(data, UserDataEdits.restoreTrash(data, "tr-card", now + 1000))

        val removed = UserDataEdits.deleteTrashItem(data, "tr-card", now + 2000)
        assertTrue(removed.trash.isEmpty())
        assertEquals(now + 2000, removed.updatedAt)
        assertEquals(emptyList<Event>(), removed.events)
    }

    @Test
    fun upsertModuleAddsAndRenamesWithEventsTodosChildrenAndContent() {
        val now = utcMillis(2026, 12, 22, 16, 0)
        val existing = Module(
            color = "#2dd4bf",
            ects = 5.0,
            grade = null,
            topics = listOf(Topic(id = "t1", title = "Thema", stand = "offen")),
            notes = listOf(Note(id = "n1", done = "Text")),
            links = listOf(Link(id = "l1", title = "Skript", url = "https://example.com")),
            luecken = listOf(TopicGap(id = "g1", text = "Lücke")),
            extras = JsonObject(mapOf("unknownModule" to JsonPrimitive("bleibt"))),
        )
        val data = UserData(
            modules = linkedMapOf("Mathe" to existing, "Übung" to Module(zu = "Mathe")),
            events = listOf(Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 540)),
            todos = listOf(todo("t1").copy(module = "Mathe")),
            updatedAt = 100L,
        )
        val edited = existing.copy(color = "#f59e0b", ects = 6.0, grade = 2.0, archived = true)

        val renamed = UserDataEdits.upsertModule(data, "Analysis", edited, "Mathe", now)

        assertEquals(now, renamed.updatedAt)
        assertEquals(listOf("Analysis", "Übung"), renamed.modules.keys.toList())
        val analysis = renamed.modules.getValue("Analysis")
        assertEquals("#f59e0b", analysis.color)
        assertEquals(6.0, analysis.ects!!, 0.0001)
        assertEquals(2.0, analysis.grade!!, 0.0001)
        assertEquals(true, analysis.archived)
        assertEquals(listOf("t1"), analysis.topics.map { it.id })
        assertEquals(listOf("n1"), analysis.notes.map { it.id })
        assertEquals(listOf("l1"), analysis.links?.map { it.id })
        assertEquals(listOf("g1"), analysis.luecken?.map { it.id })
        assertEquals("bleibt", (analysis.extras["unknownModule"] as JsonPrimitive).content)
        assertEquals("Analysis", renamed.modules.getValue("Übung").zu)
        assertEquals("Analysis", renamed.events.single().name)
        assertEquals("Analysis", renamed.todos.single().module)

        val added = UserDataEdits.upsertModule(renamed, "Physik", Module(color = "#60a5fa"), null, now + 1000)
        assertEquals(now + 1000, added.updatedAt)
        assertEquals(setOf("Analysis", "Übung", "Physik"), added.modules.keys)
        assertSame(added, UserDataEdits.upsertModule(added, "Physik", Module(), null, now + 2000))
        assertEquals(listOf("Analysis", "Übung"), renamed.modules.keys.toList())
    }

    @Test
    fun deleteModuleMovesToTrashLikeWebAppAndRestoreWorks() {
        val now = utcMillis(2026, 12, 22, 17, 0)
        val module = Module(
            color = "#2dd4bf",
            grade = 1.3,
            ects = 6.0,
            topics = listOf(Topic(id = "t1", title = "Thema", stand = "dran")),
            notes = listOf(Note(id = "n1", date = "2026-12-22", done = "Text")),
            links = listOf(Link(id = "l1", title = "Skript", url = "https://example.com")),
            luecken = listOf(TopicGap(id = "g1", text = "Lücke")),
        )
        val data = UserData(modules = mapOf("Mathe" to module), updatedAt = 100L)

        val deleted = UserDataEdits.deleteModule(data, "Mathe", now)

        assertEquals(now, deleted.updatedAt)
        assertTrue(deleted.modules.isEmpty())
        val item = deleted.trash.single()
        assertEquals("module", item.type)
        assertEquals(now, item.deletedAt)
        val payload = item.data as JsonObject
        assertEquals(setOf("color", "topics", "notes"), payload.keys)
        assertEquals("#2dd4bf", (payload["color"] as JsonPrimitive).content)
        val extra = item.extra as JsonObject
        assertEquals("Mathe", (extra["name"] as JsonPrimitive).content)

        val stored = UserDataJson.parse(UserDataJson.toJson(deleted))
        val trashId = stored.trash.single().id
        val restored = UserDataEdits.restoreTrash(stored, trashId, now + 1000)

        assertEquals(now + 1000, restored.updatedAt)
        assertTrue(restored.trash.isEmpty())
        val back = restored.modules.getValue("Mathe")
        assertEquals("#2dd4bf", back.color)
        assertEquals(listOf("t1"), back.topics.map { it.id })
        assertEquals(listOf("n1"), back.notes.map { it.id })
        assertNull(back.grade)
        assertNull(back.links)

        val existing = Module(
            color = "#f59e0b",
            grade = 2.0,
            topics = listOf(Topic(id = "t2", title = "Bestehend")),
            notes = listOf(Note(id = "n2", done = "Alt")),
        )
        val withExisting = UserData(modules = mapOf("Mathe" to existing), trash = deleted.trash, updatedAt = 100L)
        val merged = UserDataEdits.restoreTrash(withExisting, deleted.trash.single().id, now + 2000)

        val combined = merged.modules.getValue("Mathe")
        assertEquals("#f59e0b", combined.color)
        assertEquals(2.0, combined.grade!!, 0.0001)
        assertEquals(listOf("t2", "t1"), combined.topics.map { it.id })
        assertEquals(listOf("n2", "n1"), combined.notes.map { it.id })
        assertTrue(merged.trash.isEmpty())
    }

    @Test
    fun topicsCanBeAddedToggledAndDeleted() {
        val now = utcMillis(2026, 12, 22, 18, 0)
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    topics = listOf(
                        Topic(
                            id = "t1",
                            title = "Alt",
                            stand = "offen",
                            luecken = listOf(TopicGap(id = "g1", text = "Lücke", done = false)),
                        ),
                    ),
                    notes = listOf(Note(id = "n1", done = "Text", topicId = "t1"), Note(id = "n2", done = "Frei")),
                ),
            ),
            updatedAt = 100L,
        )

        val added = UserDataEdits.addTopic(data, "Mathe", "  Neu  ", now)
        assertEquals(now, added.updatedAt)
        val newTopic = added.modules.getValue("Mathe").topics.last()
        assertTrue(newTopic.id.startsWith("topic-"))
        assertEquals("Neu", newTopic.title)
        assertEquals("offen", newTopic.stand)
        assertEquals(2, added.modules.getValue("Mathe").topics.size)
        assertSame(added, UserDataEdits.addTopic(added, "Mathe", "   ", now + 1))

        val done = UserDataEdits.toggleTopicDone(added, "Mathe", newTopic.id, now + 1000)
        assertEquals("fertig", done.modules.getValue("Mathe").topics.last().stand)
        val reopened = UserDataEdits.toggleTopicDone(done, "Mathe", newTopic.id, now + 2000)
        assertEquals("offen", reopened.modules.getValue("Mathe").topics.last().stand)
        val oldDone = UserDataEdits.toggleTopicDone(reopened, "Mathe", "t1", now + 3000)
        val oldTopic = oldDone.modules.getValue("Mathe").topics.first()
        assertEquals("fertig", oldTopic.stand)
        assertEquals(listOf("g1"), oldTopic.luecken?.map { it.id })

        val removed = UserDataEdits.deleteTopic(oldDone, "Mathe", "t1", now + 4000)
        assertEquals(listOf(newTopic.id), removed.modules.getValue("Mathe").topics.map { it.id })
        assertNull(removed.modules.getValue("Mathe").notes.first { it.id == "n1" }.topicId)
        assertEquals("Frei", removed.modules.getValue("Mathe").notes.first { it.id == "n2" }.done)
    }

    @Test
    fun moduleNotesCanBeAddedAndEditedAsMultilineText() {
        val now = utcMillis(2026, 12, 22, 19, 0)
        val originalNote = Note(
            id = "n1",
            date = "2026-12-01",
            done = "Alt",
            todo = "Offen",
            unklar = "Frage",
            unklarList = listOf(NoteGap(id = "u1", text = "Frage")),
        )
        val data = UserData(
            modules = mapOf("Mathe" to Module(notes = listOf(originalNote.copy(topicId = "t1", created = 5L)))),
            updatedAt = 100L,
        )

        val added = UserDataEdits.addModuleNote(data, "Mathe", "  Zeile 1\nZeile 2  ", "2026-12-22", now)

        assertEquals(now, added.updatedAt)
        val notes = added.modules.getValue("Mathe").notes
        assertEquals(2, notes.size)
        val newNote = notes.last()
        assertTrue(newNote.id.startsWith("note-"))
        assertEquals("2026-12-22", newNote.date)
        assertEquals("Zeile 1\nZeile 2", newNote.done)
        assertEquals("", newNote.todo)
        assertEquals("", newNote.unklar)
        assertEquals(emptyList<NoteGap>(), newNote.unklarList)
        assertEquals(now, newNote.created)
        assertSame(added, UserDataEdits.addModuleNote(added, "Mathe", " ", "2026-12-22", now + 1))

        val edited = UserDataEdits.updateModuleNote(added, "Mathe", "n1", "  Neu 1\nNeu 2  ", now + 1000)

        assertEquals(now + 1000, edited.updatedAt)
        val changed = edited.modules.getValue("Mathe").notes.first { it.id == "n1" }
        assertEquals("Neu 1\nNeu 2", changed.done)
        assertEquals("2026-12-01", changed.date)
        assertEquals("Offen", changed.todo)
        assertEquals("Frage", changed.unklar)
        assertEquals(listOf("u1"), changed.unklarList?.map { it.id })
        assertEquals("t1", changed.topicId)
        assertEquals(5L, changed.created)
    }

    @Test
    fun moduleGapsAndLinkedGapsCanBeAddedToggledAndDeleted() {
        val now = utcMillis(2026, 12, 22, 20, 0)
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    topics = listOf(
                        Topic(
                            id = "t1",
                            title = "Thema",
                            luecken = listOf(TopicGap(id = "tg1", text = "Themenlücke", done = false)),
                        ),
                    ),
                    notes = listOf(
                        Note(id = "n1", done = "Text", unklar = "Alttext", unklarList = null),
                        Note(
                            id = "n2",
                            done = "Text 2",
                            unklar = "Frage",
                            unklarList = listOf(NoteGap(id = "ng1", text = "Frage", done = false)),
                        ),
                    ),
                ),
            ),
            updatedAt = 100L,
        )

        val added = UserDataEdits.addModuleGap(data, "Mathe", "  Modullücke  ", now)
        assertEquals(now, added.updatedAt)
        val moduleGap = added.modules.getValue("Mathe").luecken!!.single()
        assertTrue(moduleGap.id.startsWith("gap-"))
        assertEquals("Modullücke", moduleGap.text)
        assertFalse(moduleGap.done)
        assertSame(added, UserDataEdits.addModuleGap(added, "Mathe", " ", now + 1))

        val moduleToggled = UserDataEdits.toggleGap(added, "Mathe", "module:${moduleGap.id}", now + 1000)
        assertTrue(moduleToggled.modules.getValue("Mathe").luecken!!.single().done)

        val topicToggled = UserDataEdits.toggleGap(moduleToggled, "Mathe", "topic:t1:tg1", now + 2000)
        assertTrue(topicToggled.modules.getValue("Mathe").topics.single().luecken!!.single().done)

        val legacyToggled = UserDataEdits.toggleGap(topicToggled, "Mathe", "note-text:n1", now + 3000)
        val convertedNote = legacyToggled.modules.getValue("Mathe").notes.first { it.id == "n1" }
        assertEquals("", convertedNote.unklar)
        val converted = convertedNote.unklarList!!.single()
        assertEquals("Alttext", converted.text)
        assertTrue(converted.done)
        assertEquals("Alttext", legacyToggled.modules.getValue("Mathe").notes.first { it.id == "n1" }.let { note ->
            note.unklarList!!.single().text
        })

        val legacyReopened = UserDataEdits.toggleGap(legacyToggled, "Mathe", "note:n1:${converted.id}", now + 4000)
        val reopenedNote = legacyReopened.modules.getValue("Mathe").notes.first { it.id == "n1" }
        assertFalse(reopenedNote.unklarList!!.single().done)
        assertEquals("Alttext", reopenedNote.unklar)

        val noteToggled = UserDataEdits.toggleGap(legacyReopened, "Mathe", "note:n2:ng1", now + 5000)
        val closedNote = noteToggled.modules.getValue("Mathe").notes.first { it.id == "n2" }
        assertTrue(closedNote.unklarList!!.single().done)
        assertEquals("", closedNote.unklar)

        val noteGapDeleted = UserDataEdits.deleteGap(noteToggled, "Mathe", "note:n2:ng1", now + 6000)
        val noGapNote = noteGapDeleted.modules.getValue("Mathe").notes.first { it.id == "n2" }
        assertTrue(noGapNote.unklarList!!.isEmpty())
        assertEquals("", noGapNote.unklar)

        val moduleGapDeleted = UserDataEdits.deleteGap(noteGapDeleted, "Mathe", "module:${moduleGap.id}", now + 7000)
        assertNull(moduleGapDeleted.modules.getValue("Mathe").luecken)
        val topicGapDeleted = UserDataEdits.deleteGap(moduleGapDeleted, "Mathe", "topic:t1:tg1", now + 8000)
        assertNull(topicGapDeleted.modules.getValue("Mathe").topics.single().luecken)
        assertEquals(now + 8000, topicGapDeleted.updatedAt)
    }

    @Test
    fun linksCanBeUpsertedAndDeleted() {
        val now = utcMillis(2026, 12, 22, 21, 0)
        val data = UserData(modules = mapOf("Mathe" to Module(links = null)), updatedAt = 100L)
        val first = Link(id = "l1", title = "Skript", url = "https://example.com")
        val second = Link(id = "l2", title = "Video", url = "https://video.example")

        val added = UserDataEdits.upsertModuleLink(data, "Mathe", first, now)
        assertEquals(now, added.updatedAt)
        assertEquals(listOf("l1"), added.modules.getValue("Mathe").links?.map { it.id })

        val addedSecond = UserDataEdits.upsertModuleLink(added, "Mathe", second, now + 1000)
        assertEquals(listOf("l1", "l2"), addedSecond.modules.getValue("Mathe").links?.map { it.id })

        val edited = first.copy(title = "Skript neu", url = "https://neu.example")
        val updated = UserDataEdits.upsertModuleLink(addedSecond, "Mathe", edited, now + 2000)
        val links = updated.modules.getValue("Mathe").links!!
        assertEquals(listOf("l1", "l2"), links.map { it.id })
        assertEquals("Skript neu", links[0].title)
        assertEquals("https://neu.example", links[0].url)

        val deleted = UserDataEdits.deleteModuleLink(updated, "Mathe", "l1", now + 3000)
        assertEquals(listOf("l2"), deleted.modules.getValue("Mathe").links?.map { it.id })
        assertSame(deleted, UserDataEdits.deleteModuleLink(deleted, "Mathe", "fehlt", now + 4000))
    }

    @Test
    fun customCardsCanBeAddedEditedAndMovedToTrash() {
        val now = utcMillis(2026, 12, 22, 21, 30)
        val data = UserData(updatedAt = 100L)
        val (added, id) = UserDataEdits.addCard(
            data = data,
            title = "  Moodle ",
            url = "https://moodle.example",
            note = "Kurs",
            color = "#60a5fa",
            nowMillis = now,
        )
        assertEquals(now, added.updatedAt)
        val card = added.cards.single()
        assertEquals(id, card.id)
        assertEquals("Moodle", card.title)
        assertEquals("https://moodle.example", card.url)
        assertEquals("Kurs", card.note)
        assertEquals("#60a5fa", card.color)

        val withExtra = added.copy(
            cards = listOf(
                added.cards.single().copy(
                    module = "Mathe",
                    nextReview = "2026-12-23",
                    wdhIv = 3,
                    extras = JsonObject(mapOf("keep" to JsonPrimitive("ja"))),
                ),
            ),
        )
        val updatedDoc = UserDataEdits.updateCard(
            data = withExtra,
            cardId = id,
            title = "Moodle neu",
            url = "https://neu.example",
            note = "",
            color = "#22c55e",
            nowMillis = now + 1000,
        )
        val updatedCard = updatedDoc.cards.single()
        assertEquals("Moodle neu", updatedCard.title)
        assertEquals("https://neu.example", updatedCard.url)
        assertEquals("", updatedCard.note)
        assertEquals("#22c55e", updatedCard.color)
        assertEquals("Mathe", updatedCard.module)
        assertEquals("2026-12-23", updatedCard.nextReview)
        assertEquals(3, updatedCard.wdhIv)
        assertEquals("ja", updatedCard.extras["keep"]?.let { (it as JsonPrimitive).contentOrNull })
        assertSame(withExtra, UserDataEdits.updateCard(withExtra, "fehlt", "X", "", "", "", now))

        val deleted = UserDataEdits.deleteCard(updatedDoc, id, now + 2000)
        assertTrue(deleted.cards.isEmpty())
        assertEquals(now + 2000, deleted.updatedAt)
        val trash = deleted.trash.single()
        assertEquals("card", trash.type)
        assertEquals(now + 2000, trash.deletedAt)
        val trashData = trash.data as JsonObject
        assertEquals(id, (trashData["id"] as JsonPrimitive).contentOrNull)
        assertEquals("Moodle neu", (trashData["title"] as JsonPrimitive).contentOrNull)
        assertSame(updatedDoc, UserDataEdits.deleteCard(updatedDoc, "fehlt", now))

        assertEquals("https://moodle.example", UserDataEdits.cardUrl("moodle.example"))
        assertEquals("http://x.de", UserDataEdits.cardUrl(" http://x.de "))
        assertEquals("", UserDataEdits.cardUrl("   "))
    }

    @Test
    fun coachGoalTopicRenameGapAndTopicNotesFollowWebFormat() {
        val now = utcMillis(2026, 12, 22, 20, 0)
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    topics = listOf(
                        Topic(id = "t1", title = "Alt", stand = "offen", sicher = "wackelig"),
                        Topic(id = "t2", title = "Fertig", stand = "fertig"),
                    ),
                    notes = listOf(Note(id = "n1", done = "Text", topicId = "t1")),
                ),
            ),
            settings = Settings(coachGoal = 3),
            updatedAt = 100L,
        )

        val goal8 = UserDataEdits.updateCoachGoal(data, 8, now)
        assertEquals(8, goal8.settings.coachGoal)
        assertEquals(now, goal8.updatedAt)
        assertSame(data, UserDataEdits.updateCoachGoal(data, 0, now + 1))
        assertEquals(1, UserDataEdits.updateCoachGoal(data, -2, now + 2).settings.coachGoal)
        assertSame(goal8, UserDataEdits.updateCoachGoal(goal8, 8, now + 3))
        assertEquals(3, data.settings.coachGoal)

        val renamed = UserDataEdits.renameTopic(data, "Mathe", "t1", "  Vektorräume  ", now + 10)
        val renamedTopic = renamed.modules.getValue("Mathe").topics.first()
        assertEquals("Vektorräume", renamedTopic.title)
        assertEquals("wackelig", renamedTopic.sicher)
        assertEquals(now + 10, renamed.updatedAt)
        assertSame(renamed, UserDataEdits.renameTopic(renamed, "Mathe", "t1", "   ", now + 11))
        assertSame(renamed, UserDataEdits.renameTopic(renamed, "Mathe", "fehlt", "X", now + 12))

        val withGap = UserDataEdits.addTopicGap(renamed, "Mathe", "t1", "  Basiswechsel  ", now + 20)
        val t1 = withGap.modules.getValue("Mathe").topics.first()
        assertEquals("dran", t1.stand)
        val gap = t1.luecken.orEmpty().single()
        assertTrue(gap.id.startsWith("gap-"))
        assertEquals("Basiswechsel", gap.text)
        assertEquals(false, gap.done)
        val withGapDone = UserDataEdits.addTopicGap(withGap, "Mathe", "t2", "Noch was", now + 21)
        assertEquals("fertig", withGapDone.modules.getValue("Mathe").topics.first { it.id == "t2" }.stand)
        assertSame(withGapDone, UserDataEdits.addTopicGap(withGapDone, "Mathe", "t2", " ", now + 22))

        val withNote = UserDataEdits.addModuleNote(
            withGapDone,
            "Mathe",
            "  Neuer Eintrag  ",
            "2026-12-22",
            now + 30,
            "t2",
        )
        val notes = withNote.modules.getValue("Mathe").notes
        assertEquals(2, notes.size)
        val topicNote = notes.last()
        assertEquals("Neuer Eintrag", topicNote.done)
        assertEquals("2026-12-22", topicNote.date)
        assertEquals("t2", topicNote.topicId)
        assertEquals("t1", notes.first { it.id == "n1" }.topicId)
        val invalidLink = UserDataEdits.addModuleNote(
            withNote,
            "Mathe",
            "Ohne Thema",
            "2026-12-22",
            now + 31,
            "fehlt",
        )
        assertNull(invalidLink.modules.getValue("Mathe").notes.last().topicId)

        val deleted = UserDataEdits.deleteModuleNote(withNote, "Mathe", "n1", now + 40)
        assertEquals(listOf(topicNote.id), deleted.modules.getValue("Mathe").notes.map { it.id })
        assertEquals(now + 40, deleted.updatedAt)
        assertSame(deleted, UserDataEdits.deleteModuleNote(deleted, "Mathe", "n1", now + 41))

        val afterDeleteTopic = UserDataEdits.deleteTopic(withNote, "Mathe", "t2", now + 42)
        val kept = afterDeleteTopic.modules.getValue("Mathe").notes.first { it.id == topicNote.id }
        assertNull(kept.topicId)
        assertEquals("Neuer Eintrag", kept.done)
    }
}
