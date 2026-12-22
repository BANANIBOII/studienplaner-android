package de.bananiboii.studienplaner.data

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SettingsAccountApiTest {

    private class FakeHttp(private val handler: (Request, Int) -> Response) {
        val requests = mutableListOf<Request>()
        val bodies = mutableListOf<String>()
        private var count = 0
        val client: OkHttpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                requests += request
                val buffer = Buffer()
                request.body?.writeTo(buffer)
                bodies += buffer.readUtf8()
                count += 1
                handler(request, count)
            }
            .build()
    }

    private fun json(request: Request, code: Int, body: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("test")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    @Test
    fun parsersHandlePostgrestAndDevicesJson() {
        assertEquals(
            "2026-12-22T21:45:30.123456+00:00",
            UserSecretsJson.parseUpdatedAt("""[{"updated_at":"2026-12-22T21:45:30.123456+00:00"}]"""),
        )
        assertNull(UserSecretsJson.parseUpdatedAt("[]"))
        assertNull(UserSecretsJson.parseUpdatedAt("kaputt"))
        assertEquals("23505", UserSecretsJson.errorCode("""{"code":"23505","message":"duplicate"}"""))
        assertNull(UserSecretsJson.errorCode("[]"))

        val devices = DevicesJson.parseList(
            """{"geraete":[{"id":"d1","name":"Handy","aktuell":true,"aktiv":"2026-12-22T21:45:30Z","angelegt":"2026-12-01T10:00:00Z","push":true},{"id":"d2","name":"Tablet","aktuell":false,"aktiv":null,"angelegt":"2026-11-01T10:00:00Z"}]}""",
        )
        assertEquals(2, devices.size)
        assertEquals("Handy", devices[0].name)
        assertTrue(devices[0].aktuell)
        assertTrue(devices[0].push)
        assertEquals("Tablet", devices[1].name)
        assertFalse(devices[1].aktuell)
        assertFalse(devices[1].push)
        assertNull(devices[1].aktiv)
        assertTrue(DevicesJson.parseList("kaputt").isEmpty())
        assertTrue(DevicesJson.parseOk("""{"ok":true}"""))
        assertFalse(DevicesJson.parseOk("""{"ok":false}"""))
        assertEquals("kann hier nicht", DevicesJson.parseError("""{"ok":false,"fehler":"kann hier nicht"}"""))
    }

    @Test
    fun fetchUpdatedAtNeverSelectsKeyColumn() = runBlocking {
        val http = FakeHttp { req, _ -> json(req, 200, """[{"updated_at":"2026-12-22T21:45:30.123456+00:00"}]""") }
        val api = SupabaseUserSecretsApi("https://example.test/", "anon", http.client)
        val value = api.fetchUpdatedAt("token-1", "user-1")
        assertEquals("2026-12-22T21:45:30.123456+00:00", value)
        val req = http.requests.single()
        assertEquals("GET", req.method)
        assertEquals("anon", req.header("apikey"))
        assertEquals("Bearer token-1", req.header("Authorization"))
        assertEquals("/rest/v1/user_secrets", req.url.encodedPath)
        assertEquals("updated_at", req.url.queryParameter("select"))
        assertEquals("eq.user-1", req.url.queryParameter("user_id"))
        assertFalse(req.url.toString().contains("gemini_key"))
    }

    @Test
    fun saveKeyInsertsAndUpdatesOn23505() = runBlocking {
        val http = FakeHttp { req, count ->
            if (count == 1) {
                json(req, 409, """{"code":"23505","message":"duplicate key"}""")
            } else {
                json(req, 204, "")
            }
        }
        val api = SupabaseUserSecretsApi(
            baseUrl = "https://example.test",
            anonKey = "anon",
            client = http.client,
            clock = { 0L },
        )
        api.saveKey("token-1", "user-1", "AIza-secret")

        assertEquals(listOf("POST", "PATCH"), http.requests.map { it.method })
        val insert = http.requests[0]
        assertEquals("/rest/v1/user_secrets", insert.url.encodedPath)
        assertTrue(http.bodies[0].contains(""""user_id":"user-1""""))
        assertTrue(http.bodies[0].contains(""""gemini_key":"AIza-secret""""))
        assertTrue(http.bodies[0].contains(""""updated_at":"1970-01-01T00:00:00.000Z""""))
        val patch = http.requests[1]
        assertEquals("/rest/v1/user_secrets", patch.url.encodedPath)
        assertEquals("eq.user-1", patch.url.queryParameter("user_id"))
        assertTrue(http.bodies[1].contains(""""gemini_key":"AIza-secret""""))
        assertTrue(http.bodies[1].contains(""""updated_at":"1970-01-01T00:00:00.000Z""""))
        assertFalse(http.bodies[1].contains("user_id"))
    }

    @Test
    fun saveKeySuccessOnInsertSkipsPatchAndFailuresMapToAuthFailure() = runBlocking {
        val okHttp = FakeHttp { req, _ -> json(req, 201, "") }
        val api = SupabaseUserSecretsApi("https://example.test", "anon", okHttp.client)
        api.saveKey("token", "user", "key")
        assertEquals(listOf("POST"), okHttp.requests.map { it.method })

        val failHttp = FakeHttp { req, _ -> json(req, 500, """{"message":"boom"}""") }
        val failing = SupabaseUserSecretsApi("https://example.test", "anon", failHttp.client)
        try {
            failing.saveKey("token", "user", "key")
            fail("Fehler erwartet")
        } catch (e: AuthException) {
            assertEquals(AuthFailure.SERVER, e.failure)
        }

        val otherHttp = FakeHttp { req, _ -> json(req, 409, """{"code":"23514","message":"check"}""") }
        val other = SupabaseUserSecretsApi("https://example.test", "anon", otherHttp.client)
        try {
            other.saveKey("token", "user", "key")
            fail("Fehler erwartet")
        } catch (e: AuthException) {
            assertEquals(AuthFailure.UNKNOWN, e.failure)
        }
    }

    @Test
    fun deleteKeyCallsDeleteForUser() = runBlocking {
        val http = FakeHttp { req, _ -> json(req, 204, "") }
        val api = SupabaseUserSecretsApi("https://example.test", "anon", http.client)
        api.deleteKey("token-1", "user-1")
        val req = http.requests.single()
        assertEquals("DELETE", req.method)
        assertEquals("/rest/v1/user_secrets", req.url.encodedPath)
        assertEquals("eq.user-1", req.url.queryParameter("user_id"))
    }

    @Test
    fun devicesListAndSignOutMapLikeWeb() = runBlocking {
        val http = FakeHttp { req, count ->
            when (count) {
                1 -> json(req, 200, """{"geraete":[{"id":"d1","name":"Handy","aktuell":true,"push":true}]}""")
                2 -> json(req, 200, """{"ok":true}""")
                else -> json(req, 401, """{"fehler":"anmelden"}""")
            }
        }
        val api = SupabaseDevicesApi("https://example.test", "anon", http.client)
        val list = api.listDevices("token-1")
        assertEquals(listOf("d1"), list.map { it.id })
        assertEquals("GET", http.requests[0].method)
        assertEquals("/functions/v1/geraete", http.requests[0].url.encodedPath)
        assertEquals("Bearer token-1", http.requests[0].header("Authorization"))
        assertEquals("anon", http.requests[0].header("apikey"))

        api.signOutDevice("token-1", "d2")
        assertEquals("POST", http.requests[1].method)
        assertEquals("""{"id":"d2"}""", http.bodies[1])

        try {
            api.listDevices("token-1")
            fail("Fehler erwartet")
        } catch (e: DeviceApiException) {
            assertTrue(e.sessionExpired)
            assertEquals("anmelden", e.messageText)
        }

        val cannotHttp = FakeHttp { req, _ -> json(req, 400, """{"ok":false,"fehler":"eigenes Gerät kann hier nicht abgemeldet werden"}""") }
        val cannot = SupabaseDevicesApi("https://example.test", "anon", cannotHttp.client)
        try {
            cannot.signOutDevice("token", "d1")
            fail("Fehler erwartet")
        } catch (e: DeviceApiException) {
            assertFalse(e.sessionExpired)
            assertTrue(e.messageText.contains("kann hier nicht"))
        }
    }
}
