package de.bananiboii.studienplaner.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLogicTest {

    private val all = listOf("account", "appearance", "coach", "reminders", "backup", "updates")

    @Test
    fun emptyQueryShowsAllSections() {
        assertEquals(all, SettingsLogic.visibleSections(""))
        assertEquals(all, SettingsLogic.visibleSections("   "))
        assertTrue(SettingsLogic.matches("", SettingsLogic.SECTION_BACKUP))
    }

    @Test
    fun searchFindsSectionsByTitleAndKeywordsLikeWeb() {
        assertEquals(listOf("appearance"), SettingsLogic.visibleSections("farbe"))
        assertEquals(listOf("appearance"), SettingsLogic.visibleSections("Expressiv"))
        assertEquals(listOf("appearance"), SettingsLogic.visibleSections("design"))
        assertEquals(listOf("appearance"), SettingsLogic.visibleSections("hell"))
        assertEquals(listOf("coach"), SettingsLogic.visibleSections("lerncoach"))
        assertEquals(listOf("coach"), SettingsLogic.visibleSections("Tagesziel"))
        assertEquals(listOf("coach"), SettingsLogic.visibleSections("Ziel"))
        assertEquals(listOf("coach"), SettingsLogic.visibleSections("streak"))
        assertEquals(listOf("reminders"), SettingsLogic.visibleSections("Erinnerung"))
        assertEquals(listOf("reminders"), SettingsLogic.visibleSections("fristen"))
        assertEquals(listOf("account"), SettingsLogic.visibleSections("Papierkorb"))
        assertEquals(listOf("account"), SettingsLogic.visibleSections("konto"))
        assertEquals(listOf("backup"), SettingsLogic.visibleSections("Backup"))
        assertEquals(listOf("backup"), SettingsLogic.visibleSections("export"))
        assertEquals(listOf("backup"), SettingsLogic.visibleSections("Sicherung"))
        assertEquals(listOf("updates"), SettingsLogic.visibleSections("update"))
        assertEquals(listOf("backup"), SettingsLogic.visibleSections("  BACKUP "))
    }

    @Test
    fun unknownQueryFindsNothing() {
        assertTrue(SettingsLogic.visibleSections("xyz123").isEmpty())
        assertFalse(SettingsLogic.matches("xyz123", SettingsLogic.SECTION_APPEARANCE))
        assertFalse(SettingsLogic.matches("farbe", "unbekannt"))
    }
}
