package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Kotlin-Abbild des Dokuments in `user_data.data` (feldgleich zum JSON der Web-App).
 * Unbekannte Felder bleiben in `extras` erhalten und werden beim Schreiben wieder ausgegeben.
 */
data class UserData(
    val events: List<Event> = emptyList(),
    val modules: Map<String, Module> = emptyMap(),
    val todos: List<Todo> = emptyList(),
    val cards: List<Card> = emptyList(),
    val trash: List<TrashItem> = emptyList(),
    val settings: Settings = Settings(),
    val updatedAt: Long = 0L,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Event(
    val id: String,
    val name: String = "",
    val date: String = "",
    val start: Int = 0,
    val end: Int = 0,
    val room: String? = null,
    val desc: String? = null,
    val topicId: String? = null,
    val cancelled: Boolean? = null,
    val short: String? = null,
    val dozent: String? = null,
    val icsUid: String? = null,
    val icsKey: String? = null,
    val icsCal: String? = null,
    val reminders: List<EventReminder>? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class EventReminder(
    val id: String,
    val before: Int? = null,
    val title: String? = null,
    val body: String? = null,
    val repeat: String? = null,
    val on: Boolean? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Module(
    val color: String? = null,
    val archived: Boolean? = null,
    val grade: Double? = null,
    val ects: Double? = null,
    val topics: List<Topic> = emptyList(),
    val notes: List<Note> = emptyList(),
    val links: List<Link>? = null,
    val kind: String? = null,
    val zu: String? = null,
    val notebookUrl: String? = null,
    val lernLog: Map<String, Int>? = null,
    val luecken: List<TopicGap>? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Topic(
    val id: String,
    val title: String = "",
    val stand: String? = null,
    val sicher: String? = null,
    val prio: String? = null,
    val aufschub: Int? = null,
    val nichtHeute: String? = null,
    val zuletzt: String? = null,
    val wdhIv: Int? = null,
    val nextReview: String? = null,
    val quote: TopicQuote? = null,
    val luecken: List<TopicGap>? = null,
    val kiNotiz: String? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class TopicQuote(
    val r: Int? = null,
    val g: Int? = null,
    val datum: String? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

/** Wissenslücke an einem Thema. */
data class TopicGap(
    val id: String,
    val text: String = "",
    val done: Boolean = false,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Note(
    val id: String,
    val date: String? = null,
    val done: String? = null,
    val todo: String? = null,
    val unklar: String? = null,
    val unklarList: List<NoteGap>? = null,
    val created: Long? = null,
    val topicId: String? = null,
    val checked: Boolean? = null,
    val checkedAt: String? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

/** Wissenslücke an einer Notiz (Eintrag in `unklarList`). */
data class NoteGap(
    val id: String,
    val text: String = "",
    val done: Boolean = false,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Link(
    val id: String,
    val title: String? = null,
    val url: String? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Todo(
    val id: String,
    val title: String = "",
    val type: String = "todo",
    val module: String? = null,
    val priority: String? = null,
    val date: String? = null,
    val endDate: String? = null,
    val time: String? = null,
    val duration: Int? = null,
    val done: Boolean = false,
    val doneAt: String? = null,
    val subs: List<Subtask>? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Subtask(
    val id: String,
    val title: String = "",
    val done: Boolean = false,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Card(
    val id: String,
    val title: String = "",
    val url: String? = null,
    val note: String? = null,
    val color: String? = null,
    val module: String? = null,
    val nextReview: String? = null,
    val wdhIv: Int? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class TrashItem(
    val id: String,
    val type: String = "",
    val data: JsonElement,
    val extra: JsonElement? = null,
    val deletedAt: Long = 0L,
    val extras: JsonObject = JsonObject(emptyMap()),
)

/**
 * Notenziel der Web-App (`settings.gradeGoal`): Ziel-Schnitt, Ziel-ECTS und erwartete Note
 * offener Module („Was wäre, wenn …“). Unbekannte Felder bleiben in `extras` erhalten.
 */
data class GradeGoal(
    val avg: Double = DEFAULT_AVG,
    val ects: Int = DEFAULT_ECTS,
    val scenario: Double = DEFAULT_SCENARIO,
    val extras: JsonObject = JsonObject(emptyMap()),
) {
    companion object {
        const val DEFAULT_AVG = 2.5
        const val DEFAULT_ECTS = 180
        const val DEFAULT_SCENARIO = 2.0
    }
}

data class Settings(
    val semester: String? = "WiSe 2026/27",
    val plan: PlanColors? = PlanColors(),
    val presets: List<Preset>? = emptyList(),
    val coachGoal: Int? = 3,
    val breaks: List<BreakEntry>? = null,
    val kinds: List<Kind>? = null,
    val kindGone: Map<String, String>? = null,
    val icsSync: JsonObject? = null,
    val planHead: String? = null,
    val planMarks: JsonElement? = null,
    val kiGelesen: JsonElement? = null,
    val notify: JsonObject? = null,
    val gradeGoal: GradeGoal? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class PlanColors(
    val todo: String? = "#60a5fa",
    val abgabe: String? = "#f59e0b",
    val klausur: String? = "#f43f5e",
    val done: String? = "#22c55e",
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Preset(
    val id: String? = null,
    val name: String? = null,
    val colors: JsonObject? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class BreakEntry(
    val id: String? = null,
    val name: String? = null,
    val from: String? = null,
    val to: String? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)

data class Kind(
    val id: String? = null,
    val label: String? = null,
    val extras: JsonObject = JsonObject(emptyMap()),
)
