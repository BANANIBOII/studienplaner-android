package de.bananiboii.studienplaner.ui.modules

import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.TopicGap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleEditLogicTest {

    @Test
    fun paletteHelpersUseWebAppColorsAndKeepCustomColor() {
        assertEquals(8, ModuleEditLogic.PALETTE.size)
        assertEquals("#2dd4bf", ModuleEditLogic.PALETTE.first())
        assertEquals("#f87171", ModuleEditLogic.PALETTE.last())
        assertEquals(ModuleEditLogic.PALETTE, ModuleEditLogic.paletteFor(null))
        assertEquals(ModuleEditLogic.PALETTE, ModuleEditLogic.paletteFor("#2dd4bf"))
        val custom = ModuleEditLogic.paletteFor("#ABCDEF")
        assertEquals("#abcdef", custom.first())
        assertEquals(9, custom.size)

        assertEquals("#2dd4bf", ModuleEditLogic.initialColor(null))
        assertEquals("#abcdef", ModuleEditLogic.initialColor(Module(color = "#ABCDEF")))
        assertEquals("7,5", ModuleEditLogic.formatNumberForInput(7.5))
        assertEquals("5", ModuleEditLogic.formatNumberForInput(5.0))
        assertEquals("", ModuleEditLogic.formatNumberForInput(null))
        assertEquals("2,3", ModuleEditLogic.formatGradeForInput(2.3))
        assertEquals("2,0", ModuleEditLogic.formatGradeForInput(2.0))
        assertEquals("", ModuleEditLogic.formatGradeForInput(null))
        assertEquals("", ModuleEditLogic.formatGradeForInput(6.0))
    }

    @Test
    fun validateCreatesNewModuleAndOpenGrade() {
        val validation = ModuleEditLogic.validate(
            nameText = "  Mathe  ",
            color = "#2dd4bf",
            ectsText = "7,5",
            gradeOpen = true,
            gradeText = "2,0",
            archived = false,
            existingName = null,
            modules = emptyMap(),
        )

        assertFalse(validation.errors.hasErrors)
        val draft = validation.draft!!
        assertEquals("Mathe", draft.name)
        assertEquals("#2dd4bf", draft.color)
        assertEquals(7.5, draft.ects!!, 0.0001)
        assertNull(draft.grade)
        assertFalse(draft.archived)

        val module = ModuleEditLogic.buildModule(null, draft)
        assertEquals("#2dd4bf", module.color)
        assertEquals(7.5, module.ects!!, 0.0001)
        assertNull(module.grade)
        assertEquals(false, module.archived)
        assertTrue(module.topics.isEmpty())
        assertTrue(module.notes.isEmpty())
        assertNull(module.links)
        assertNull(module.luecken)
    }

    @Test
    fun validateReportsEmptyAndTakenNamesInvalidValues() {
        val modules = mapOf("Mathe" to Module(grade = 2.0))
        val empty = ModuleEditLogic.validate(
            nameText = "   ",
            color = "#2dd4bf",
            ectsText = "5",
            gradeOpen = true,
            gradeText = "",
            archived = false,
            existingName = null,
            modules = modules,
        )
        assertTrue(empty.errors.nameEmpty)
        assertFalse(empty.errors.nameTaken)
        assertNull(empty.draft)

        val taken = ModuleEditLogic.validate(
            nameText = "Mathe",
            color = "#2dd4bf",
            ectsText = "61",
            gradeOpen = false,
            gradeText = "6,0",
            archived = false,
            existingName = null,
            modules = modules,
        )
        assertTrue(taken.errors.nameTaken)
        assertTrue(taken.errors.ects)
        assertTrue(taken.errors.grade)
        assertNull(taken.draft)

        val sameName = ModuleEditLogic.validate(
            nameText = "Mathe",
            color = "#f59e0b",
            ectsText = "",
            gradeOpen = false,
            gradeText = "1,7",
            archived = true,
            existingName = "Mathe",
            modules = modules,
        )
        assertFalse(sameName.errors.hasErrors)
        val draft = sameName.draft!!
        assertNull(draft.ects)
        assertEquals(1.7, draft.grade!!, 0.0001)
        assertTrue(draft.archived)
        assertFalse(
            ModuleEditLogic.validate(
                nameText = "Physik",
                color = "#f59e0b",
                ectsText = "5",
                gradeOpen = false,
                gradeText = "1,0",
                archived = false,
                existingName = "Mathe",
                modules = modules,
            ).errors.hasErrors,
        )
    }

    @Test
    fun buildModuleKeepsContentAndExtras() {
        val existing = Module(
            color = "#2dd4bf",
            grade = null,
            ects = 5.0,
            archived = false,
            topics = listOf(Topic(id = "t1", title = "Thema", stand = "fertig")),
            notes = listOf(Note(id = "n1", done = "Text")),
            links = listOf(Link(id = "l1", title = "Skript", url = "https://example.com")),
            luecken = listOf(TopicGap(id = "g1", text = "Lücke")),
            extras = JsonObject(mapOf("keep" to JsonPrimitive("ja"))),
        )
        val draft = ModuleDraft(
            name = "Analysis",
            color = "#a78bfa",
            ects = 9.0,
            grade = 1.3,
            archived = true,
        )

        val result = ModuleEditLogic.buildModule(existing, draft)

        assertEquals("#a78bfa", result.color)
        assertEquals(9.0, result.ects!!, 0.0001)
        assertEquals(1.3, result.grade!!, 0.0001)
        assertEquals(true, result.archived)
        assertEquals(listOf("t1"), result.topics.map { it.id })
        assertEquals(listOf("n1"), result.notes.map { it.id })
        assertEquals(listOf("l1"), result.links?.map { it.id })
        assertEquals(listOf("g1"), result.luecken?.map { it.id })
        assertEquals("ja", (result.extras["keep"] as JsonPrimitive).content)
    }

    @Test
    fun linkValidationAndOpenableUrl() {
        val valid = ModuleEditLogic.validateLink("  Skript  ", " https://example.com/skript ")
        assertFalse(valid.errors.hasErrors)
        assertEquals("Skript", valid.draft!!.title)
        assertEquals("https://example.com/skript", valid.draft!!.url)

        val badUrl = ModuleEditLogic.validateLink("Skript", "example.com")
        assertFalse(badUrl.errors.title)
        assertTrue(badUrl.errors.url)
        assertNull(badUrl.draft)

        val emptyTitle = ModuleEditLogic.validateLink("   ", "http://example.com")
        assertTrue(emptyTitle.errors.title)
        assertFalse(emptyTitle.errors.url)
        assertNull(emptyTitle.draft)

        val existing = Link(
            id = "l1",
            title = "Alt",
            url = "https://alt.example",
            extras = JsonObject(mapOf("keep" to JsonPrimitive("ja"))),
        )
        val edited = ModuleEditLogic.buildLink(existing, valid.draft!!)
        assertEquals("l1", edited.id)
        assertEquals("Skript", edited.title)
        assertEquals("https://example.com/skript", edited.url)
        assertEquals("ja", (edited.extras["keep"] as JsonPrimitive).content)

        val created = ModuleEditLogic.buildLink(null, valid.draft!!)
        assertTrue(created.id.startsWith("link-"))
        assertEquals("Skript", created.title)
        assertSame(created, created)

        assertEquals("https://example.com", ModuleEditLogic.openableUrl("example.com"))
        assertEquals("http://example.com", ModuleEditLogic.openableUrl("http://example.com"))
        assertEquals("HTTPS://example.com", ModuleEditLogic.openableUrl("HTTPS://example.com"))
        assertNull(ModuleEditLogic.openableUrl("   "))
        assertNull(ModuleEditLogic.openableUrl(null))
    }

    @Test
    fun goalValidationAcceptsCommaRoundsAndRejectsOutOfRange() {
        val ok = ModuleEditLogic.validateGoal("2,56", "150,4")
        assertFalse(ok.errors.hasErrors)
        assertEquals(2.6, ok.avg!!, 0.0001)
        assertEquals(150, ok.ects)

        val whole = ModuleEditLogic.validateGoal(" 3 ", "180")
        assertFalse(whole.errors.hasErrors)
        assertEquals(3.0, whole.avg!!, 0.0001)
        assertEquals(180, whole.ects)

        val bad = ModuleEditLogic.validateGoal("0,5", "401")
        assertTrue(bad.errors.avg)
        assertTrue(bad.errors.ects)
        assertNull(bad.avg)
        assertNull(bad.ects)

        val empty = ModuleEditLogic.validateGoal("", "abc")
        assertTrue(empty.errors.hasErrors)
        assertNull(empty.avg)
        assertNull(empty.ects)
    }
}
