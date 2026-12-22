package de.bananiboii.studienplaner.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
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
    private val localLock = Any()
    private var localRevision = 0L

    fun loadCached(userId: String): LocalUserData? = localStore.load(userId)

    /**
     * Speichert eine lokale Änderung sofort im Zwischenspeicher und markiert sie als ausstehend.
     * Der nächste Abgleich lädt sie mit Merge und `updated_at`-Prüfung hoch.
     * Läuft parallel ein Abgleich, verwirft dieser sein Ergebnis und startet neu,
     * damit die Änderung nie still verloren geht. Gibt `null` zurück, wenn sich nichts geändert hat.
     */
    fun saveLocalEdit(
        userId: String,
        fallbackDoc: UserData? = null,
        transform: (UserData, Long) -> UserData,
    ): UserData? = synchronized(localLock) {
        val cached = localStore.load(userId)
        val current = cached?.doc ?: fallbackDoc ?: UserData()
        val now = clock()
        val changed = transform(current, now)
        if (changed == current) return@synchronized null
        val updated = changed.copy(updatedAt = now)
        localStore.save(
            userId,
            LocalUserData(
                doc = updated,
                base = cached?.base,
                remoteStamp = cached?.remoteStamp,
                pendingUpload = true,
                lastSyncAtMillis = cached?.lastSyncAtMillis,
            ),
        )
        localRevision += 1
        updated
    }

    /** Abgleich mit der Cloud; lokale ausstehende Änderungen werden dabei hochgeladen. */
    suspend fun sync(session: AuthSession): UserDataSyncResult = syncLocked(session, forceFetch = false)

    /** Lädt das Dokument neu vom Server (ohne Zeitstempel-Abkürzung) und führt es mit dem lokalen Stand zusammen. */
    suspend fun reloadFromServer(session: AuthSession): UserDataSyncResult = syncLocked(session, forceFetch = true)

    private suspend fun syncLocked(session: AuthSession, forceFetch: Boolean): UserDataSyncResult =
        syncMutex.withLock {
            var fetch = forceFetch
            var outcome: UserDataSyncResult? = null
            while (outcome == null) {
                val revision = synchronized(localLock) { localRevision }
                outcome = try {
                    val authorized = authRepository.runAuthorized(session) { active ->
                        syncWithRetries(active, fetch, revision)
                    }
                    authorized.value
                } catch (_: LocalEditDuringSync) {
                    // Während des Abgleichs kam eine lokale Änderung dazu: mit frischem Stand neu starten.
                    fetch = true
                    null
                }
            }
            outcome ?: throw AuthException(AuthFailure.UNKNOWN)
        }

    private suspend fun syncWithRetries(session: AuthSession, forceFetch: Boolean, sinceRevision: Long): UserDataSyncResult {
        var attempt = 0
        while (attempt < MAX_WRITE_ATTEMPTS) {
            attempt += 1
            try {
                return syncOnce(session, forceFetch = forceFetch, forceFull = attempt > 1, sinceRevision = sinceRevision)
            } catch (_: WriteConflictRetry) {
                // Zwischen Lesen und Schreiben hat jemand anderes geschrieben: neu lesen, neu zusammenführen.
            }
        }
        throw AuthException(AuthFailure.SYNC_CONFLICT)
    }

    private suspend fun syncOnce(
        session: AuthSession,
        forceFetch: Boolean,
        forceFull: Boolean,
        sinceRevision: Long,
    ): UserDataSyncResult {
        val token = session.accessToken
        val userId = session.userId
        val cached = localStore.load(userId)

        // Sparsamer Weg: nur den Zeitstempel lesen. Ist er unverändert, ist der Serverstand bekannt.
        if (!forceFetch && !forceFull && cached != null) {
            when (val lookup = api.fetchUserDataStamp(token, userId)) {
                RemoteStamp.NotFound -> {
                    return insertLocal(session, cached.doc, cached, loadedFromServer = true, sinceRevision = sinceRevision)
                }
                is RemoteStamp.Found -> {
                    if (lookup.updatedAt == cached.remoteStamp) {
                        return uploadKnownRemote(session, cached, sinceRevision)
                    }
                }
            }
        }

        return when (val lookup = api.fetchUserDataDocument(token, userId)) {
            RemoteDocument.NotFound -> {
                val localDoc = cached?.doc ?: UserData()
                insertLocal(session, localDoc, cached, loadedFromServer = true, sinceRevision = sinceRevision)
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
                            persistSynced(userId, localDoc, coreOf(localDoc), stamp, pending = false, sinceRevision = sinceRevision)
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
                        persistSynced(userId, remoteDoc, coreOf(remoteDoc), remoteStamp, pending = false, sinceRevision = sinceRevision)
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
                        persistSynced(userId, merged, coreOf(merged), remoteStamp, pending = false, sinceRevision = sinceRevision)
                        return UserDataSyncResult(
                            session, merged, merge.conflicts, uploaded = false, remoteUpdatedAt = remoteStamp,
                            pendingUpload = false, loadedFromServer = true,
                        )
                    }
                    val newStamp = nextStamp(remoteStamp)
                    when (val write = api.updateUserData(token, userId, remoteStamp, UserDataJson.toJson(merged), newStamp)) {
                        is RemoteWrite.Written -> {
                            val stamp = write.updatedAt ?: newStamp
                            persistSynced(userId, merged, coreOf(merged), stamp, pending = false, sinceRevision = sinceRevision)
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

    private suspend fun uploadKnownRemote(
        session: AuthSession,
        cached: LocalUserData,
        sinceRevision: Long,
    ): UserDataSyncResult {
        val userId = session.userId
        val localCore = UserDataJson.toJson(coreOf(cached.doc))
        val baseCore = cached.base?.let { UserDataJson.toJson(it) }
        val changed = cached.pendingUpload || cached.base == null || !jsonEquals(localCore, baseCore)
        if (!changed) {
            val base = cached.base ?: coreOf(cached.doc)
            persistSynced(userId, cached.doc, base, cached.remoteStamp, pending = false, sinceRevision = sinceRevision)
            return UserDataSyncResult(
                session, cached.doc, emptyList(), uploaded = false, remoteUpdatedAt = cached.remoteStamp,
                pendingUpload = false, loadedFromServer = false,
            )
        }
        val newStamp = nextStamp(cached.remoteStamp)
        return when (val write = api.updateUserData(session.accessToken, userId, cached.remoteStamp, UserDataJson.toJson(cached.doc), newStamp)) {
            is RemoteWrite.Written -> {
                val stamp = write.updatedAt ?: newStamp
                persistSynced(userId, cached.doc, coreOf(cached.doc), stamp, pending = false, sinceRevision = sinceRevision)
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
        sinceRevision: Long,
    ): UserDataSyncResult {
        val userId = session.userId
        val newStamp = nextStamp(cached?.remoteStamp)
        return when (val write = api.insertUserData(session.accessToken, userId, UserDataJson.toJson(doc), newStamp)) {
            is RemoteWrite.Written -> {
                val stamp = write.updatedAt ?: newStamp
                persistSynced(userId, doc, coreOf(doc), stamp, pending = false, sinceRevision = sinceRevision)
                UserDataSyncResult(
                    session, doc, emptyList(), uploaded = true, remoteUpdatedAt = stamp,
                    pendingUpload = false, loadedFromServer = loadedFromServer,
                )
            }
            RemoteWrite.Conflict -> throw WriteConflictRetry()
        }
    }

    /** Persistiert ein Abgleich-Ergebnis nur, wenn seit Beginn des Abgleichs keine lokale Änderung kam. */
    private fun persistSynced(
        userId: String,
        doc: UserData,
        base: UserData,
        stamp: String?,
        pending: Boolean,
        sinceRevision: Long,
    ) {
        synchronized(localLock) {
            if (localRevision != sinceRevision) throw LocalEditDuringSync()
            persist(userId, doc, base, stamp, pending)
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

    private class LocalEditDuringSync : Exception()

    companion object {
        const val MAX_WRITE_ATTEMPTS = 5
    }
}

internal fun isoUtcTimestamp(millis: Long): String {
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(millis))
}
