package de.bananiboii.studienplaner.data

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {

    private val validSha = "1ad8719614c0892b1dcccf10cfb450979328038d91c0c0554aff35add6e038a5"

    @Test
    fun parseVersionJsonReadsFieldsAndIgnoresUnknownKeys() {
        val text = """
            {
              "versionCode": 12,
              "versionName": "1.0.0",
              "size": 1783151,
              "sha256": "$validSha",
              "futureField": true
            }
        """.trimIndent()

        val info = UpdateLogic.parseVersionJson(text)

        assertEquals(12, info?.versionCode)
        assertEquals("1.0.0", info?.versionName)
        assertEquals(1783151L, info?.size)
        assertEquals(validSha, info?.sha256)
    }

    @Test
    fun parseVersionJsonNormalizesShaAndFallsBackForMissingName() {
        val text = """
            {"versionCode": 13, "sha256": "${validSha.uppercase()}"}
        """.trimIndent()

        val info = UpdateLogic.parseVersionJson(text)

        assertEquals(13, info?.versionCode)
        assertEquals("Build 13", info?.versionName)
        assertEquals(0L, info?.size)
        assertEquals(validSha, info?.sha256)
    }

    @Test
    fun parseVersionJsonRejectsInvalidOrIncompleteData() {
        assertNull(UpdateLogic.parseVersionJson("kein json"))
        assertNull(UpdateLogic.parseVersionJson("{}"))
        assertNull(UpdateLogic.parseVersionJson("""{"versionCode": 12}"""))
        assertNull(UpdateLogic.parseVersionJson("""{"versionCode": 0, "sha256": "$validSha"}"""))
        assertNull(UpdateLogic.parseVersionJson("""{"versionCode": 12, "sha256": "abc"}"""))
        assertNull(UpdateLogic.parseVersionJson("""{"versionCode": 12, "sha256": "${validSha}0"}"""))
    }

    @Test
    fun updateIsAvailableOnlyForHigherVersionCode() {
        val info = UpdateInfo(versionCode = 12, versionName = "1.0.0", size = 100L, sha256 = validSha)

        assertTrue(UpdateLogic.isUpdateAvailable(11, info))
        assertFalse(UpdateLogic.isUpdateAvailable(12, info))
        assertFalse(UpdateLogic.isUpdateAvailable(13, info))
    }

    @Test
    fun automaticCheckIsDueAtMostOncePerDay() {
        val now = 1_000_000_000_000L
        val day = UpdateLogic.CHECK_INTERVAL_MS

        assertTrue(UpdateLogic.isCheckDue(null, now))
        assertTrue(UpdateLogic.isCheckDue(0L, now))
        assertTrue(UpdateLogic.isCheckDue(now - day, now))
        assertFalse(UpdateLogic.isCheckDue(now - day + 1L, now))
        assertFalse(UpdateLogic.isCheckDue(now, now))
        assertTrue(UpdateLogic.isCheckDue(now + 5_000L, now))
    }

    @Test
    fun sha256MatchesKnownVectorForBytesAndInputStream() {
        val expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(expected, UpdateLogic.sha256Hex("abc".toByteArray(Charsets.UTF_8)))
        assertEquals(expected, UpdateLogic.sha256Hex(ByteArrayInputStream("abc".toByteArray(Charsets.UTF_8))))
    }

    @Test
    fun checksumMatchesOnlyValidExpectedHash() {
        assertTrue(UpdateLogic.checksumMatches(validSha, validSha))
        assertTrue(UpdateLogic.checksumMatches("  ${validSha.uppercase()}  ", validSha))
        assertFalse(UpdateLogic.checksumMatches(validSha, "0".repeat(64)))
        assertFalse(UpdateLogic.checksumMatches("abc", "abc"))
        assertFalse(UpdateLogic.checksumMatches("", validSha))
    }

    @Test
    fun infoOrNullReturnsInfoForAllUpdatePhases() {
        val info = UpdateInfo(versionCode = 12, versionName = "1.0.0", size = 100L, sha256 = validSha)

        assertEquals(info, UpdatePhase.Available(info).infoOrNull())
        assertEquals(info, UpdatePhase.Downloading(info, 0.5f).infoOrNull())
        assertEquals(info, UpdatePhase.ReadyToInstall(info).infoOrNull())
        assertEquals(info, UpdatePhase.PermissionRequired(info).infoOrNull())
        assertEquals(info, UpdatePhase.UpToDate(info).infoOrNull())
        assertEquals(info, UpdatePhase.Failed(UpdateError.NO_NETWORK, info).infoOrNull())
        assertNull(UpdatePhase.Idle.infoOrNull())
        assertNull(UpdatePhase.Checking.infoOrNull())
        assertNull(UpdatePhase.Failed(UpdateError.NO_NETWORK).infoOrNull())
    }
}
