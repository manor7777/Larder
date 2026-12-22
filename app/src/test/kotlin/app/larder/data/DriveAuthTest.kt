package app.larder.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.MessageDigest
import java.util.Base64

class DriveAuthTest {
    private val google = MockWebServer()
    private val held = HashMap<String, String>()
    private val vault = object : Vault { override fun get(name: String) = held[name]; override fun set(name: String, value: String?) { if (value == null) held.remove(name) else held[name] = value } }
    private var now = 1_000_000L
    private lateinit var auth: DriveAuth
    private val http = OkHttpClient()

    @Before fun up() { google.start(); auth = make(); auth.save(DriveKeys("id", "secret")) }
    @After fun down() = google.shutdown()
    private fun make() = google.url("/").let { DriveAuth(http, vault, "${it}auth", "${it}token", "${it}revoke", "") { now } }
    private fun reply(body: String, code: Int = 200) = google.enqueue(MockResponse().setResponseCode(code).setBody(body))
    private fun visit(url: String) = http.newCall(Request.Builder().url(url).build()).execute().use { it.code to it.body!!.string() }
    private fun fails(block: suspend () -> Unit) = runBlocking { try { block(); "" } catch (e: Exception) { Ops.explain(e) } }

    /** Plays the browser: sees Google's page address and sends back what [answer] makes of it. */
    private suspend fun signIn(answer: (String, String) -> Unit) = kotlinx.coroutines.coroutineScope {
        val url = kotlinx.coroutines.CompletableDeferred<String>()
        val job = async(Dispatchers.IO) { runCatching { auth.signIn { url.complete(it) } } }
        val u = url.await().toHttpUrl()
        kotlinx.coroutines.withContext(Dispatchers.IO) { answer(u.queryParameter("redirect_uri")!!, u.queryParameter("state")!!) }
        job.await().getOrThrow(); u
    }

    @Test fun signsInAndStaysSignedIn() = runBlocking {
        reply("""{"access_token":"a1","refresh_token":"r","expires_in":3600,"scope":"${DriveAuth.SCOPE}"}""")
        val u = signIn { back, state ->
            assertEquals(404, visit("$back/?code=stolen&state=wrong").first) // a stranger is turned away and we keep waiting
            assertEquals(404, visit("$back/favicon.ico").first)
            val (code, page) = visit("$back/?code=good&state=$state"); assertEquals(200, code); assertTrue("connected" in page)
        }
        val sent = google.takeRequest().body.readUtf8().split('&').associate { it.substringBefore('=') to it.substringAfter('=') }
        assertEquals("good", sent["code"])
        assertEquals(u.queryParameter("code_challenge"), Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(sent["code_verifier"]!!.toByteArray())))
        assertTrue(auth.signedIn); assertEquals("a1", auth.token())
        now += 3_600_000; reply("""{"access_token":"a2","expires_in":3600}"""); assertEquals("a2", auth.token()); assertEquals("a2", auth.token())
        reply("""{"access_token":"a3","expires_in":3600}"""); assertEquals("a3", auth.token(refused = "a2"))
        auth = make(); reply("""{"access_token":"a4","expires_in":3600}"""); assertEquals("a4", auth.token()) // after a restart
    }

    @Test fun sayingNo() {
        assertEquals("You didn't give Larder access", fails { signIn { back, state -> visit("$back/?error=access_denied&state=$state") } }); assertFalse(auth.signedIn)
    }

    @Test fun anUntickedBoxIsNoticed() {
        reply("""{"access_token":"a","refresh_token":"r","scope":"openid"}""")
        assertTrue("tick its box" in fails { signIn { back, state -> visit("$back/?code=x&state=$state") } }); assertFalse(auth.signedIn)
    }

    @Test fun wrongKeysAndWithdrawnAccess() {
        held["driveRefresh"] = "r"; reply("""{"error":"invalid_client"}""", 401)
        assertEquals("Google doesn't recognise that client ID and secret", fails { auth.token() }); assertTrue(auth.signedIn)
        reply("""{"error":"invalid_grant"}""", 400); assertEquals("Sign in to Google Drive again", fails { auth.token() })
        assertFalse(auth.signedIn); assertNotNull(auth.keys)
    }

    @Test fun givesUpWaiting() = assertEquals("Google didn't answer in time. Try again", fails { auth.signIn(wait = -1) { } })

    @Test fun readsGooglesFile() {
        assertEquals(DriveKeys("i", "s"), DriveKeys.fromFile(""" {"installed":{"client_id":"i","client_secret":"s"}} """))
        assertNull(DriveKeys.fromFile("123.apps.googleusercontent.com"))
        assertThrows(OpFailed::class.java) { DriveKeys.fromFile("""{"web":{}}""") }
        assertNull(DriveKeys.problem("12-ab.apps.googleusercontent.com ", "s")); assertNotNull(DriveKeys.problem("12", "s")); assertNotNull(DriveKeys.problem("1.apps.googleusercontent.com", ""))
    }

    @Test fun updates() {
        fun json(tag: String, url: String) = """{"tag_name":"$tag","assets":[{"name":"larder.apk","browser_download_url":"$url"}]}"""
        val good = "https://github.com/manor7777/Larder/releases/download/v0.1.12/larder.apk"
        assertEquals(Release(12, "0.1.12", good), Updates.parse(json("v0.1.12", good)))
        assertNull(Updates.parse(json("v0.1.12", "https://example.com/larder.apk"))); assertNull(Updates.parse(json("nightly", good))); assertNull(Updates.parse("{}"))
    }
}
