package de.bananiboii.studienplaner.data

import java.util.UUID
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Eingaben für „Ausfall eintragen“ wie im Dialog der Web-App: Zeitraum [vonIso, bisIso]
 * (einschließlich), Aktion und optional ein Ersatztermin (nur bei „Fällt aus“).
 */
data class CancelRangeEdit(
    val cancel: Boolean,
    val vonIso: String,
    val bisIso: String,
    val ersatzDatumIso: String? = null,
    val ersatzUhrzeitMin: Int? = null,
)

/**
 * Reine Änderungen am Dokument: To-Dos, Termine und Module abhaken/anlegen/ändern,
 * Modulinhalte (Notizen, Themen, Wissenslücken, Links) bearbeiten, Löschen in den Papierkorb,
 * Wiederherstellen und endgültig löschen. Unbekannte Felder und nicht bearbeitete Felder bleiben erhalten.
 */
object UserDataEdits {

    /** Schaltet `done` eines To-Dos um; `doneAt` wird gesetzt bzw. beim Wiederöffnen entfernt. */
    fun toggleTodoDone(data: UserData, todoId: String, nowMillis: Long): UserData {
        val todo = data.todos.firstOrNull { it.id == todoId } ?: return data
        val newDone = !todo.done
        val updated = todo.copy(
            done = newDone,
            doneAt = if (newDone) isoUtcTimestamp(nowMillis) else null,
        )
        return data.copy(
            todos = data.todos.map { if (it.id == todoId) updated else it },
            updatedAt = nowMillis,
        )
    }

    /** Legt einen Termin an oder ersetzt den Termin mit derselben `id`. */
    fun upsertEvent(data: UserData, event: Event, nowMillis: Long): UserData {
        val exists = data.events.any { it.id == event.id }
        val events = if (exists) {
            data.events.map { if (it.id == event.id) event else it }
        } else {
            data.events + event
        }
        return data.copy(events = events, updatedAt = nowMillis)
    }

    /**
     * Verschiebt oder kopiert einen Termin per Ziehen im Stundenplan wie `evdrop` der Web-App.
     * `move` ändert nur diesen Termin, `series` auch alle späteren Termine der Reihe, `copy` legt
     * eine Kopie mit neuer `id` und gleicher Dauer an.
     */
    fun applyEventDrop(
        data: UserData,
        eventId: String,
        dateIso: String,
        startMin: Int,
        mode: DropMode,
        nowMillis: Long,
        newId: String = "evt-${UUID.randomUUID()}",
    ): UserData {
        val events = EventDropLogic.apply(data.events, eventId, dateIso, startMin, mode, newId)
        if (events === data.events) return data
        return data.copy(events = events, updatedAt = nowMillis)
    }

    /**
     * Trägt einen Ausfall-Zeitraum ein wie die Web-App (`cancelrange`) oder nimmt ihn zurück.
     * Alle Termine derselben Vorlesung (`name`) mit Datum zwischen `von` und `bis` (einschließlich)
     * bekommen `cancelled = true` bzw. bei „Findet wieder statt“ `cancelled = false`. Die Termine
     * bleiben erhalten und werden nicht gelöscht. Bei „Fällt aus“ entsteht wie im Web optional
     * ein Ersatztermin als Kopie des Termins mit neuer `id`, neuem Datum und optional neuer Startzeit.
     */
    fun applyCancelRange(
        data: UserData,
        eventId: String,
        edit: CancelRangeEdit,
        nowMillis: Long,
        newId: String = "evt-${UUID.randomUUID()}",
    ): UserData {
        val template = data.events.firstOrNull { it.id == eventId } ?: return data
        val von = if (edit.bisIso < edit.vonIso) edit.bisIso else edit.vonIso
        val bis = if (edit.bisIso < edit.vonIso) edit.vonIso else edit.bisIso
        val target = edit.cancel
        var changed = false
        val events = data.events.map { event ->
            if (event.name != template.name) return@map event
            if (event.date.isBlank() || event.date < von || event.date > bis) return@map event
            if (event.cancelled == target) return@map event
            changed = true
            event.copy(cancelled = target)
        }.toMutableList()
        if (edit.cancel) {
            val ersatz = edit.ersatzDatumIso?.trim()?.takeIf { it.isNotEmpty() }
            if (ersatz != null) {
                val start = edit.ersatzUhrzeitMin ?: template.start
                val duration = (template.end - template.start).coerceAtLeast(0)
                events.add(
                    template.copy(
                        id = newId,
                        date = ersatz,
                        start = start,
                        end = start + duration,
                        cancelled = false,
                    ),
                )
                changed = true
            }
        }
        if (!changed) return data
        return data.copy(events = events, updatedAt = nowMillis)
    }

    /** Legt ein To-Do an oder ersetzt das To-Do mit derselben `id`. */
    fun upsertTodo(data: UserData, todo: Todo, nowMillis: Long): UserData {
        val exists = data.todos.any { it.id == todo.id }
        val todos = if (exists) {
            data.todos.map { if (it.id == todo.id) todo else it }
        } else {
            data.todos + todo
        }
        return data.copy(todos = todos, updatedAt = nowMillis)
    }

    /**
     * Verschiebt ein To-Do per Ziehen auf einen Kalendertag wie `endDrag` der Web-App
     * (`t.date = d.target`). Geändert wird nur `date` im unveränderten ISO-Format der
     * Kalenderzelle; `endDate`, `time` und alle übrigen Felder bleiben erhalten. Ohne Änderung
     * oder bei unbekannter `id` bleibt das Dokument unverändert.
     */
    fun applyTodoDateDrop(
        data: UserData,
        todoId: String,
        dateIso: String,
        nowMillis: Long,
    ): UserData {
        val todo = data.todos.firstOrNull { it.id == todoId } ?: return data
        val target = dateIso.trim()
        if ((todo.date ?: "") == target) return data
        val updated = todo.copy(date = target)
        return data.copy(
            todos = data.todos.map { if (it.id == todoId) updated else it },
            updatedAt = nowMillis,
        )
    }

    /**
     * Ändert die Web-kompatiblen Benachrichtigungs-Einstellungen in `settings.notify`
     * (globale Vorwarnzeit, Modul-Erinnerungen, Fristen am Morgen). Andere Einstellungen und
     * unbekannte Felder in `settings.notify` bleiben erhalten.
     */
    fun updateNotify(
        data: UserData,
        nowMillis: Long,
        transform: (JsonObject) -> JsonObject,
    ): UserData {
        val current = data.settings.notify ?: JsonObject(emptyMap())
        val updated = transform(current)
        if (data.settings.notify != null && updated == current) return data
        return data.copy(
            settings = data.settings.copy(notify = updated),
            updatedAt = nowMillis,
        )
    }

    /**
     * Speichert das Notenziel wie die Web-App in `settings.gradeGoal` (`avg`, `ects`, `scenario`).
     * Werte außerhalb der Grenzen (Schnitt 1–5, ECTS 1–400) werden nicht übernommen.
     */
    fun updateGradeGoal(data: UserData, avg: Double, ects: Int, scenario: Double, nowMillis: Long): UserData {
        val cleanAvg = Math.round(avg * 10.0) / 10.0
        if (!cleanAvg.isFinite() || cleanAvg < 1.0 || cleanAvg > 5.0) return data
        if (ects < 1 || ects > 400) return data
        val cleanScenario = if (scenario.isFinite() && scenario >= 1.0 && scenario <= 5.0) {
            Math.round(scenario * 10.0) / 10.0
        } else {
            GradeGoal.DEFAULT_SCENARIO
        }
        val updated = GradeGoal(
            avg = cleanAvg,
            ects = ects,
            scenario = cleanScenario,
            extras = data.settings.gradeGoal?.extras ?: JsonObject(emptyMap()),
        )
        if (data.settings.gradeGoal == updated) return data
        return data.copy(
            settings = data.settings.copy(gradeGoal = updated),
            updatedAt = nowMillis,
        )
    }

    /** Kompakte Kopfzeile wie `headset` der Web-App in `settings.planHead` ("normal"/"kompakt"). */
    fun updatePlanHead(data: UserData, value: String, nowMillis: Long): UserData {
        val clean = if (value == "kompakt") "kompakt" else "normal"
        if (data.settings.planHead == clean) return data
        return data.copy(
            settings = data.settings.copy(planHead = clean),
            updatedAt = nowMillis,
        )
    }

    /**
     * „Alle Daten zurücksetzen“ wie `resetall` der Web-App: Events, Module, To-Dos, Karten,
     * Papierkorb und Einstellungen auf den Standard; der Gerätestand bleibt erhalten
     * (wie bei „Rückgängig“, das den Verlauf und Gerätestand nicht anfasst).
     */
    fun resetAll(data: UserData, nowMillis: Long): UserData {
        val extras = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
        data.extras["geraetStand"]?.let { extras["geraetStand"] = it }
        return UserData(
            events = emptyList(),
            modules = emptyMap(),
            todos = emptyList(),
            cards = emptyList(),
            trash = emptyList(),
            settings = Settings(),
            updatedAt = nowMillis,
            extras = JsonObject(extras),
        )
    }

    /**
     * Setzt das Tagesziel des Lerncoachs wie in der Web-App (`coachgoalset`) in `settings.coachGoal`.
     * Mindestens 1; 0 oder fehlend gilt wie im Web als 3. Übrige Einstellungen und Felder bleiben.
     */
    fun updateCoachGoal(data: UserData, goal: Int, nowMillis: Long): UserData {
        val clean = when {
            goal == 0 -> 3
            goal < 1 -> 1
            else -> goal
        }
        if (data.settings.coachGoal == clean) return data
        return data.copy(
            settings = data.settings.copy(coachGoal = clean),
            updatedAt = nowMillis,
        )
    }

    /** Legt ein Modul an oder ändert es; beim Umbenennen bleiben Termine, Aufgaben und Untermodule verknüpft. */
    fun upsertModule(
        data: UserData,
        moduleName: String,
        module: Module,
        existingName: String? = null,
        nowMillis: Long,
    ): UserData {
        val newName = moduleName.trim()
        if (newName.isEmpty()) return data
        if (existingName == null) {
            if (data.modules.containsKey(newName)) return data
            val modules = LinkedHashMap(data.modules)
            modules[newName] = module
            return data.copy(modules = modules, updatedAt = nowMillis)
        }
        if (!data.modules.containsKey(existingName)) return data
        if (newName != existingName && data.modules.containsKey(newName)) return data
        val renamed = newName != existingName
        val modules = LinkedHashMap<String, Module>()
        data.modules.forEach { (name, value) ->
            if (name == existingName) {
                modules[newName] = module
            } else {
                val updated = if (renamed && value.zu == existingName) value.copy(zu = newName) else value
                modules[name] = updated
            }
        }
        val events = if (renamed) {
            data.events.map { if (it.name == existingName) it.copy(name = newName) else it }
        } else {
            data.events
        }
        val todos = if (renamed) {
            data.todos.map { if (it.module == existingName) it.copy(module = newName) else it }
        } else {
            data.todos
        }
        return data.copy(modules = modules, events = events, todos = todos, updatedAt = nowMillis)
    }

    /**
     * Verschiebt ein Modul wie in der Web-App in den Papierkorb: `type = "module"`,
     * `data` = { color, topics, notes }, `extra` = { name }.
     */
    fun deleteModule(data: UserData, moduleName: String, nowMillis: Long): UserData {
        val module = data.modules[moduleName] ?: return data
        val item = TrashItem(
            id = newTrashId(),
            type = "module",
            data = UserDataJson.moduleTrashData(module),
            extra = JsonObject(mapOf("name" to JsonPrimitive(moduleName))),
            deletedAt = nowMillis,
        )
        return data.copy(
            modules = data.modules.filterKeys { it != moduleName },
            trash = data.trash + item,
            updatedAt = nowMillis,
        )
    }

    /** Fügt einem Modul ein Thema hinzu. */
    fun addTopic(data: UserData, moduleName: String, title: String, nowMillis: Long): UserData {
        val clean = title.trim()
        if (clean.isEmpty()) return data
        val topic = Topic(id = newId("topic"), title = clean, stand = "offen")
        return updateModule(data, moduleName, nowMillis) { module ->
            module.copy(topics = module.topics + topic)
        }
    }

    /** Schaltet ein Thema zwischen erledigt (`stand = "fertig"`) und offen um. */
    fun toggleTopicDone(data: UserData, moduleName: String, topicId: String, nowMillis: Long): UserData =
        updateModule(data, moduleName, nowMillis) { module ->
            if (module.topics.none { it.id == topicId }) return@updateModule module
            val topics = module.topics.map { topic ->
                if (topic.id != topicId) {
                    topic
                } else {
                    val done = topic.stand?.trim()?.equals("fertig", ignoreCase = true) == true
                    topic.copy(stand = if (done) "offen" else "fertig")
                }
            }
            module.copy(topics = topics)
        }

    /** Benennt ein Thema um (leere Namen werden ignoriert). */
    fun renameTopic(data: UserData, moduleName: String, topicId: String, title: String, nowMillis: Long): UserData {
        val clean = title.trim()
        if (clean.isEmpty()) return data
        return updateModule(data, moduleName, nowMillis) { module ->
            if (module.topics.none { it.id == topicId }) return@updateModule module
            module.copy(
                topics = module.topics.map { topic ->
                    if (topic.id == topicId) topic.copy(title = clean) else topic
                },
            )
        }
    }

    /**
     * Fügt eine Wissenslücke direkt am Thema hinzu (Web: `luecke`-Formular in der Themen-Detailansicht).
     * Ein offenes Thema wird dabei wie im Web auf „dran“ gesetzt.
     */
    fun addTopicGap(data: UserData, moduleName: String, topicId: String, text: String, nowMillis: Long): UserData {
        val clean = text.trim()
        if (clean.isEmpty()) return data
        val gap = TopicGap(id = newId("gap"), text = clean, done = false)
        return updateModule(data, moduleName, nowMillis) { module ->
            if (module.topics.none { it.id == topicId }) return@updateModule module
            module.copy(
                topics = module.topics.map { topic ->
                    if (topic.id != topicId) {
                        topic
                    } else {
                        val stand = topic.stand?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
                        topic.copy(
                            luecken = topic.luecken.orEmpty() + gap,
                            stand = if (stand.isEmpty() || stand == "offen") "dran" else topic.stand,
                        )
                    }
                },
            )
        }
    }

    /** Löscht ein Thema; Notizen dazu bleiben erhalten, verlieren aber die Themenzuordnung. */
    fun deleteTopic(data: UserData, moduleName: String, topicId: String, nowMillis: Long): UserData =
        updateModule(data, moduleName, nowMillis) { module ->
            if (module.topics.none { it.id == topicId }) return@updateModule module
            module.copy(
                topics = module.topics.filterNot { it.id == topicId },
                notes = module.notes.map { note -> if (note.topicId == topicId) note.copy(topicId = null) else note },
            )
        }

    /**
     * Legt eine neue Notiz mit mehrzeiligem Text an; mit [topicId] gehört sie wie im Web
     * zu einem Thema („+ Eintrag“ in der Themen-Detailansicht).
     */
    fun addModuleNote(
        data: UserData,
        moduleName: String,
        text: String,
        dateIso: String,
        nowMillis: Long,
        topicId: String? = null,
    ): UserData {
        val clean = text.trim()
        if (clean.isEmpty()) return data
        val module = data.modules[moduleName] ?: return data
        val linkedTopic = topicId?.takeIf { id -> module.topics.any { it.id == id } }
        val note = Note(
            id = newId("note"),
            date = dateIso,
            done = clean,
            todo = "",
            unklar = "",
            unklarList = emptyList(),
            created = nowMillis,
            topicId = linkedTopic,
        )
        return updateModule(data, moduleName, nowMillis) { current ->
            current.copy(notes = current.notes + note)
        }
    }

    /** Ändert den mehrzeiligen Text einer Notiz; Datum, Thema und Wissenslücken bleiben erhalten. */
    fun updateModuleNote(data: UserData, moduleName: String, noteId: String, text: String, nowMillis: Long): UserData =
        updateModule(data, moduleName, nowMillis) { module ->
            if (module.notes.none { it.id == noteId }) return@updateModule module
            val clean = text.trim()
            module.copy(
                notes = module.notes.map { note -> if (note.id == noteId) note.copy(done = clean) else note },
            )
        }

    /**
     * Verschiebt eine Notiz eines Moduls in den Papierkorb wie `ndel` der Web-App:
     * `type = "note"`, `data` = Notiz-JSON, `extra` = { module: Modulname }.
     */
    fun deleteModuleNote(data: UserData, moduleName: String, noteId: String, nowMillis: Long): UserData {
        val module = data.modules[moduleName] ?: return data
        val note = module.notes.firstOrNull { it.id == noteId } ?: return data
        val item = TrashItem(
            id = newTrashId(),
            type = "note",
            data = UserDataJson.noteToJson(note),
            extra = JsonObject(mapOf("module" to JsonPrimitive(moduleName))),
            deletedAt = nowMillis,
        )
        val modules = LinkedHashMap(data.modules)
        modules[moduleName] = module.copy(notes = module.notes.filterNot { it.id == noteId })
        return data.copy(
            modules = modules,
            trash = data.trash + item,
            updatedAt = nowMillis,
        )
    }

    /**
     * Speichert eine Notiz aus dem Notizfenster im Stundenplan wie `data-form="note"` der Web-App:
     * Datum, Text, Thema und Unklar-Punkte. Ohne [noteId] entsteht eine neue Notiz; ein offenes
     * Thema wird wie im Web auf `dran` gesetzt. Leere Unklar-Punkte werden verworfen.
     *
     * Ist [newTopicTitle] nicht leer, wird das Thema wie im Web über den Titel aufgelöst:
     * bestehendes Thema (ohne Groß-/Kleinschreibung), Umbenennen bei ähnlichem Titel der
     * bearbeiteten Notiz oder neues Thema (`stand = "dran"`). Fehlt das Modul, wird es wie
     * `ensureModule` mit einer Farbe aus der Palette angelegt.
     */
    fun saveModuleNote(
        data: UserData,
        moduleName: String,
        noteId: String?,
        dateIso: String,
        text: String,
        topicId: String?,
        gaps: List<NoteGap>,
        nowMillis: Long,
        newNoteId: String = newId("note"),
        newTopicTitle: String = "",
        newTopicId: String = newId("topic"),
    ): UserData {
        if (moduleName.isBlank()) return data
        val cleanText = text.trim()
        val cleanTitle = newTopicTitle.trim()
        val cleanGaps = gaps.mapNotNull { gap ->
            val clean = gap.text.trim()
            if (clean.isEmpty()) null else gap.copy(id = gap.id.ifBlank { newId("gap") }, text = clean)
        }
        if (cleanText.isEmpty() && topicId == null && cleanTitle.isEmpty() && cleanGaps.isEmpty()) return data
        val baseData = if (data.modules.containsKey(moduleName)) {
            data
        } else {
            val modules = LinkedHashMap(data.modules)
            modules[moduleName] = Module(color = ensureModuleColor(data))
            data.copy(modules = modules)
        }
        val module = baseData.modules.getValue(moduleName)
        val existing = noteId?.let { id -> module.notes.firstOrNull { it.id == id } }
        // Wie im Web: eine geänderte, inzwischen gelöschte Notiz wird nicht als neue angelegt.
        if (noteId != null && existing == null) return data
        var topics = module.topics
        val linkedTopic: String? = if (cleanTitle.isNotEmpty()) {
            val curTopic = existing?.topicId?.let { id -> topics.firstOrNull { it.id == id } }
            val hit = topics.firstOrNull { it.title.trim().equals(cleanTitle, ignoreCase = true) }
            when {
                hit != null -> hit.id
                curTopic != null && !curTopic.title.trim().equals(cleanTitle, ignoreCase = true) &&
                    similarTitle(curTopic.title, cleanTitle) -> {
                    topics = topics.map { if (it.id == curTopic.id) it.copy(title = cleanTitle) else it }
                    curTopic.id
                }
                else -> {
                    val fresh = Topic(id = newTopicId, title = cleanTitle, stand = "offen")
                    topics = topics + fresh
                    fresh.id
                }
            }
        } else {
            topicId?.takeIf { id -> topics.any { it.id == id } }
        }
        fun withFormFields(base: Note): Note = withNoteGaps(base, cleanGaps).let { note ->
            note.copy(
                done = cleanText,
                todo = "",
                topicId = linkedTopic,
                extras = JsonObject(note.extras.filterKeys { it != "unklarErledigt" }),
            )
        }
        val note = if (existing != null) {
            withFormFields(existing).copy(date = dateIso)
        } else {
            withFormFields(Note(id = newNoteId, date = dateIso, created = nowMillis))
        }
        return updateModule(baseData, moduleName, nowMillis) { current ->
            val notes = if (existing != null) {
                if (current.notes.none { it.id == existing.id }) return@updateModule current
                current.notes.map { if (it.id == existing.id) note else it }
            } else {
                current.notes + note
            }
            val finalTopics = if (linkedTopic != null) {
                topics.map { topic ->
                    if (topic.id == linkedTopic && (topic.stand ?: "offen") == "offen") {
                        topic.copy(stand = "dran")
                    } else {
                        topic
                    }
                }
            } else {
                topics
            }
            current.copy(notes = notes, topics = finalTopics)
        }
    }

    /** Fügt eine Wissenslücke auf Modulebene hinzu. */
    fun addModuleGap(data: UserData, moduleName: String, text: String, nowMillis: Long): UserData {
        val clean = text.trim()
        if (clean.isEmpty()) return data
        val gap = TopicGap(id = newId("gap"), text = clean, done = false)
        return updateModule(data, moduleName, nowMillis) { module ->
            module.copy(luecken = module.luecken.orEmpty() + gap)
        }
    }

    /**
     * Schaltet eine Wissenslücke um. Schlüssel wie in `ModuleLogic`:
     * `module:<gapId>`, `topic:<topicId>:<gapId>`, `note:<noteId>:<gapId>`, `note-text:<noteId>`.
     */
    fun toggleGap(data: UserData, moduleName: String, gapKey: String, nowMillis: Long): UserData =
        updateModule(data, moduleName, nowMillis) { module -> toggleGapInModule(module, gapKey) }

    /** Entfernt eine Wissenslücke (Modulebene, Thema oder Notiz). */
    fun deleteGap(data: UserData, moduleName: String, gapKey: String, nowMillis: Long): UserData =
        updateModule(data, moduleName, nowMillis) { module -> deleteGapInModule(module, gapKey) }

    /** Legt einen Link an oder ersetzt den Link mit derselben `id`. */
    fun upsertModuleLink(data: UserData, moduleName: String, link: Link, nowMillis: Long): UserData =
        updateModule(data, moduleName, nowMillis) { module ->
            val links = module.links.orEmpty()
            val updated = if (links.any { it.id == link.id }) {
                links.map { if (it.id == link.id) link else it }
            } else {
                links + link
            }
            module.copy(links = updated)
        }

    /** Entfernt einen Link. */
    fun deleteModuleLink(data: UserData, moduleName: String, linkId: String, nowMillis: Long): UserData =
        updateModule(data, moduleName, nowMillis) { module ->
            val links = module.links.orEmpty()
            if (links.none { it.id == linkId }) return@updateModule module
            module.copy(links = links.filterNot { it.id == linkId })
        }

    /** Verschiebt einen Termin in den Papierkorb (`type = "event"`, `data` = Termin-JSON). */
    fun deleteEvent(data: UserData, eventId: String, nowMillis: Long): UserData {
        val event = data.events.firstOrNull { it.id == eventId } ?: return data
        val item = TrashItem(
            id = newTrashId(),
            type = "event",
            data = UserDataJson.eventToJson(event),
            extra = null,
            deletedAt = nowMillis,
        )
        return data.copy(
            events = data.events.filterNot { it.id == eventId },
            trash = data.trash + item,
            updatedAt = nowMillis,
        )
    }

    /** Verschiebt ein To-Do in den Papierkorb (`type = "todo"`, `data` = To-Do-JSON). */
    fun deleteTodo(data: UserData, todoId: String, nowMillis: Long): UserData {
        val todo = data.todos.firstOrNull { it.id == todoId } ?: return data
        val item = TrashItem(
            id = newTrashId(),
            type = "todo",
            data = UserDataJson.todoToJson(todo),
            extra = null,
            deletedAt = nowMillis,
        )
        return data.copy(
            todos = data.todos.filterNot { it.id == todoId },
            trash = data.trash + item,
            updatedAt = nowMillis,
        )
    }

    /**
     * Stellt einen Termin, ein To-Do, ein Modul oder eine Notiz aus dem Papierkorb wieder her
     * und entfernt den Papierkorb-Eintrag. Andere Typen (z. B. Karten, Themen) bleiben unverändert.
     */
    fun restoreTrash(data: UserData, trashId: String, nowMillis: Long): UserData {
        val item = data.trash.firstOrNull { it.id == trashId } ?: return data
        val obj = item.data as? JsonObject ?: return data
        return when (item.type) {
            "event" -> {
                val event = UserDataJson.parseEvent(obj)
                if (event.id.isBlank()) return data
                val exists = data.events.any { it.id == event.id }
                data.copy(
                    events = if (exists) data.events else data.events + event,
                    trash = data.trash.filterNot { it.id == trashId },
                    updatedAt = nowMillis,
                )
            }
            "todo" -> {
                val todo = UserDataJson.parseTodo(obj)
                if (todo.id.isBlank()) return data
                val exists = data.todos.any { it.id == todo.id }
                data.copy(
                    todos = if (exists) data.todos else data.todos + todo,
                    trash = data.trash.filterNot { it.id == trashId },
                    updatedAt = nowMillis,
                )
            }
            "note" -> {
                val note = UserDataJson.parseNote(obj)
                if (note.id.isBlank()) return data
                val moduleName = ((item.extra as? JsonObject)?.get("module") as? JsonPrimitive)
                    ?.contentOrNull?.trim()
                if (moduleName.isNullOrEmpty()) return data
                val existing = data.modules[moduleName]
                val module = when {
                    existing == null -> Module(color = ensureModuleColor(data), notes = listOf(note))
                    existing.notes.any { it.id == note.id } -> existing
                    else -> existing.copy(notes = existing.notes + note)
                }
                val modules = LinkedHashMap(data.modules)
                modules[moduleName] = module
                data.copy(
                    modules = modules,
                    trash = data.trash.filterNot { it.id == trashId },
                    updatedAt = nowMillis,
                )
            }
            "module" -> {
                val name = ((item.extra as? JsonObject)?.get("name") as? JsonPrimitive)
                    ?.contentOrNull?.trim()
                if (name.isNullOrEmpty()) return data
                val restored = UserDataJson.parseModule(obj)
                val existing = data.modules[name]
                val module = if (existing != null) {
                    existing.copy(
                        topics = existing.topics + restored.topics,
                        notes = existing.notes + restored.notes,
                    )
                } else {
                    restored
                }
                val modules = LinkedHashMap(data.modules)
                modules[name] = module
                data.copy(
                    modules = modules,
                    trash = data.trash.filterNot { it.id == trashId },
                    updatedAt = nowMillis,
                )
            }
            else -> data
        }
    }

    /** Entfernt einen Eintrag endgültig aus dem Papierkorb. */
    fun deleteTrashItem(data: UserData, trashId: String, nowMillis: Long): UserData {
        if (data.trash.none { it.id == trashId }) return data
        return data.copy(
            trash = data.trash.filterNot { it.id == trashId },
            updatedAt = nowMillis,
        )
    }

    private fun toggleGapInModule(module: Module, gapKey: String): Module {
        if (gapKey.startsWith("module:")) {
            val id = gapKey.removePrefix("module:")
            val gaps = module.luecken.orEmpty()
            if (gaps.none { it.id == id }) return module
            return module.copy(luecken = gaps.map { if (it.id == id) it.copy(done = !it.done) else it })
        }
        if (gapKey.startsWith("topic:")) {
            val parts = gapKey.split(":", limit = 3)
            if (parts.size < 3) return module
            val topicId = parts[1]
            val gapId = parts[2]
            val topic = module.topics.firstOrNull { it.id == topicId } ?: return module
            val gaps = topic.luecken.orEmpty()
            if (gaps.none { it.id == gapId }) return module
            val updatedTopic = topic.copy(luecken = gaps.map { if (it.id == gapId) it.copy(done = !it.done) else it })
            return module.copy(topics = module.topics.map { if (it.id == topicId) updatedTopic else it })
        }
        if (gapKey.startsWith("note:")) {
            val parts = gapKey.split(":", limit = 3)
            if (parts.size < 3) return module
            val noteId = parts[1]
            val gapId = parts[2]
            val note = module.notes.firstOrNull { it.id == noteId } ?: return module
            val gaps = note.unklarList.orEmpty()
            if (gaps.none { it.id == gapId }) return module
            val updatedGaps = gaps.map { if (it.id == gapId) it.copy(done = !it.done) else it }
            val updatedNote = withNoteGaps(note, updatedGaps)
            return module.copy(notes = module.notes.map { if (it.id == noteId) updatedNote else it })
        }
        if (gapKey.startsWith("note-text:")) {
            val noteId = gapKey.removePrefix("note-text:")
            val note = module.notes.firstOrNull { it.id == noteId } ?: return module
            val text = note.unklar?.trim()?.takeIf { it.isNotEmpty() } ?: return module
            val converted = NoteGap(id = newId("gap"), text = text, done = true)
            val updatedNote = withNoteGaps(note, note.unklarList.orEmpty() + converted)
            return module.copy(notes = module.notes.map { if (it.id == noteId) updatedNote else it })
        }
        return module
    }

    private fun deleteGapInModule(module: Module, gapKey: String): Module {
        if (gapKey.startsWith("module:")) {
            val id = gapKey.removePrefix("module:")
            val gaps = module.luecken.orEmpty()
            if (gaps.none { it.id == id }) return module
            val rest = gaps.filterNot { it.id == id }
            return module.copy(luecken = if (rest.isEmpty()) null else rest)
        }
        if (gapKey.startsWith("topic:")) {
            val parts = gapKey.split(":", limit = 3)
            if (parts.size < 3) return module
            val topicId = parts[1]
            val gapId = parts[2]
            val topic = module.topics.firstOrNull { it.id == topicId } ?: return module
            val gaps = topic.luecken.orEmpty()
            if (gaps.none { it.id == gapId }) return module
            val rest = gaps.filterNot { it.id == gapId }
            val updatedTopic = topic.copy(luecken = if (rest.isEmpty()) null else rest)
            return module.copy(topics = module.topics.map { if (it.id == topicId) updatedTopic else it })
        }
        if (gapKey.startsWith("note:")) {
            val parts = gapKey.split(":", limit = 3)
            if (parts.size < 3) return module
            val noteId = parts[1]
            val gapId = parts[2]
            val note = module.notes.firstOrNull { it.id == noteId } ?: return module
            val gaps = note.unklarList.orEmpty()
            if (gaps.none { it.id == gapId }) return module
            val updatedNote = withNoteGaps(note, gaps.filterNot { it.id == gapId })
            return module.copy(notes = module.notes.map { if (it.id == noteId) updatedNote else it })
        }
        if (gapKey.startsWith("note-text:")) {
            val noteId = gapKey.removePrefix("note-text:")
            val note = module.notes.firstOrNull { it.id == noteId } ?: return module
            if (note.unklar.isNullOrBlank()) return module
            val updatedNote = note.copy(unklar = "")
            return module.copy(notes = module.notes.map { if (it.id == noteId) updatedNote else it })
        }
        return module
    }

    private fun withNoteGaps(note: Note, gaps: List<NoteGap>): Note {
        val openText = gaps.filter { !it.done }
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
        return note.copy(
            unklarList = gaps,
            unklar = openText,
        )
    }

    private inline fun updateModule(
        data: UserData,
        moduleName: String,
        nowMillis: Long,
        transform: (Module) -> Module,
    ): UserData {
        val module = data.modules[moduleName] ?: return data
        val changed = transform(module)
        if (changed == module) return data
        val modules = LinkedHashMap(data.modules)
        modules[moduleName] = changed
        return data.copy(modules = modules, updatedAt = nowMillis)
    }

    /** Speichert das aktuelle Design als eigene Vorlage in `settings.presets` (wie „Aktuelles Design speichern“ im Web). */
    fun saveDesignPreset(
        data: UserData,
        name: String,
        colors: JsonObject,
        nowMillis: Long,
        newId: String = "preset-${UUID.randomUUID()}",
    ): UserData {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return data
        val presets = data.settings.presets.orEmpty() + Preset(id = newId, name = trimmed, colors = colors)
        return data.copy(settings = data.settings.copy(presets = presets), updatedAt = nowMillis)
    }

    /** Löscht eine eigene Design-Vorlage aus `settings.presets`. */
    fun deleteDesignPreset(data: UserData, presetId: String, nowMillis: Long): UserData {
        val presets = data.settings.presets.orEmpty()
        if (presets.none { it.id == presetId }) return data
        return data.copy(
            settings = data.settings.copy(presets = presets.filterNot { it.id == presetId }),
            updatedAt = nowMillis,
        )
    }

    /**
     * „+ Karte“ wie im Web: legt eine eigene Karte (`cards`) mit Titel, Link, Notiz und Farbe an
     * und liefert das geänderte Dokument samt neuer id.
     */
    fun addCard(
        data: UserData,
        title: String,
        url: String,
        note: String,
        color: String,
        nowMillis: Long,
    ): Pair<UserData, String> {
        val id = newId("card")
        val card = Card(id = id, title = title.trim(), url = url, note = note, color = color)
        return data.copy(cards = data.cards + card, updatedAt = nowMillis) to id
    }

    /** „Karte bearbeiten“ wie im Web: ändert Titel, Link, Notiz und Farbe; übrige Felder bleiben erhalten. */
    fun updateCard(
        data: UserData,
        cardId: String,
        title: String,
        url: String,
        note: String,
        color: String,
        nowMillis: Long,
    ): UserData {
        if (data.cards.none { it.id == cardId }) return data
        return data.copy(
            cards = data.cards.map { card ->
                if (card.id == cardId) {
                    card.copy(title = title.trim(), url = url, note = note, color = color)
                } else {
                    card
                }
            },
            updatedAt = nowMillis,
        )
    }

    /** „Löschen“ einer eigenen Karte wie im Web: ab in den Papierkorb (`type = "card"`). */
    fun deleteCard(data: UserData, cardId: String, nowMillis: Long): UserData {
        val card = data.cards.firstOrNull { it.id == cardId } ?: return data
        val item = TrashItem(
            id = newTrashId(),
            type = "card",
            data = UserDataJson.cardToJson(card),
            extra = null,
            deletedAt = nowMillis,
        )
        return data.copy(
            cards = data.cards.filterNot { it.id == cardId },
            trash = data.trash + item,
            updatedAt = nowMillis,
        )
    }

    /** Link wie im Web: ohne Angabe leer, sonst bei fehlendem Schema mit `https://` davor. */
    fun cardUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        return if (hasScheme) trimmed else "https://$trimmed"
    }

    /** Palette der Web-App (`PALETTE` in `01-kern.js`) für automatisch angelegte Module. */
    private val MODULE_PALETTE = listOf(
        "#2dd4bf", "#f59e0b", "#60a5fa", "#a78bfa", "#f472b6", "#34d399", "#fb923c", "#f87171",
    )

    /** Farbe eines automatisch angelegten Moduls wie `ensureModule` im Web. */
    private fun ensureModuleColor(data: UserData): String =
        MODULE_PALETTE[data.modules.size % MODULE_PALETTE.size]

    /**
     * Ähnlicher Titel wie `similarTitle` der Web-App (Levenshtein-Abstand höchstens ein Viertel
     * der längeren Länge, mindestens 1): beim Bearbeiten wird dann das bisherige Thema umbenannt.
     */
    private fun similarTitle(a: String, b: String): Boolean {
        val x = a.lowercase()
        val y = b.lowercase()
        val n = x.length
        val m = y.length
        if (n == 0 || m == 0) return false
        var prev = IntArray(m + 1) { it }
        for (i in 1..n) {
            val cur = IntArray(m + 1)
            cur[0] = i
            for (j in 1..m) {
                cur[j] = minOf(
                    prev[j] + 1,
                    cur[j - 1] + 1,
                    prev[j - 1] + if (x[i - 1] == y[j - 1]) 0 else 1,
                )
            }
            prev = cur
        }
        return prev[m] <= maxOf(1, maxOf(n, m) / 4)
    }

    private fun newId(prefix: String): String = "$prefix-${UUID.randomUUID()}"

    private fun newTrashId(): String = "trash-${UUID.randomUUID()}"
}
