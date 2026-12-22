package de.bananiboii.studienplaner.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private const val TEST_TODO = "Test-To-Do"

private fun UserData.findTestTodo(): Todo? = todos.firstOrNull { it.title == TEST_TODO }

class UserDataRepositoryTest {

    private val session = AuthSession(
        accessToken = "access-token",
        refreshToken = "refresh-token",
        expiresAtEpochSeconds = 4_000_000_000L,
        userId = "user-1",
        email = "test@example.com",
    )

    private var now = 1_766_400_000_000L

    private val api = FakeUserDataApi()
    private val store = InMemoryUserDataLocalStore()
    private val authRepository = AuthRepository(
        api = NoopAuthApi(),
        sessionStore = DummySessionStore(),
        clock = { 1_000L },
    )
    private val repository = UserDataRepository(
        api = api,
        authRepository = authRepository,
        localStore = store,
        clock = { now },
    )

    private fun todo(id: String, title: String, done: Boolean = false) = Todo(
        id = id, title = title, type = "todo", priority = "mittel", date = "2026-12-22", time = "", duration = 60, done = done,
    )

    private fun localTestTodoChange(userId: String = "user-1"): LocalUserData {
        val cached = store.load(userId)
        val current = cached?.doc ?: UserData()
        val existing = current.findTestTodo()
        val todos: List<Todo> = if (existing != null) {
            current.todos.map { todo ->
                if (todo.id == existing.id) todo.copy(done = !todo.done, doneAt = null) else todo
            }
        } else {
            current.todos + Todo(
                id = "testtodo${now.toString(36)}",
                title = TEST_TODO,
                type = "todo",
                module = "",
                priority = "mittel",
                date = "2026-12-22",
                endDate = "",
                time = "",
                duration = 60,
                done = false,
            )
        }
        val updated = LocalUserData(
            doc = current.copy(todos = todos, updatedAt = now),
            base = cached?.base,
            remoteStamp = cached?.remoteStamp,
            pendingUpload = true,
            lastSyncAtMillis = cached?.lastSyncAtMillis,
        )
        store.save(userId, updated)
        return updated
    }

    private fun remoteTodoDoc(vararg todos: Todo, updatedAt: Long = 100L) = UserData(
        todos = todos.toList(),
        settings = Settings(semester = "WiSe 2026/27", plan = PlanColors(), presets = emptyList(), coachGoal = 3),
        updatedAt = updatedAt,
    )

    private fun textOf(element: kotlinx.serialization.json.JsonElement?): String? =
        (element as? JsonPrimitive)?.contentOrNull

    @Test
    fun firstSyncAdoptsExistingRemoteDocument() = runBlocking {
        val remote = UserData(
            todos = listOf(todo("r1", "Echt")),
            settings = Settings(semester = "SoSe 2027", plan = PlanColors(), presets = emptyList(), coachGoal = 3),
            updatedAt = 555L,
        )
        api.putRemote(remote)

        val result = repository.sync(session)

        assertFalse(result.uploaded)
        assertTrue(result.loadedFromServer)
        assertEquals("SoSe 2027", result.doc.settings.semester)
        assertEquals(listOf("r1"), result.doc.todos.map { it.id })
        assertEquals(0, api.insertCalls)
        assertEquals(0, api.updateCalls)
        val cached = store.load("user-1")!!
        assertFalse(cached.pendingUpload)
        assertEquals(api.stamp, cached.remoteStamp)
        assertNotNull(cached.base)
        assertEquals(api.stamp, result.remoteUpdatedAt)
    }

    @Test
    fun firstSyncWithoutRemoteInsertsNewDocument() = runBlocking {
        val result = repository.sync(session)

        assertTrue(result.uploaded)
        assertEquals(1, api.insertCalls)
        assertTrue(api.exists)
        val remote = api.remoteDoc()!!
        assertEquals(0, remote.todos.size)
        assertEquals("WiSe 2026/27", remote.settings.semester)
        val cached = store.load("user-1")!!
        assertEquals(api.stamp, cached.remoteStamp)
        assertFalse(cached.pendingUpload)
    }

    @Test
    fun localChangeStaysOfflineAndUploadsLater() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Hausaufgabe")))
        val first = repository.sync(session)
        val realStamp = first.remoteUpdatedAt
        now += 1000

        val local = localTestTodoChange()
        assertTrue(local.pendingUpload)
        val testTodo = local.doc.findTestTodo()!!
        assertEquals(TEST_TODO, testTodo.title)
        assertFalse(testTodo.done)
        assertEquals(2, local.doc.todos.size)
        assertEquals(now, local.doc.updatedAt)
        assertEquals(realStamp, local.remoteStamp)

        api.offline = true
        try {
            repository.sync(session)
            fail("Offline muss fehlschlagen")
        } catch (e: AuthException) {
            assertEquals(AuthFailure.NO_NETWORK, e.failure)
        }
        val offlineCache = store.load("user-1")!!
        assertTrue(offlineCache.pendingUpload)
        assertNotNull(offlineCache.doc.findTestTodo())

        api.offline = false
        val upload = repository.sync(session)
        assertTrue(upload.uploaded)
        assertFalse(upload.pendingUpload)
        assertEquals(realStamp, api.updateExpectedStamps.single())
        val stored = api.remoteDoc()!!
        assertEquals(2, stored.todos.size)
        val remoteTest = stored.findTestTodo()!!
        assertEquals(testTodo.id, remoteTest.id)
        assertFalse(remoteTest.done)

        val reload = repository.reloadFromServer(session)
        assertTrue(reload.loadedFromServer)
        assertFalse(reload.uploaded)
        val reloadedTest = reload.doc.findTestTodo()
        assertNotNull(reloadedTest)
        assertFalse(reloadedTest!!.done)

        now += 1000
        val toggled = localTestTodoChange()
        assertTrue(toggled.doc.findTestTodo()!!.done)
        val upload2 = repository.sync(session)
        assertTrue(upload2.uploaded)
        assertTrue(api.remoteDoc()!!.findTestTodo()!!.done)
    }

    @Test
    fun remoteChangeWhileOfflineIsMerged() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Real")))
        repository.sync(session)
        now += 1000
        val local = localTestTodoChange()
        val testId = local.doc.findTestTodo()!!.id

        val currentRemote = api.remoteDoc()!!
        api.putRemote(currentRemote.copy(todos = currentRemote.todos + todo("web", "Von Web"), updatedAt = 200L))

        val result = repository.sync(session)

        assertTrue(result.uploaded)
        assertTrue(result.conflicts.isEmpty())
        val ids = result.doc.todos.map { it.id }
        assertTrue(ids.containsAll(listOf("real", "web", testId)))
        val remote = api.remoteDoc()!!
        assertTrue(remote.todos.any { it.title == "Von Web" })
        assertNotNull(remote.findTestTodo())
        assertTrue(remote.todos.any { it.id == "real" })
    }

    @Test
    fun optimisticConflictRetriesAndMergesFreshRemote() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Real")))
        repository.sync(session)
        now += 1000
        localTestTodoChange()

        var injected = false
        api.beforeUpdate = {
            if (!injected) {
                injected = true
                val current = api.remoteDoc() ?: UserData()
                api.putRemote(current.copy(todos = current.todos + todo("web", "Von Web"), updatedAt = 200L))
            }
        }

        val result = repository.sync(session)

        assertTrue(injected)
        assertEquals(2, api.updateCalls)
        assertTrue(result.uploaded)
        assertTrue(result.doc.todos.any { it.id == "web" })
        assertNotNull(result.doc.findTestTodo())
        val remote = api.remoteDoc()!!
        assertTrue(remote.todos.any { it.id == "web" })
        assertNotNull(remote.findTestTodo())
        assertEquals(result.remoteUpdatedAt, api.stamp)
    }

    @Test
    fun repeatedConflictRaisesSyncConflictAndKeepsPendingChange() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Real")))
        repository.sync(session)
        now += 1000
        localTestTodoChange()
        api.failUpdates = true

        try {
            repository.sync(session)
            fail("Konflikt muss gemeldet werden")
        } catch (e: AuthException) {
            assertEquals(AuthFailure.SYNC_CONFLICT, e.failure)
        }

        assertEquals(UserDataRepository.MAX_WRITE_ATTEMPTS, api.updateCalls)
        val cached = store.load("user-1")!!
        assertTrue(cached.pendingUpload)
        assertNotNull(cached.doc.findTestTodo())
        assertNull(api.remoteDoc()!!.findTestTodo())
    }

    @Test
    fun localChangeBeforeFirstSyncKeepsRemoteSettingsAndData() = runBlocking {
        val remote = UserData(
            events = listOf(Event(id = "e1", name = "Mathe")),
            todos = listOf(todo("real", "Real")),
            settings = Settings(
                semester = "SoSe 2027",
                plan = PlanColors(todo = "#111111", abgabe = "#222222", klausur = "#333333", done = "#444444"),
                presets = emptyList(),
                coachGoal = 5,
            ),
            updatedAt = 500L,
        )
        api.putRemote(remote)
        now += 1000

        val local = localTestTodoChange()
        assertTrue(local.pendingUpload)
        assertEquals("WiSe 2026/27", local.doc.settings.semester)

        val result = repository.sync(session)

        assertTrue(result.uploaded)
        assertEquals("SoSe 2027", result.doc.settings.semester)
        assertEquals("#111111", result.doc.settings.plan?.todo)
        assertEquals(5, result.doc.settings.coachGoal)
        assertTrue(result.doc.events.any { it.id == "e1" })
        assertTrue(result.doc.todos.any { it.id == "real" })
        assertNotNull(result.doc.findTestTodo())

        val remoteAfter = api.remoteDoc()!!
        assertEquals("SoSe 2027", remoteAfter.settings.semester)
        assertEquals("e1", remoteAfter.events.single().id)
        assertNotNull(remoteAfter.findTestTodo())
    }

    @Test
    fun unknownFieldsSurviveSyncUpload() = runBlocking {
        val remoteJson = """
            {"events":[],"modules":{"Mathe":{"color":"#2dd4bf","topics":[],"notes":[],"links":[],"customModule":{"a":1}}},
             "todos":[],"cards":[],"trash":[],
             "settings":{"semester":"WiSe 2026/27","plan":{"todo":"#60a5fa","abgabe":"#f59e0b","klausur":"#f43f5e","done":"#22c55e"},"presets":[],"coachGoal":3},
             "updatedAt":100,"customRoot":"bleibt","geraetStand":{"dark":true,"x":1}}
        """.trimIndent()
        api.exists = true
        api.data = Json.parseToJsonElement(remoteJson).jsonObject
        api.stamp = "2026-12-22T00:00:00.000+00:00"
        repository.sync(session)
        now += 1000
        localTestTodoChange()

        val result = repository.sync(session)

        assertTrue(result.uploaded)
        val out = api.remoteDoc()!!
        assertEquals("bleibt", textOf(out.extras["customRoot"]))
        assertTrue(out.extras.containsKey("geraetStand"))
        assertNotNull(out.modules.getValue("Mathe").extras["customModule"])
        assertNotNull(out.findTestTodo())
    }

    @Test
    fun cleanSyncUsesStampShortcutAndWritesNothing() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Real")))
        repository.sync(session)
        val documentsAfterFirst = api.documentCalls.size
        val stampsAfterFirst = api.stampCalls.size
        assertEquals(1, documentsAfterFirst)
        assertEquals(0, stampsAfterFirst)

        val result = repository.sync(session)

        assertFalse(result.uploaded)
        assertFalse(result.loadedFromServer)
        assertEquals(documentsAfterFirst, api.documentCalls.size)
        assertTrue(api.stampCalls.size > stampsAfterFirst)
        assertEquals(0, api.updateCalls)
        assertEquals(0, api.insertCalls)

        val reload = repository.reloadFromServer(session)
        assertTrue(reload.loadedFromServer)
        assertFalse(reload.uploaded)
        assertEquals(documentsAfterFirst + 1, api.documentCalls.size)
    }

    @Test
    fun conflictOnTodoKeepsLocalAndReportsIt() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("t1", "Alt")))
        repository.sync(session)
        now += 1000
        val cached = store.load("user-1")!!
        store.save(
            "user-1",
            cached.copy(doc = cached.doc.copy(todos = listOf(todo("t1", "Lokal neu")), updatedAt = now), pendingUpload = true),
        )
        val currentRemote = api.remoteDoc()!!
        api.putRemote(currentRemote.copy(todos = listOf(todo("t1", "Remote neu")), updatedAt = 200L))

        val result = repository.sync(session)

        assertTrue(result.uploaded)
        val conflict = result.conflicts.single()
        assertEquals("todo", conflict.kind)
        assertEquals("t1", conflict.id)
        assertEquals("Lokal neu", conflict.localTitle())
        assertEquals("Remote neu", conflict.remoteTitle())
        assertEquals("Lokal neu", result.doc.todos.single().title)
        assertEquals("Lokal neu", api.remoteDoc()!!.todos.single().title)
    }

    @Test
    fun baseExcludesTrashAndDeviceStateButWriteKeepsThem() = runBlocking {
        val remote = UserData(
            todos = listOf(todo("real", "Real")),
            trash = listOf(
                TrashItem(
                    id = "tr1", type = "card",
                    data = JsonObject(mapOf("id" to JsonPrimitive("c1"), "title" to JsonPrimitive("Alt"))),
                    extra = null, deletedAt = 50L,
                ),
            ),
            extras = JsonObject(mapOf("geraetStand" to JsonObject(mapOf("dark" to JsonPrimitive(true))))),
            updatedAt = 100L,
        )
        api.putRemote(remote)
        val result = repository.sync(session)

        assertEquals(1, result.doc.trash.size)
        val cached = store.load("user-1")!!
        assertEquals(1, cached.doc.trash.size)
        assertTrue(cached.doc.extras.containsKey("geraetStand"))
        assertTrue(cached.base!!.trash.isEmpty())
        assertFalse(cached.base!!.extras.containsKey("geraetStand"))

        now += 1000
        localTestTodoChange()
        val upload = repository.sync(session)
        assertTrue(upload.uploaded)
        val stored = api.remoteDoc()!!
        assertTrue(stored.extras.containsKey("geraetStand"))
        assertEquals("tr1", stored.trash.single().id)
        assertNotNull(stored.findTestTodo())
    }

    @Test
    fun localStoreFormatUsesOwnNamespaceAndRoundTrips() {
        val base = UserData(todos = listOf(todo("t1", "Basis")), updatedAt = 5L)
        val doc = UserData(todos = listOf(todo("t1", "Basis", done = true)), updatedAt = 9L)
        val state = LocalUserData(
            doc = doc,
            base = base,
            remoteStamp = "2026-12-22T00:00:00.000+00:00",
            pendingUpload = true,
            lastSyncAtMillis = 1234L,
        )

        val encoded = UserDataLocalFormat.encode(state)
        assertTrue(encoded.contains("de.bananiboii.studienplaner.android.userdata"))
        assertEquals(state, UserDataLocalFormat.decode(encoded))
        assertNull(
            UserDataLocalFormat.decode(
                """{"events":[],"modules":{},"todos":[],"cards":[],"trash":[],"settings":{},"updatedAt":1}""",
            ),
        )
        assertEquals("studienplaner_android_userdata_v1", SharedPreferencesUserDataStore.PREFERENCES_NAME)
    }

    @Test
    fun localEditIsStoredImmediatelyAndUploadedWithUpdatedAt() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Hausaufgabe")))
        val first = repository.sync(session)
        val stampBefore = first.remoteUpdatedAt
        now += 1000

        val saved = repository.saveLocalEdit("user-1") { doc, millis ->
            UserDataEdits.toggleTodoDone(doc, "real", millis)
        }

        assertNotNull(saved)
        assertTrue(saved!!.todos.single().done)
        assertEquals(isoUtcTimestamp(now), saved.todos.single().doneAt)
        val cachedBeforeUpload = store.load("user-1")!!
        assertTrue(cachedBeforeUpload.pendingUpload)
        assertTrue(cachedBeforeUpload.doc.todos.single().done)
        assertEquals(now, cachedBeforeUpload.doc.updatedAt)
        assertEquals(0, api.updateCalls)

        val upload = repository.sync(session)

        assertTrue(upload.uploaded)
        assertFalse(upload.pendingUpload)
        assertEquals(stampBefore, api.updateExpectedStamps.single())
        assertTrue(api.remoteDoc()!!.todos.single().done)
        assertEquals(isoUtcTimestamp(now), api.remoteDoc()!!.todos.single().doneAt)
        assertFalse(store.load("user-1")!!.pendingUpload)
    }

    @Test
    fun newAndEditedEventUploadAfterFailedAttempt() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Real")))
        repository.sync(session)
        now += 1000
        val created = Event(
            id = "evt-1",
            name = "Mathe",
            date = "2026-12-22",
            start = 480,
            end = 570,
            room = "A1",
            desc = "Kurz",
        )
        val saved = repository.saveLocalEdit("user-1") { doc, millis ->
            UserDataEdits.upsertEvent(doc, created, millis)
        }
        assertNotNull(saved)

        api.offline = true
        try {
            repository.sync(session)
            fail("Offline muss fehlschlagen")
        } catch (e: AuthException) {
            assertEquals(AuthFailure.NO_NETWORK, e.failure)
        }
        val cached = store.load("user-1")!!
        assertTrue(cached.pendingUpload)
        assertEquals(listOf("evt-1"), cached.doc.events.map { it.id })
        assertEquals("Kurz", cached.doc.events.single().desc)

        api.offline = false
        val retry = repository.sync(session)
        assertTrue(retry.uploaded)
        assertFalse(retry.pendingUpload)
        assertEquals(listOf("evt-1"), api.remoteDoc()!!.events.map { it.id })
        assertEquals("Kurz", api.remoteDoc()!!.events.single().desc)

        now += 1000
        val changed = created.copy(start = 600, end = 660, room = "B2", desc = "Geändert")
        val savedEdit = repository.saveLocalEdit("user-1") { doc, millis ->
            UserDataEdits.upsertEvent(doc, changed, millis)
        }
        assertNotNull(savedEdit)
        val upload = repository.sync(session)
        assertTrue(upload.uploaded)
        val remoteEvent = api.remoteDoc()!!.events.single()
        assertEquals("evt-1", remoteEvent.id)
        assertEquals(600, remoteEvent.start)
        assertEquals(660, remoteEvent.end)
        assertEquals("B2", remoteEvent.room)
        assertEquals("Geändert", remoteEvent.desc)
    }

    @Test
    fun localEditDuringRunningSyncIsNotOverwritten() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Real")))
        repository.sync(session)
        now += 1000
        val first = Event(id = "evt-a", name = "Mathe", date = "2026-12-22", start = 480, end = 540, room = "A1")
        val saved = repository.saveLocalEdit("user-1") { doc, millis ->
            UserDataEdits.upsertEvent(doc, first, millis)
        }
        assertNotNull(saved)

        var injected = false
        api.beforeUpdate = {
            if (!injected) {
                injected = true
                now += 1000
                repository.saveLocalEdit("user-1") { doc, millis ->
                    UserDataEdits.upsertEvent(
                        doc,
                        Event(id = "evt-b", name = "Physik", date = "2026-12-22", start = 600, end = 660),
                        millis,
                    )
                }
            }
        }

        val result = repository.sync(session)

        assertTrue(injected)
        assertEquals(2, api.updateCalls)
        assertTrue(result.uploaded)
        assertFalse(result.pendingUpload)
        assertTrue(result.doc.events.map { it.id }.containsAll(listOf("evt-a", "evt-b")))
        assertTrue(api.remoteDoc()!!.events.map { it.id }.containsAll(listOf("evt-a", "evt-b")))
        assertFalse(store.load("user-1")!!.pendingUpload)
    }

    @Test
    fun deleteToTrashAndRestoreUploadAfterFailedAttempt() = runBlocking {
        api.putRemote(remoteTodoDoc(todo("real", "Hausaufgabe")))
        repository.sync(session)
        now += 1000

        val deleted = repository.saveLocalEdit("user-1") { doc, millis ->
            UserDataEdits.deleteTodo(doc, "real", millis)
        }
        assertNotNull(deleted)
        assertTrue(deleted!!.todos.isEmpty())
        assertEquals("todo", deleted.trash.single().type)

        api.offline = true
        try {
            repository.sync(session)
            fail("Offline muss fehlschlagen")
        } catch (e: AuthException) {
            assertEquals(AuthFailure.NO_NETWORK, e.failure)
        }
        val cached = store.load("user-1")!!
        assertTrue(cached.pendingUpload)
        assertTrue(cached.doc.todos.isEmpty())
        assertEquals("todo", cached.doc.trash.single().type)

        api.offline = false
        val upload = repository.sync(session)
        assertTrue(upload.uploaded)
        assertFalse(upload.pendingUpload)
        assertTrue(api.remoteDoc()!!.todos.isEmpty())
        val trashItem = api.remoteDoc()!!.trash.single()
        assertEquals("todo", trashItem.type)

        now += 1000
        val restored = repository.saveLocalEdit("user-1") { doc, millis ->
            UserDataEdits.restoreTrash(doc, trashItem.id, millis)
        }
        assertNotNull(restored)
        assertEquals(listOf("real"), restored!!.todos.map { it.id })
        assertTrue(restored.trash.isEmpty())

        val upload2 = repository.sync(session)
        assertTrue(upload2.uploaded)
        assertEquals(listOf("real"), api.remoteDoc()!!.todos.map { it.id })
        assertTrue(api.remoteDoc()!!.trash.isEmpty())

        now += 1000
        val deletedAgain = repository.saveLocalEdit("user-1") { doc, millis ->
            UserDataEdits.deleteEvent(doc, "fehlt", millis)
        }
        assertNull(deletedAgain)
    }

    private class InMemoryUserDataLocalStore : UserDataLocalStore {
        val map = mutableMapOf<String, LocalUserData>()
        override fun load(userId: String): LocalUserData? = map[userId]
        override fun save(userId: String, state: LocalUserData) {
            map[userId] = state
        }

        override fun clear(userId: String) {
            map.remove(userId)
        }
    }

    private class DummySessionStore : SessionStore {
        var stored: AuthSession? = null
        override fun load(): AuthSession? = stored
        override fun save(session: AuthSession) {
            stored = session
        }

        override fun clear() {
            stored = null
        }
    }

    private class NoopAuthApi : AuthApi {
        override suspend fun signInWithPassword(email: String, password: String): AuthSession =
            throw AssertionError("nicht erwartet")

        override suspend fun refreshSession(current: AuthSession): AuthSession =
            throw AssertionError("nicht erwartet")

        override suspend fun signOut(accessToken: String) = Unit

        override suspend fun fetchUserDataUpdatedAt(accessToken: String, userId: String): UserDataLookup =
            throw AssertionError("nicht erwartet")
    }

    private class FakeUserDataApi : UserDataApi {
        var exists = false
        var stamp: String? = null
        var data: JsonObject? = null
        var offline = false
        var failUpdates = false
        var beforeUpdate: (() -> Unit)? = null
        var beforeInsert: (() -> Unit)? = null
        var nextStampCounter = 0
        val stampCalls = mutableListOf<Pair<String, String>>()
        val documentCalls = mutableListOf<Pair<String, String>>()
        var insertCalls = 0
        var updateCalls = 0
        val updateExpectedStamps = mutableListOf<String?>()

        private fun generateStamp(): String {
            nextStampCounter += 1
            return "2026-12-22T01:00:${nextStampCounter.toString().padStart(2, '0')}.000+00:00"
        }

        fun putRemote(doc: UserData) {
            exists = true
            data = UserDataJson.toJson(doc)
            stamp = generateStamp()
        }

        fun remoteDoc(): UserData? = data?.let { UserDataJson.parse(it) }

        override suspend fun fetchUserDataStamp(accessToken: String, userId: String): RemoteStamp {
            if (offline) throw AuthException(AuthFailure.NO_NETWORK)
            stampCalls += accessToken to userId
            return if (!exists) RemoteStamp.NotFound else RemoteStamp.Found(stamp)
        }

        override suspend fun fetchUserDataDocument(accessToken: String, userId: String): RemoteDocument {
            if (offline) throw AuthException(AuthFailure.NO_NETWORK)
            documentCalls += accessToken to userId
            return if (!exists) RemoteDocument.NotFound else RemoteDocument.Found(stamp, data)
        }

        override suspend fun insertUserData(
            accessToken: String,
            userId: String,
            data: JsonObject,
            newUpdatedAt: String,
        ): RemoteWrite {
            if (offline) throw AuthException(AuthFailure.NO_NETWORK)
            insertCalls += 1
            beforeInsert?.invoke()
            if (exists) return RemoteWrite.Conflict
            exists = true
            this.data = data
            stamp = generateStamp()
            return RemoteWrite.Written(stamp)
        }

        override suspend fun updateUserData(
            accessToken: String,
            userId: String,
            expectedUpdatedAt: String?,
            data: JsonObject,
            newUpdatedAt: String,
        ): RemoteWrite {
            if (offline) throw AuthException(AuthFailure.NO_NETWORK)
            updateCalls += 1
            updateExpectedStamps += expectedUpdatedAt
            beforeUpdate?.invoke()
            if (failUpdates) return RemoteWrite.Conflict
            if (!exists || stamp != expectedUpdatedAt) return RemoteWrite.Conflict
            this.data = data
            stamp = generateStamp()
            return RemoteWrite.Written(stamp)
        }
    }
}
