package de.bananiboii.studienplaner.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

data class UserDataSyncResult(
    val session: AuthSession,
    val doc: UserData,
    val conflicts: List<MergeConflict>,
    val uploaded: Boolean,
    val remoteUpdatedAt: String?,
    val pendingUpload: Boolean,
    val loadedFromServer: Boolean,
)

/**
 * Lädt, führt zusammen und schreibt `user_data` wie die Web-App:
 * - lokaler Zwischenspeicher (Dokument + gemeinsamer Stand + letzter `updated_at`),
 * - Drei-Wege-Abgleich gegen den gemeinsamen Stand; Konflikte werden gemeldet statt still überschrieben,
 * - Schreiben nur mit `updated_at`-Prüfung; bei Konflikt wird neu gelesen und neu zusammengeführt.
 */
class UserDataRepository(
    private val api: UserDataApi,
    private val authRepository: AuthRepository,
    private val localStore: UserDataLocalStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val syncMutex = Mutex()

    fun loadCached(userId: String): LocalUserData? = localStore.load(userId)

    /**
     * Setzt eine Änderung an einem To-Do nur lokal: legt beim ersten Mal ein Test-To-Do
     * "Android-Test" an, danach wird es umgeschaltet (offen/erledigt).
     * Der Stand bleibt als ausstehende Änderung im Zwischenspeicher und wird beim nächsten Abgleich hochgeladen.
     */
    fun setTestTodoChange(userId: String): LocalUserData {
        val now = clock()
        val cached = localStore.load(userId)
        val current = cached?.doc ?: UserData()
        val existing = current.todos.firstOrNull { it.title == TEST_TODO_TITLE }
        val todos: List<Todo> = if (existing != null) {
            current.todos.map { todo ->
                if (todo.id == existing.id) todo.copy(done = !todo.done, doneAt = null) else todo
            }
        } else {
            current.todos + Todo(
                id = generateLocalId(now),
                title = TEST_TODO_TITLE,
                type = "todo",
                module = "",
                priority = "mittel",
                date = isoLocalDate(now),
                endDate = "",
                time = "",
                duration = 60,
                done = false,
            )
        }
        val doc = current.copy(todos = todos, updatedAt = now)
        val updated = LocalUserData(
            doc = doc,
            base = cached?.base,
            remoteStamp = cached?.remoteStamp,
            pendingUpload = true,
            lastSyncAtMillis = cached?.lastSyncAtMillis,
        )
        localStore.save(userId, updated)
        return updated
    }

    /** Abgleich mit der Cloud; lokale ausstehende Änderungen werden dabei hochgeladen. */
    suspend fun sync(session: AuthSession): UserDataSyncResult = syncLocked(session, forceFetch = false)

    /** Lädt das Dokument neu vom Server (ohne Zeitstempel-Abkürzung) und führt es mit dem lokalen Stand zusammen. */
    suspend fun reloadFromServer(session: AuthSession): UserDataSyncResult = syncLocked(session, forceFetch = true)

    private suspend fun syncLocked(session: AuthSession, forceFetch: Boolean): UserDataSyncResult =
        syncMutex.withLock {
            val authorized = authRepository.runAuthorized(session) { active ->
                syncWithRetries(active, forceFetch)
            }
            authorized.value
        }

    private suspend fun syncWithRetries(session: AuthSession, forceFetch: Boolean): UserDataSyncResult {
        var attempt = 0
        while (attempt < MAX_WRITE_ATTEMPTS) {
            attempt += 1
            try {
                return syncOnce(session, forceFetch = forceFetch, forceFull = attempt > 1)
            } catch (_: WriteConflictRetry) {
                // Zwischen Lesen und Schreiben hat jemand anderes geschrieben: neu lesen, neu zusammenführen.
            }
        }
        throw AuthException(AuthFailure.SYNC_CONFLICT)
    }

    private suspend fun syncOnce(session: AuthSession, forceFetch: Boolean, forceFull: Boolean): UserDataSyncResult {
        val token = session.accessToken
        val userId = session.userId
        val cached = localStore.load(userId)

        // Sparsamer Weg: nur den Zeitstempel lesen. Ist er unverändert, ist der Serverstand bekannt.
        if (!forceFetch && !forceFull && cached != null) {
            when (val lookup = api.fetchUserDataStamp(token, userId)) {
                RemoteStamp.NotFound -> {
                    return insertLocal(session, cached.doc, cached, loadedFromServer = true)
                }
                is RemoteStamp.Found -> {
                    if (lookup.updatedAt == cached.remoteStamp) {
                        return uploadKnownRemote(session, cached)
                    }
                }
            }
        }

        return when (val lookup = api.fetchUserDataDocument(token, userId)) {
            RemoteDocument.NotFound -> {
                val localDoc = cached?.doc ?: UserData()
                insertLocal(session, localDoc, cached, loadedFromServer = true)
            }
            is RemoteDocument.Found -> {
                val remoteStamp = lookup.updatedAt
                val remoteData = lookup.data
                if (remoteData == null) {
                    // Zeile ohne Daten: lokales Dokument mit Prüfung auf updated_at schreiben.
                    val localDoc = cached?.doc ?: UserData()
                    val newStamp = nextStamp(remoteStamp)
                    when (val write = api.updateUserData(token, userId, remoteStamp, UserDataJson.toJson(localDoc), newStamp)) {
                        is RemoteWrite.Written -> {
                            val stamp = write.updatedAt ?: newStamp
                            persist(userId, localDoc, coreOf(localDoc), stamp, pending = false)
                            UserDataSyncResult(
                                session, localDoc, emptyList(), uploaded = true, remoteUpdatedAt = stamp,
                                pendingUpload = false, loadedFromServer = true,
                            )
                        }
                        RemoteWrite.Conflict -> throw WriteConflictRetry()
                    }
                } else {
                    val remoteDoc = try {
                        UserDataJson.parse(remoteData)
                    } catch (e: Exception) {
                        throw AuthException(AuthFailure.UNKNOWN, e)
                    }
                    if (cached == null) {
                        persist(userId, remoteDoc, coreOf(remoteDoc), remoteStamp, pending = false)
                        return UserDataSyncResult(
                            session, remoteDoc, emptyList(), uploaded = false, remoteUpdatedAt = remoteStamp,
                            pendingUpload = false, loadedFromServer = true,
                        )
                    }
                    // Ohne gemeinsamen Stand (nur lokal geändert, noch nie abgeglichen) dient der frische
                    // Web-Standard als Basis, damit lokale Standard-Einstellungen den Serverstand nicht überschreiben.
                    val mergeBase = cached.base ?: UserData()
                    val merge = UserDataMerge.merge(mergeBase, cached.doc, remoteDoc)
                    val deviceState = remoteDoc.extras["geraetStand"] ?: cached.doc.extras["geraetStand"]
                    val merged = withGeraetStand(merge.doc, deviceState)
                    val mergedJson = UserDataJson.toJson(stripGeraetStand(merged))
                    val remoteJson = UserDataJson.toJson(stripGeraetStand(remoteDoc))
                    val needWrite = !jsonEquals(mergedJson, remoteJson)
                    if (!needWrite) {
                        persist(userId, merged, coreOf(merged), remoteStamp, pending = false)
                        return UserDataSyncResult(
                            session, merged, merge.conflicts, uploaded = false, remoteUpdatedAt = remoteStamp,
                            pendingUpload = false, loadedFromServer = true,
                        )
                    }
                    val newStamp = nextStamp(remoteStamp)
                    when (val write = api.updateUserData(token, userId, remoteStamp, UserDataJson.toJson(merged), newStamp)) {
                        is RemoteWrite.Written -> {
                            val stamp = write.updatedAt ?: newStamp
                            persist(userId, merged, coreOf(merged), stamp, pending = false)
                            UserDataSyncResult(
                                session, merged, merge.conflicts, uploaded = true, remoteUpdatedAt = stamp,
                                pendingUpload = false, loadedFromServer = true,
                            )
                        }
                        RemoteWrite.Conflict -> throw WriteConflictRetry()
                    }
                }
            }
        }
    }

    private suspend fun uploadKnownRemote(session: AuthSession, cached: LocalUserData): UserDataSyncResult {
        val userId = session.userId
        val localCore = UserDataJson.toJson(coreOf(cached.doc))
        val baseCore = cached.base?.let { UserDataJson.toJson(it) }
        val changed = cached.pendingUpload || cached.base == null || !jsonEquals(localCore, baseCore)
        if (!changed) {
            val base = cached.base ?: coreOf(cached.doc)
            persist(userId, cached.doc, base, cached.remoteStamp, pending = false)
            return UserDataSyncResult(
                session, cached.doc, emptyList(), uploaded = false, remoteUpdatedAt = cached.remoteStamp,
                pendingUpload = false, loadedFromServer = false,
            )
        }
        val newStamp = nextStamp(cached.remoteStamp)
        return when (val write = api.updateUserData(session.accessToken, userId, cached.remoteStamp, UserDataJson.toJson(cached.doc), newStamp)) {
            is RemoteWrite.Written -> {
                val stamp = write.updatedAt ?: newStamp
                persist(userId, cached.doc, coreOf(cached.doc), stamp, pending = false)
                UserDataSyncResult(
                    session, cached.doc, emptyList(), uploaded = true, remoteUpdatedAt = stamp,
                    pendingUpload = false, loadedFromServer = false,
                )
            }
            RemoteWrite.Conflict -> throw WriteConflictRetry()
        }
    }

    private suspend fun insertLocal(
        session: AuthSession,
        doc: UserData,
        cached: LocalUserData?,
        loadedFromServer: Boolean,
    ): UserDataSyncResult {
        val userId = session.userId
        val newStamp = nextStamp(cached?.remoteStamp)
        return when (val write = api.insertUserData(session.accessToken, userId, UserDataJson.toJson(doc), newStamp)) {
            is RemoteWrite.Written -> {
                val stamp = write.updatedAt ?: newStamp
                persist(userId, doc, coreOf(doc), stamp, pending = false)
                UserDataSyncResult(
                    session, doc, emptyList(), uploaded = true, remoteUpdatedAt = stamp,
                    pendingUpload = false, loadedFromServer = loadedFromServer,
                )
            }
            RemoteWrite.Conflict -> throw WriteConflictRetry()
        }
    }

    private fun persist(userId: String, doc: UserData, base: UserData, stamp: String?, pending: Boolean) {
        localStore.save(
            userId,
            LocalUserData(
                doc = doc,
                base = base,
                remoteStamp = stamp,
                pendingUpload = pending,
                lastSyncAtMillis = clock(),
            ),
        )
    }

    private fun withGeraetStand(doc: UserData, element: JsonElement?): UserData {
        if (element == null) return doc
        val extras = LinkedHashMap<String, JsonElement>()
        extras.putAll(doc.extras)
        extras["geraetStand"] = element
        return doc.copy(extras = JsonObject(extras))
    }

    private fun nextStamp(previous: String?): String {
        var millis = clock()
        var stamp = isoUtcTimestamp(millis)
        if (previous != null && stamp == previous) {
            millis += 1
            stamp = isoUtcTimestamp(millis)
        }
        return stamp
    }

    private class WriteConflictRetry : Exception()

    companion object {
        const val MAX_WRITE_ATTEMPTS = 5
    }
}

internal fun isoUtcTimestamp(millis: Long): String {
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(millis))
}

internal fun isoLocalDate(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

internal fun generateLocalId(nowMillis: Long): String {
    val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
    val random = StringBuilder()
    repeat(8) { random.append(chars[Random.nextInt(chars.length)]) }
    return random.toString() + nowMillis.toString(36)
}
