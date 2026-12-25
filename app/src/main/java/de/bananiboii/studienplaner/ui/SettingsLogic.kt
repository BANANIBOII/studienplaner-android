package de.bananiboii.studienplaner.ui

import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.reminders.ReminderLogic

/**
 * Aufbau, Suche und Unterseiten der Einstellungen wie in der Web-App (`SETTINGS_LIST`, `NF_SUBS`):
 * jede Zeile hat Titel, Beschreibung, Farbe und Stichwörter; die Suche prüft Titel, Beschreibung
 * und Stichwörter. Die Unterseiten der Benachrichtigungen entsprechen `NF_SUBS`; Bereiche, die es
 * auf Android nicht gibt (Browser-Push, Mensa-Push, Vorschau, Verlauf, Vibration/Ton), fehlen.
 */
object SettingsLogic {
    const val SECTION_APPEARANCE = "darst"
    const val SECTION_SCHEDULE = "stunden"
    const val SECTION_SWITCH = "wechsel"
    const val SECTION_KINDS = "arten"
    const val SECTION_COACH = "coach"
    const val SECTION_REMINDERS = "benach"
    const val SECTION_NAVIGATION = "navi"
    const val SECTION_KI = "ki"
    const val SECTION_DEVICES = "geraete"
    const val SECTION_DIAGNOSE = "diagnose"
    const val SECTION_BACKUP = "daten"

    data class Section(
        val key: String,
        val title: String,
        val description: String,
        val colorArgb: Long,
        val keywords: String,
    )

    val SECTIONS = listOf(
        Section(
            SECTION_APPEARANCE,
            "Erscheinungsbild",
            "Hell/Dunkel, Designs, Schrift, Farben",
            0xFFEC4899,
            "design vorlage preset hell dunkel schrift scrollbalken farben kategorie akzent darstellung " +
                "erscheinungsbild system modus glas material 3 papier expressiv hintergrund karte text " +
                "rote linie uhrzeit tageszeit automatisch schriftart schriftgröße schriftgroesse inter serif rund",
        ),
        Section(
            SECTION_SCHEDULE,
            "Stundenplan",
            "Semester, Stundenplan-Datei, Kopfzeile, Höhe",
            0xFF0EA5E9,
            "stundenplan semester ics termine kopfzeile höhe zoom ferien feiertage vorlesungsfrei anzeige " +
                "kalender stundenhöhe kompakt normal vorlesungsfreie brüche breaks",
        ),
        Section(
            SECTION_SWITCH,
            "Semesterwechsel",
            "Altes Semester aufräumen, neues Semester anlegen",
            0xFFF97316,
            "semester wechsel neues semester archiv aufräumen alte termine fristen to-dos stichtag",
        ),
        Section(
            SECTION_KINDS,
            "Modul-Arten",
            "Vorlesung, Übung, Tutorium und eigene Arten",
            0xFF14B8A6,
            "art arten kategorie kategorien vorlesung übung tutorium praktikum seminar",
        ),
        Section(
            SECTION_COACH,
            "Lerncoach",
            "Tagesziel für Auffrischungen und Einträge",
            0xFF2DD4BF,
            "lerncoach tagesziel ziel auffrischung wiederholung serie streak",
        ),
        Section(
            SECTION_REMINDERS,
            "Benachrichtigungen",
            "Module, Mensa, Fristen, Ruhezeit, Tests",
            0xFFF59E0B,
            "benachrichtigung benachrichtigungen mensa fristen modul module ruhezeit test testnachrichten " +
                "vorwarnzeit push vorlauf lokale alarme feste eigene wiederholung briefing tagesbriefing uhrzeit",
        ),
        Section(
            SECTION_NAVIGATION,
            "Bedienung",
            "Startseite, Reiterleiste, Werkzeuge",
            0xFF8B5CF6,
            "bedienung startseite start reiterleiste reiter leiste navigation haken links rechts werkzeuge " +
                "rückgängig layout",
        ),
        Section(
            SECTION_KI,
            "KI-Assistent",
            "Gemini-Key für Mensa, Erinnerungen und mehr",
            0xFF6366F1,
            "ki ai gemini key schlüssel api assistent mensa erinnerung",
        ),
        Section(
            SECTION_DEVICES,
            "Angemeldete Geräte",
            "Wo du angemeldet bist, und einzelne Geräte abmelden",
            0xFF64748B,
            "geräte gerät angemeldet sitzung abmelden login anmeldung",
        ),
        Section(
            SECTION_DIAGNOSE,
            "Diagnose",
            "Abgleich, Konflikte, Speicher, App-Version",
            0xFF22C55E,
            "diagnose selbsttest prüfung prüfen fehler konflikt konflikte speicher version cache service " +
                "worker update updates abgleich offline online aktualisieren installation herunterladen apk",
        ),
        Section(
            SECTION_BACKUP,
            "Daten & Cloud",
            "Sicherung, Cloud-Sync, Papierkorb, Zurücksetzen",
            0xFF10B981,
            "backup sicherung export import papierkorb zurücksetzen cloud sync anmelden daten json kopie " +
                "vollständige wiederherstellen datei überschreiben passwort reset konto account email trash",
        ),
    )

    /** Unterseiten der Benachrichtigungen wie `NF_SUBS` der Web-App, soweit Android sie lokal kann. */
    data class NotifyPage(val key: String, val title: String, val description: String)

    const val NOTIFY_DEVICE = "push"
    const val NOTIFY_TEST = "test"
    const val NOTIFY_MODULES = "mod"
    const val NOTIFY_CUSTOM = "custom"
    const val NOTIFY_FRISTEN = "fristen"
    const val NOTIFY_BRIEFING = "briefing"
    const val NOTIFY_QUIET = "quiet"

    val NOTIFY_PAGES = listOf(
        NotifyPage(NOTIFY_DEVICE, "Gerät & Aktivierung", "Aktivieren, deaktivieren"),
        NotifyPage(NOTIFY_TEST, "Testnachrichten", "Beispiel für jede Art senden"),
        NotifyPage(NOTIFY_MODULES, "Modul-Erinnerungen", "Vorwarnzeit, Module ein- und ausschalten"),
        NotifyPage(NOTIFY_CUSTOM, "Eigene Erinnerungen", "Feste Uhrzeit oder vor einer Vorlesung"),
        NotifyPage(NOTIFY_FRISTEN, "Fristen am Morgen", "An/aus und Uhrzeit"),
        NotifyPage(NOTIFY_BRIEFING, "Tagesbriefing", "Termine, Aufgaben, Prüfung, Auffrischungen"),
        NotifyPage(NOTIFY_QUIET, "Ruhezeit", "Keine Nachrichten in dieser Zeit"),
    )

    /** Ohne geladene Daten (abgemeldet) bleiben nur die Geräte-Seiten der Benachrichtigungen. */
    fun notifyPages(hasNotifySettings: Boolean): List<NotifyPage> =
        if (hasNotifySettings) {
            NOTIFY_PAGES
        } else {
            NOTIFY_PAGES.filter { it.key == NOTIFY_DEVICE || it.key == NOTIFY_TEST }
        }

    fun notifyPageTitle(key: String?): String = NOTIFY_PAGES.firstOrNull { it.key == key }?.title.orEmpty()

    /** Leere Suche zeigt alles; sonst muss der Text in Titel, Beschreibung oder Stichwörtern vorkommen. */
    fun matches(query: String, sectionKey: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val section = SECTIONS.firstOrNull { it.key == sectionKey } ?: return false
        return "${section.title} ${section.description} ${section.keywords}".lowercase().contains(q)
    }

    /** Gruppen, die bei dieser Suche sichtbar bleiben (in der Reihenfolge der Einstellungen). */
    fun visibleSections(query: String): List<String> =
        SECTIONS.filter { matches(query, it.key) }.map { it.key }

    /**
     * Tag, für den das nächste Briefing vorbereitet wird (`nextBriefingAt` der Web-App):
     * heute, wenn die Uhrzeit noch kommt, sonst morgen.
     */
    fun nextBriefingDayIso(timeMinutes: Int, nowMinutes: Int, todayIso: String, tomorrowIso: String): String =
        if (timeMinutes > nowMinutes) todayIso else tomorrowIso

    /** Text der Briefing-Vorschau wie `briefingBody(nextBriefingAt())` der Web-App. */
    fun briefingPreview(data: UserData, timeMinutes: Int, nowMinutes: Int, todayIso: String, tomorrowIso: String): String {
        val day = nextBriefingDayIso(timeMinutes, nowMinutes, todayIso, tomorrowIso)
        return ReminderLogic.briefingBody(data, day)
    }
}
