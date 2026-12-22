package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Liest und schreibt das Dokument `user_data.data` der Web-App.
 * Bekannte Felder werden typisiert abgebildet, alle übrigen Felder bleiben unverändert erhalten.
 */
object UserDataJson {
    private val json = Json { ignoreUnknownKeys = true }

    private val ROOT_KEYS = setOf(
        "events", "modules", "todos", "cards", "trash", "settings", "updatedAt", "history", "future",
    )
    private val EVENT_KEYS = setOf(
        "id", "name", "date", "start", "end", "room", "desc", "topicId", "cancelled", "short",
        "dozent", "icsUid", "icsKey", "icsCal", "reminders",
    )
    private val REMINDER_KEYS = setOf("id", "before", "title", "body", "repeat", "on")
    private val MODULE_KEYS = setOf(
        "color", "archived", "grade", "ects", "topics", "notes", "links", "kind", "zu",
        "notebookUrl", "lernLog", "luecken",
    )
    private val TOPIC_KEYS = setOf(
        "id", "title", "stand", "sicher", "prio", "aufschub", "nichtHeute", "zuletzt", "wdhIv",
        "nextReview", "quote", "luecken", "kiNotiz",
    )
    private val QUOTE_KEYS = setOf("r", "g", "datum")
    private val GAP_KEYS = setOf("id", "text", "done")
    private val NOTE_KEYS = setOf(
        "id", "date", "done", "todo", "unklar", "unklarList", "created", "topicId", "checked",
        "checkedAt",
    )
    private val LINK_KEYS = setOf("id", "title", "url")
    private val TODO_KEYS = setOf(
        "id", "title", "type", "module", "priority", "date", "endDate", "time", "duration",
        "done", "doneAt", "subs",
    )
    private val SUBTASK_KEYS = setOf("id", "title", "done")
    private val CARD_KEYS = setOf("id", "title", "url", "note", "color", "module", "nextReview", "wdhIv")
    private val TRASH_KEYS = setOf("id", "type", "data", "extra", "deletedAt")
    private val SETTINGS_KEYS = setOf(
        "semester", "plan", "presets", "coachGoal", "breaks", "kinds", "kindGone", "icsSync",
        "planHead", "planMarks", "kiGelesen", "notify", "gradeGoal",
    )
    private val GRADE_GOAL_KEYS = setOf("avg", "ects", "scenario")
    private val PLAN_KEYS = setOf("todo", "abgabe", "klausur", "done")
    private val PRESET_KEYS = setOf("id", "name", "colors")
    private val BREAK_KEYS = setOf("id", "name", "from", "to")
    private val KIND_KEYS = setOf("id", "label")

    fun parse(text: String): UserData {
        val element = json.parseToJsonElement(text)
        val obj = element as? JsonObject ?: throw IllegalArgumentException("Dokument ist kein JSON-Objekt")
        return parse(obj)
    }

    fun parse(root: JsonObject): UserData {
        val events = root.arr("events")?.mapNotNull { (it as? JsonObject)?.let(::parseEvent) } ?: emptyList()
        val modules = LinkedHashMap<String, Module>()
        root.obj("modules")?.forEach { (name, value) ->
            (value as? JsonObject)?.let { modules[name] = parseModule(it) }
        }
        val todos = root.arr("todos")?.mapNotNull { (it as? JsonObject)?.let(::parseTodo) } ?: emptyList()
        val cards = root.arr("cards")?.mapNotNull { (it as? JsonObject)?.let(::parseCard) } ?: emptyList()
        val trash = root.arr("trash")?.mapNotNull { (it as? JsonObject)?.let(::parseTrash) } ?: emptyList()
        val settings = root.obj("settings")?.let(::parseSettings) ?: Settings()
        return UserData(
            events = events,
            modules = modules,
            todos = todos,
            cards = cards,
            trash = trash,
            settings = settings,
            updatedAt = root.long("updatedAt") ?: 0L,
            extras = root.remaining(ROOT_KEYS),
        )
    }

    fun toJson(data: UserData): JsonObject {
        val out = LinkedHashMap<String, JsonElement>()
        out.putAll(data.extras)
        out["events"] = JsonArray(data.events.map(::eventToJson))
        val moduleMap = LinkedHashMap<String, JsonElement>()
        data.modules.forEach { (name, module) -> moduleMap[name] = moduleToJson(module) }
        out["modules"] = JsonObject(moduleMap)
        out["todos"] = JsonArray(data.todos.map(::todoToJson))
        out["cards"] = JsonArray(data.cards.map(::cardToJson))
        out["trash"] = JsonArray(data.trash.map(::trashToJson))
        out["settings"] = settingsToJson(data.settings)
        out["updatedAt"] = JsonPrimitive(data.updatedAt)
        return JsonObject(out)
    }

    fun encode(data: UserData): String = toJson(data).toString()

    // ---------- Lesen ----------

    fun parseEvent(o: JsonObject): Event {
        val reminders = o.arr("reminders")?.mapNotNull { (it as? JsonObject)?.let(::parseReminder) }
        return Event(
            id = o.str("id") ?: "",
            name = o.str("name") ?: "",
            date = o.str("date") ?: "",
            start = o.int("start") ?: 0,
            end = o.int("end") ?: 0,
            room = o.str("room"),
            desc = o.str("desc"),
            topicId = o.str("topicId"),
            cancelled = o.bool("cancelled"),
            short = o.str("short"),
            dozent = o.str("dozent"),
            icsUid = o.str("icsUid"),
            icsKey = o.str("icsKey"),
            icsCal = o.str("icsCal"),
            reminders = reminders,
            extras = o.remaining(EVENT_KEYS),
        )
    }

    private fun parseReminder(o: JsonObject): EventReminder = EventReminder(
        id = o.str("id") ?: "",
        before = o.int("before"),
        title = o.str("title"),
        body = o.str("body"),
        repeat = o.str("repeat"),
        on = o.bool("on"),
        extras = o.remaining(REMINDER_KEYS),
    )

    fun parseModule(o: JsonObject): Module {
        val lernLog = o.obj("lernLog")?.let { log ->
            val map = LinkedHashMap<String, Int>()
            log.forEach { (day, value) -> map[day] = (value as? JsonPrimitive)?.doubleOrNull?.toInt() ?: 0 }
            map
        }
        return Module(
            color = o.str("color"),
            archived = o.bool("archived"),
            grade = o.dbl("grade"),
            ects = o.dbl("ects"),
            topics = o.arr("topics")?.mapNotNull { (it as? JsonObject)?.let(::parseTopic) } ?: emptyList(),
            notes = o.arr("notes")?.mapNotNull { (it as? JsonObject)?.let(::parseNote) } ?: emptyList(),
            links = o.arr("links")?.mapNotNull { (it as? JsonObject)?.let(::parseLink) },
            kind = o.str("kind"),
            zu = o.str("zu"),
            notebookUrl = o.str("notebookUrl"),
            lernLog = lernLog,
            luecken = o.arr("luecken")?.mapNotNull { (it as? JsonObject)?.let(::parseGap) },
            extras = o.remaining(MODULE_KEYS),
        )
    }

    private fun parseTopic(o: JsonObject): Topic = Topic(
        id = o.str("id") ?: "",
        title = o.str("title") ?: "",
        stand = o.str("stand"),
        sicher = o.str("sicher"),
        prio = o.str("prio"),
        aufschub = o.int("aufschub"),
        nichtHeute = o.str("nichtHeute"),
        zuletzt = o.str("zuletzt"),
        wdhIv = o.int("wdhIv"),
        nextReview = o.str("nextReview"),
        quote = o.obj("quote")?.let(::parseQuote),
        luecken = o.arr("luecken")?.mapNotNull { (it as? JsonObject)?.let(::parseGap) },
        kiNotiz = o.str("kiNotiz"),
        extras = o.remaining(TOPIC_KEYS),
    )

    private fun parseQuote(o: JsonObject): TopicQuote = TopicQuote(
        r = o.int("r"),
        g = o.int("g"),
        datum = o.str("datum"),
        extras = o.remaining(QUOTE_KEYS),
    )

    private fun parseGap(o: JsonObject): TopicGap = TopicGap(
        id = o.str("id") ?: "",
        text = o.str("text") ?: "",
        done = o.bool("done") ?: false,
        extras = o.remaining(GAP_KEYS),
    )

    private fun parseNoteGap(o: JsonObject): NoteGap = NoteGap(
        id = o.str("id") ?: "",
        text = o.str("text") ?: "",
        done = o.bool("done") ?: false,
        extras = o.remaining(GAP_KEYS),
    )

    private fun parseNote(o: JsonObject): Note = Note(
        id = o.str("id") ?: "",
        date = o.str("date"),
        done = o.str("done"),
        todo = o.str("todo"),
        unklar = o.str("unklar"),
        unklarList = o.arr("unklarList")?.mapNotNull { (it as? JsonObject)?.let(::parseNoteGap) },
        created = o.long("created"),
        topicId = o.str("topicId"),
        checked = o.bool("checked"),
        checkedAt = o.str("checkedAt"),
        extras = o.remaining(NOTE_KEYS),
    )

    private fun parseLink(o: JsonObject): Link = Link(
        id = o.str("id") ?: "",
        title = o.str("title"),
        url = o.str("url"),
        extras = o.remaining(LINK_KEYS),
    )

    fun parseTodo(o: JsonObject): Todo = Todo(
        id = o.str("id") ?: "",
        title = o.str("title") ?: "",
        type = o.str("type") ?: "todo",
        module = o.str("module"),
        priority = o.str("priority"),
        date = o.str("date"),
        endDate = o.str("endDate"),
        time = o.str("time"),
        duration = o.int("duration"),
        done = o.bool("done") ?: false,
        doneAt = o.str("doneAt"),
        subs = o.arr("subs")?.mapNotNull { (it as? JsonObject)?.let(::parseSubtask) },
        extras = o.remaining(TODO_KEYS),
    )

    private fun parseSubtask(o: JsonObject): Subtask = Subtask(
        id = o.str("id") ?: "",
        title = o.str("title") ?: "",
        done = o.bool("done") ?: false,
        extras = o.remaining(SUBTASK_KEYS),
    )

    private fun parseCard(o: JsonObject): Card = Card(
        id = o.str("id") ?: "",
        title = o.str("title") ?: "",
        url = o.str("url"),
        note = o.str("note"),
        color = o.str("color"),
        module = o.str("module"),
        nextReview = o.str("nextReview"),
        wdhIv = o.int("wdhIv"),
        extras = o.remaining(CARD_KEYS),
    )

    private fun parseTrash(o: JsonObject): TrashItem = TrashItem(
        id = o.str("id") ?: "",
        type = o.str("type") ?: "",
        data = o["data"] ?: JsonNull,
        extra = o["extra"],
        deletedAt = o.long("deletedAt") ?: 0L,
        extras = o.remaining(TRASH_KEYS),
    )

    private fun parseSettings(o: JsonObject): Settings = Settings(
        semester = o.str("semester"),
        plan = o.obj("plan")?.let(::parsePlanColors),
        presets = o.arr("presets")?.mapNotNull { (it as? JsonObject)?.let(::parsePreset) },
        coachGoal = o.int("coachGoal"),
        breaks = o.arr("breaks")?.mapNotNull { (it as? JsonObject)?.let(::parseBreak) },
        kinds = o.arr("kinds")?.mapNotNull { (it as? JsonObject)?.let(::parseKind) },
        kindGone = o.obj("kindGone")?.let { gone ->
            val map = LinkedHashMap<String, String>()
            gone.forEach { (key, value) -> map[key] = (value as? JsonPrimitive)?.contentOrNull ?: "" }
            map
        },
        icsSync = o.obj("icsSync"),
        planHead = o.str("planHead"),
        planMarks = o["planMarks"],
        kiGelesen = o["kiGelesen"],
        notify = o.obj("notify"),
        gradeGoal = o.obj("gradeGoal")?.let(::parseGradeGoal),
        extras = o.remaining(SETTINGS_KEYS),
    )

    /** Liest das Notenziel (`settings.gradeGoal` der Web-App, Felder `avg`, `ects`, `scenario`). */
    fun parseGradeGoal(o: JsonObject): GradeGoal = GradeGoal(
        avg = o.dbl("avg") ?: GradeGoal.DEFAULT_AVG,
        ects = o.dbl("ects")?.let { Math.round(it).toInt() } ?: GradeGoal.DEFAULT_ECTS,
        scenario = o.dbl("scenario") ?: GradeGoal.DEFAULT_SCENARIO,
        extras = o.remaining(GRADE_GOAL_KEYS),
    )

    private fun parsePlanColors(o: JsonObject): PlanColors = PlanColors(
        todo = o.str("todo"),
        abgabe = o.str("abgabe"),
        klausur = o.str("klausur"),
        done = o.str("done"),
        extras = o.remaining(PLAN_KEYS),
    )

    private fun parsePreset(o: JsonObject): Preset = Preset(
        id = o.str("id"),
        name = o.str("name"),
        colors = o.obj("colors"),
        extras = o.remaining(PRESET_KEYS),
    )

    private fun parseBreak(o: JsonObject): BreakEntry = BreakEntry(
        id = o.str("id"),
        name = o.str("name"),
        from = o.str("from"),
        to = o.str("to"),
        extras = o.remaining(BREAK_KEYS),
    )

    private fun parseKind(o: JsonObject): Kind = Kind(
        id = o.str("id"),
        label = o.str("label"),
        extras = o.remaining(KIND_KEYS),
    )

    // ---------- Schreiben ----------

    fun eventToJson(e: Event): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(e.extras)
        m["id"] = JsonPrimitive(e.id)
        m["name"] = JsonPrimitive(e.name)
        m["date"] = JsonPrimitive(e.date)
        m["start"] = JsonPrimitive(e.start)
        m["end"] = JsonPrimitive(e.end)
        e.room?.let { m["room"] = JsonPrimitive(it) }
        e.desc?.let { m["desc"] = JsonPrimitive(it) }
        e.topicId?.let { m["topicId"] = JsonPrimitive(it) }
        e.cancelled?.let { m["cancelled"] = JsonPrimitive(it) }
        e.short?.let { m["short"] = JsonPrimitive(it) }
        e.dozent?.let { m["dozent"] = JsonPrimitive(it) }
        e.icsUid?.let { m["icsUid"] = JsonPrimitive(it) }
        e.icsKey?.let { m["icsKey"] = JsonPrimitive(it) }
        e.icsCal?.let { m["icsCal"] = JsonPrimitive(it) }
        e.reminders?.let { list -> m["reminders"] = JsonArray(list.map(::reminderToJson)) }
        return JsonObject(m)
    }

    private fun reminderToJson(r: EventReminder): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(r.extras)
        m["id"] = JsonPrimitive(r.id)
        r.before?.let { m["before"] = JsonPrimitive(it) }
        r.title?.let { m["title"] = JsonPrimitive(it) }
        r.body?.let { m["body"] = JsonPrimitive(it) }
        r.repeat?.let { m["repeat"] = JsonPrimitive(it) }
        r.on?.let { m["on"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    private fun moduleToJson(mod: Module): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(mod.extras)
        mod.color?.let { m["color"] = JsonPrimitive(it) }
        mod.archived?.let { m["archived"] = JsonPrimitive(it) }
        mod.grade?.let { m["grade"] = numberToJson(it) }
        mod.ects?.let { m["ects"] = numberToJson(it) }
        m["topics"] = JsonArray(mod.topics.map(::topicToJson))
        m["notes"] = JsonArray(mod.notes.map(::noteToJson))
        mod.links?.let { m["links"] = JsonArray(it.map(::linkToJson)) }
        mod.kind?.let { m["kind"] = JsonPrimitive(it) }
        mod.zu?.let { m["zu"] = JsonPrimitive(it) }
        mod.notebookUrl?.let { m["notebookUrl"] = JsonPrimitive(it) }
        mod.lernLog?.let { log ->
            val map = LinkedHashMap<String, JsonElement>()
            log.forEach { (day, count) -> map[day] = JsonPrimitive(count) }
            m["lernLog"] = JsonObject(map)
        }
        mod.luecken?.let { m["luecken"] = JsonArray(it.map(::gapToJson)) }
        return JsonObject(m)
    }

    /** Papierkorb-Inhalt eines Moduls wie in der Web-App: nur Farbe, Themen und Notizen. */
    fun moduleTrashData(mod: Module): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        mod.color?.let { m["color"] = JsonPrimitive(it) }
        m["topics"] = JsonArray(mod.topics.map(::topicToJson))
        m["notes"] = JsonArray(mod.notes.map(::noteToJson))
        return JsonObject(m)
    }

    private fun topicToJson(t: Topic): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(t.extras)
        m["id"] = JsonPrimitive(t.id)
        m["title"] = JsonPrimitive(t.title)
        t.stand?.let { m["stand"] = JsonPrimitive(it) }
        t.sicher?.let { m["sicher"] = JsonPrimitive(it) }
        t.prio?.let { m["prio"] = JsonPrimitive(it) }
        t.aufschub?.let { m["aufschub"] = JsonPrimitive(it) }
        t.nichtHeute?.let { m["nichtHeute"] = JsonPrimitive(it) }
        t.zuletzt?.let { m["zuletzt"] = JsonPrimitive(it) }
        t.wdhIv?.let { m["wdhIv"] = JsonPrimitive(it) }
        t.nextReview?.let { m["nextReview"] = JsonPrimitive(it) }
        t.quote?.let { m["quote"] = quoteToJson(it) }
        t.luecken?.let { m["luecken"] = JsonArray(it.map(::gapToJson)) }
        t.kiNotiz?.let { m["kiNotiz"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    private fun quoteToJson(q: TopicQuote): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(q.extras)
        q.r?.let { m["r"] = JsonPrimitive(it) }
        q.g?.let { m["g"] = JsonPrimitive(it) }
        q.datum?.let { m["datum"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    private fun gapToJson(g: TopicGap): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(g.extras)
        m["id"] = JsonPrimitive(g.id)
        m["text"] = JsonPrimitive(g.text)
        m["done"] = JsonPrimitive(g.done)
        return JsonObject(m)
    }

    private fun noteGapToJson(g: NoteGap): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(g.extras)
        m["id"] = JsonPrimitive(g.id)
        m["text"] = JsonPrimitive(g.text)
        m["done"] = JsonPrimitive(g.done)
        return JsonObject(m)
    }

    private fun noteToJson(n: Note): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(n.extras)
        m["id"] = JsonPrimitive(n.id)
        n.date?.let { m["date"] = JsonPrimitive(it) }
        n.done?.let { m["done"] = JsonPrimitive(it) }
        n.todo?.let { m["todo"] = JsonPrimitive(it) }
        n.unklar?.let { m["unklar"] = JsonPrimitive(it) }
        n.unklarList?.let { m["unklarList"] = JsonArray(it.map(::noteGapToJson)) }
        n.created?.let { m["created"] = JsonPrimitive(it) }
        n.topicId?.let { m["topicId"] = JsonPrimitive(it) }
        n.checked?.let { m["checked"] = JsonPrimitive(it) }
        n.checkedAt?.let { m["checkedAt"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    private fun linkToJson(l: Link): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(l.extras)
        m["id"] = JsonPrimitive(l.id)
        l.title?.let { m["title"] = JsonPrimitive(it) }
        l.url?.let { m["url"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    fun todoToJson(t: Todo): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(t.extras)
        m["id"] = JsonPrimitive(t.id)
        m["title"] = JsonPrimitive(t.title)
        m["type"] = JsonPrimitive(t.type)
        m["done"] = JsonPrimitive(t.done)
        t.module?.let { m["module"] = JsonPrimitive(it) }
        t.priority?.let { m["priority"] = JsonPrimitive(it) }
        t.date?.let { m["date"] = JsonPrimitive(it) }
        t.endDate?.let { m["endDate"] = JsonPrimitive(it) }
        t.time?.let { m["time"] = JsonPrimitive(it) }
        t.duration?.let { m["duration"] = JsonPrimitive(it) }
        t.doneAt?.let { m["doneAt"] = JsonPrimitive(it) }
        t.subs?.let { m["subs"] = JsonArray(it.map(::subtaskToJson)) }
        return JsonObject(m)
    }

    private fun subtaskToJson(s: Subtask): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(s.extras)
        m["id"] = JsonPrimitive(s.id)
        m["title"] = JsonPrimitive(s.title)
        m["done"] = JsonPrimitive(s.done)
        return JsonObject(m)
    }

    private fun cardToJson(c: Card): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(c.extras)
        m["id"] = JsonPrimitive(c.id)
        m["title"] = JsonPrimitive(c.title)
        c.url?.let { m["url"] = JsonPrimitive(it) }
        c.note?.let { m["note"] = JsonPrimitive(it) }
        c.color?.let { m["color"] = JsonPrimitive(it) }
        c.module?.let { m["module"] = JsonPrimitive(it) }
        c.nextReview?.let { m["nextReview"] = JsonPrimitive(it) }
        c.wdhIv?.let { m["wdhIv"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    private fun trashToJson(t: TrashItem): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(t.extras)
        m["id"] = JsonPrimitive(t.id)
        m["type"] = JsonPrimitive(t.type)
        m["data"] = t.data
        t.extra?.let { m["extra"] = it }
        m["deletedAt"] = JsonPrimitive(t.deletedAt)
        return JsonObject(m)
    }

    private fun settingsToJson(s: Settings): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(s.extras)
        s.semester?.let { m["semester"] = JsonPrimitive(it) }
        s.plan?.let { m["plan"] = planColorsToJson(it) }
        s.presets?.let { list -> m["presets"] = JsonArray(list.map(::presetToJson)) }
        s.coachGoal?.let { m["coachGoal"] = JsonPrimitive(it) }
        s.breaks?.let { list -> m["breaks"] = JsonArray(list.map(::breakToJson)) }
        s.kinds?.let { list -> m["kinds"] = JsonArray(list.map(::kindToJson)) }
        s.kindGone?.let { gone ->
            val map = LinkedHashMap<String, JsonElement>()
            gone.forEach { (key, value) -> map[key] = JsonPrimitive(value) }
            m["kindGone"] = JsonObject(map)
        }
        s.icsSync?.let { m["icsSync"] = it }
        s.planHead?.let { m["planHead"] = JsonPrimitive(it) }
        s.planMarks?.let { m["planMarks"] = it }
        s.kiGelesen?.let { m["kiGelesen"] = it }
        s.notify?.let { m["notify"] = it }
        s.gradeGoal?.let { m["gradeGoal"] = gradeGoalToJson(it) }
        return JsonObject(m)
    }

    private fun gradeGoalToJson(g: GradeGoal): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(g.extras)
        m["avg"] = numberToJson(g.avg)
        m["ects"] = JsonPrimitive(g.ects)
        m["scenario"] = numberToJson(g.scenario)
        return JsonObject(m)
    }

    private fun planColorsToJson(p: PlanColors): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(p.extras)
        p.todo?.let { m["todo"] = JsonPrimitive(it) }
        p.abgabe?.let { m["abgabe"] = JsonPrimitive(it) }
        p.klausur?.let { m["klausur"] = JsonPrimitive(it) }
        p.done?.let { m["done"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    private fun presetToJson(p: Preset): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(p.extras)
        p.id?.let { m["id"] = JsonPrimitive(it) }
        p.name?.let { m["name"] = JsonPrimitive(it) }
        p.colors?.let { m["colors"] = it }
        return JsonObject(m)
    }

    private fun breakToJson(b: BreakEntry): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(b.extras)
        b.id?.let { m["id"] = JsonPrimitive(it) }
        b.name?.let { m["name"] = JsonPrimitive(it) }
        b.from?.let { m["from"] = JsonPrimitive(it) }
        b.to?.let { m["to"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    private fun kindToJson(k: Kind): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        m.putAll(k.extras)
        k.id?.let { m["id"] = JsonPrimitive(it) }
        k.label?.let { m["label"] = JsonPrimitive(it) }
        return JsonObject(m)
    }

    private fun numberToJson(value: Double): JsonElement {
        val asLong = value.toLong()
        return if (value == asLong.toDouble()) JsonPrimitive(asLong) else JsonPrimitive(value)
    }
}

// ---------- Vergleiche (wie JSON.stringify nach JSON.parse in der Web-App) ----------

internal fun jsonEquals(a: JsonElement?, b: JsonElement?): Boolean {
    if (a == null || b == null) return a == null && b == null
    return canonicalJson(a) == canonicalJson(b)
}

private fun canonicalJson(element: JsonElement): String = when (element) {
    is JsonObject -> element.keys.sorted().joinToString(prefix = "{", postfix = "}", separator = ",") { key ->
        JsonPrimitive(key).toString() + ":" + canonicalJson(element.getValue(key))
    }
    is JsonArray -> element.joinToString(prefix = "[", postfix = "]", separator = ",") { canonicalJson(it) }
    is JsonPrimitive -> canonicalPrimitive(element)
    else -> element.toString()
}

private fun canonicalPrimitive(primitive: JsonPrimitive): String {
    if (primitive is JsonNull) return "null"
    if (primitive.isString) return primitive.toString()
    primitive.booleanOrNull?.let { return it.toString() }
    val number = primitive.doubleOrNull
    if (number != null) {
        if (number.isNaN() || number.isInfinite()) return primitive.toString()
        val normalized = if (number == 0.0) 0.0 else number
        return if (normalized == normalized.toLong().toDouble()) normalized.toLong().toString() else normalized.toString()
    }
    return primitive.toString()
}

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }

private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }

private fun JsonObject.dbl(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

private fun JsonObject.remaining(known: Set<String>): JsonObject {
    val map = LinkedHashMap<String, JsonElement>()
    for ((key, value) in this) {
        if (key !in known) map[key] = value
    }
    return JsonObject(map)
}
