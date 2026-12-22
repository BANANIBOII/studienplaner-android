package de.bananiboii.studienplaner.ui

/**
 * Suche und Gruppen der Einstellungen wie in der Web-App (`SETTINGS_LIST`): jede Gruppe hat
 * Titel, Beschreibung und Stichwörter; die Suche prüft, ob der eingegebene Text darin vorkommt.
 */
object SettingsLogic {
    const val SECTION_ACCOUNT = "account"
    const val SECTION_APPEARANCE = "appearance"
    const val SECTION_SCHEDULE = "schedule"
    const val SECTION_SWITCH = "switch"
    const val SECTION_KINDS = "kinds"
    const val SECTION_NAVIGATION = "navigation"
    const val SECTION_COACH = "coach"
    const val SECTION_REMINDERS = "reminders"
    const val SECTION_BACKUP = "backup"
    const val SECTION_KI = "ki"
    const val SECTION_DEVICES = "devices"
    const val SECTION_DIAGNOSE = "diagnose"
    const val SECTION_UPDATES = "updates"

    data class Section(val key: String, val keywords: String)

    val SECTIONS = listOf(
        Section(
            SECTION_ACCOUNT,
            "konto account e-mail email angemeldet papierkorb trash abmelden anmelden daten gerät anbieter cloud",
        ),
        Section(
            SECTION_APPEARANCE,
            "darstellung erscheinungsbild design farbe farben hell dunkel system modus glas material 3 papier " +
                "expressiv vorlage vorlagen preset akzent hintergrund karte text rote linie uhrzeit " +
                "tageszeit automatisch schriftart schrift inter system serif rund",
        ),
        Section(
            SECTION_SCHEDULE,
            "stundenplan semester ics kalender kopfzeile stundenhöhe höhe zoom kompakt normal anzeige " +
                "ferien feiertage vorlesungsfrei vorlesungsfreie brüche breaks",
        ),
        Section(
            SECTION_SWITCH,
            "semester wechsel semesterwechsel neues semester archiv aufräumen alte termine to-dos stichtag",
        ),
        Section(
            SECTION_KINDS,
            "modul-arten modularten art arten kategorie kategorien vorlesung übung tutorium praktikum seminar",
        ),
        Section(
            SECTION_NAVIGATION,
            "bedienung startseite start reiterleiste reiter leiste navigation haken links rechts werkzeuge rückgängig layout",
        ),
        Section(
            SECTION_COACH,
            "lerncoach tagesziel ziel auffrischung wiederholung serie streak",
        ),
        Section(
            SECTION_REMINDERS,
            "erinnerungen erinnerung benachrichtigung benachrichtigungen module modul fristen morgens uhrzeit " +
                "vorlauf test lokale alarme ruhezeit briefing tagesbriefing feste eigene wiederholung",
        ),
        Section(
            SECTION_BACKUP,
            "sicherung daten backup export import json kopie vollständige wiederherstellen datei überschreiben " +
                "cloud sync anmelden passwort zurücksetzen reset",
        ),
        Section(
            SECTION_KI,
            "ki-assistent ki gemini key schlüssel api assistent",
        ),
        Section(
            SECTION_DEVICES,
            "angemeldete geräte gerät geraete sitzung abmelden",
        ),
        Section(
            SECTION_DIAGNOSE,
            "diagnose selbsttest prüfung prüfen fehler konflikt konflikte speicher cache abgleich offline online",
        ),
        Section(
            SECTION_UPDATES,
            "updates update version aktualisieren installation herunterladen apk",
        ),
    )

    /** Leere Suche zeigt alles; sonst muss der Text in den Stichwörtern der Gruppe vorkommen. */
    fun matches(query: String, sectionKey: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val section = SECTIONS.firstOrNull { it.key == sectionKey } ?: return false
        return section.keywords.lowercase().contains(q)
    }

    /** Gruppen, die bei dieser Suche sichtbar bleiben (in der Reihenfolge der Einstellungen). */
    fun visibleSections(query: String): List<String> =
        SECTIONS.filter { matches(query, it.key) }.map { it.key }
}
