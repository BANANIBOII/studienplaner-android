package de.bananiboii.studienplaner.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLogicTest {

    private val all = listOf(
        "darst", "stunden", "wechsel", "arten", "coach", "benach", "navi", "ki", "geraete", "diagnose", "daten",
    )

    @Test
    fun emptyQueryShowsAllSectionsInWebOrder() {
        assertEquals(all, SettingsLogic.visibleSections(""))
        assertEquals(all, SettingsLogic.visibleSections("   "))
        assertEquals(all, SettingsLogic.SECTIONS.map { it.key })
        assertTrue(SettingsLogic.matches("", SettingsLogic.SECTION_BACKUP))
    }

    @Test
    fun sectionsCarryWebTextsColorsAndKeywords() {
        val darst = SettingsLogic.SECTIONS.first { it.key == SettingsLogic.SECTION_APPEARANCE }
        assertEquals("Erscheinungsbild", darst.title)
        assertEquals("Hell/Dunkel, Designs, Schrift, Farben", darst.description)
        assertEquals(0xFFEC4899, darst.colorArgb)
        val benach = SettingsLogic.SECTIONS.first { it.key == SettingsLogic.SECTION_REMINDERS }
        assertEquals("Benachrichtigungen", benach.title)
        assertEquals("Module, Mensa, Fristen, Ruhezeit, Tests", benach.description)
        assertEquals(0xFFF59E0B, benach.colorArgb)
        val daten = SettingsLogic.SECTIONS.first { it.key == SettingsLogic.SECTION_BACKUP }
        assertEquals("Daten & Cloud", daten.title)
        assertEquals("Sicherung, Cloud-Sync, Papierkorb, Zurücksetzen", daten.description)
        assertEquals(0xFF10B981, daten.colorArgb)
    }

    @Test
    fun searchFindsSectionsByTitleDescriptionAndKeywordsLikeWeb() {
        assertEquals(listOf("darst"), SettingsLogic.visibleSections("farbe"))
        assertEquals(listOf("darst"), SettingsLogic.visibleSections("Expressiv"))
        assertEquals(listOf("darst"), SettingsLogic.visibleSections("design"))
        assertEquals(listOf("darst"), SettingsLogic.visibleSections("hell"))
        assertEquals(listOf("darst"), SettingsLogic.visibleSections("Schriftart"))
        assertEquals(listOf("coach"), SettingsLogic.visibleSections("lerncoach"))
        assertEquals(listOf("coach"), SettingsLogic.visibleSections("Tagesziel"))
        assertEquals(listOf("coach"), SettingsLogic.visibleSections("Ziel"))
        assertEquals(listOf("coach"), SettingsLogic.visibleSections("streak"))
        assertEquals(listOf("ki"), SettingsLogic.visibleSections("Erinnerung"))
        assertEquals(listOf("benach"), SettingsLogic.visibleSections("Benachrichtigung"))
        assertEquals(listOf("benach"), SettingsLogic.visibleSections("Ruhezeit"))
        assertEquals(listOf("benach"), SettingsLogic.visibleSections("Briefing"))
        assertEquals(listOf("wechsel", "benach"), SettingsLogic.visibleSections("fristen"))
        assertEquals(listOf("daten"), SettingsLogic.visibleSections("Papierkorb"))
        assertEquals(listOf("daten"), SettingsLogic.visibleSections("konto"))
        assertEquals(listOf("daten"), SettingsLogic.visibleSections("Backup"))
        assertEquals(listOf("daten"), SettingsLogic.visibleSections("export"))
        assertEquals(listOf("daten"), SettingsLogic.visibleSections("Sicherung"))
        assertEquals(listOf("daten"), SettingsLogic.visibleSections("  BACKUP "))
        assertEquals(listOf("daten"), SettingsLogic.visibleSections("cloud"))
        assertEquals(listOf("daten"), SettingsLogic.visibleSections("zurücksetzen"))
        assertEquals(listOf("diagnose"), SettingsLogic.visibleSections("update"))
        assertEquals(listOf("diagnose"), SettingsLogic.visibleSections("Diagnose"))
        assertEquals(listOf("diagnose"), SettingsLogic.visibleSections("Konflikte"))
        assertEquals(listOf("diagnose"), SettingsLogic.visibleSections("Prüfung"))
        assertEquals(listOf("stunden"), SettingsLogic.visibleSections("Kopfzeile"))
        assertEquals(listOf("stunden"), SettingsLogic.visibleSections("ics"))
        assertEquals(listOf("stunden"), SettingsLogic.visibleSections("Ferien"))
        assertEquals(listOf("stunden"), SettingsLogic.visibleSections("kalender"))
        assertEquals(listOf("wechsel"), SettingsLogic.visibleSections("Stichtag"))
        assertEquals(listOf("arten"), SettingsLogic.visibleSections("Modul-Arten"))
        assertEquals(listOf("navi"), SettingsLogic.visibleSections("Startseite"))
        assertEquals(listOf("navi"), SettingsLogic.visibleSections("Werkzeuge"))
        assertEquals(listOf("ki"), SettingsLogic.visibleSections("Gemini"))
        assertEquals(listOf("geraete"), SettingsLogic.visibleSections("Geräte"))
        assertEquals(listOf("geraete"), SettingsLogic.visibleSections("abmelden"))
        assertEquals(listOf("benach", "ki"), SettingsLogic.visibleSections("Mensa"))
    }

    @Test
    fun unknownQueryFindsNothing() {
        assertTrue(SettingsLogic.visibleSections("xyz123").isEmpty())
        assertFalse(SettingsLogic.matches("xyz123", SettingsLogic.SECTION_APPEARANCE))
        assertFalse(SettingsLogic.matches("farbe", "unbekannt"))
    }

    @Test
    fun notifyPagesFollowWebOrderAndSkipCloudOnlyPages() {
        assertEquals(
            listOf("push", "test", "mod", "custom", "fristen", "briefing", "quiet"),
            SettingsLogic.NOTIFY_PAGES.map { it.key },
        )
        assertEquals("Gerät & Aktivierung", SettingsLogic.NOTIFY_PAGES.first().title)
        assertEquals(SettingsLogic.NOTIFY_PAGES, SettingsLogic.notifyPages(true))
        assertEquals(listOf("push", "test"), SettingsLogic.notifyPages(false).map { it.key })
        assertEquals("Tagesbriefing", SettingsLogic.notifyPageTitle(SettingsLogic.NOTIFY_BRIEFING))
        assertEquals("", SettingsLogic.notifyPageTitle("mensa"))
        assertEquals("", SettingsLogic.notifyPageTitle(null))
    }

    @Test
    fun nextBriefingDayPrefersTodayWhenTimeIsStillAhead() {
        assertEquals(
            "2026-12-25",
            SettingsLogic.nextBriefingDayIso(timeMinutes = 8 * 60, nowMinutes = 7 * 60, todayIso = "2026-12-25", tomorrowIso = "2026-12-26"),
        )
        assertEquals(
            "2026-12-26",
            SettingsLogic.nextBriefingDayIso(timeMinutes = 8 * 60, nowMinutes = 8 * 60, todayIso = "2026-12-25", tomorrowIso = "2026-12-26"),
        )
        assertEquals(
            "2026-12-26",
            SettingsLogic.nextBriefingDayIso(timeMinutes = 8 * 60, nowMinutes = 9 * 60, todayIso = "2026-12-25", tomorrowIso = "2026-12-26"),
        )
    }
}
