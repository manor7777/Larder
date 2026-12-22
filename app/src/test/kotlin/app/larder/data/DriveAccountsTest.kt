package app.larder.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** A stand-in Google where the sign-in code is the person's name, and their tokens carry it. */
class DriveAccountsTest {
    private val google = MockWebServer()
    private val held = HashMap<String, String>()
    private val vault = object : Vault { override fun get(name: String) = held[name]; override fun set(name: String, value: String?) { if (value == null) held.remove(name) else held[name] = value } }
    private val http = OkHttpClient()
    private val gone = mutableSetOf<String>()
    private var driveOff = false
    private lateinit var accounts: DriveAccounts

    @Before fun up() {
        google.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val form = request.body.readUtf8().split('&').associate { it.substringBefore('=') to it.substringAfter('=') }
                val who = form["code"] ?: form["refresh_token"]?.substringAfter("r-") ?: request.getHeader("Authorization").orEmpty().substringAfter("a-")
                return when (request.requestUrl!!.encodedPath) {
                    "/token" -> if (who in gone) MockResponse().setResponseCode(400).setBody("""{"error":"invalid_grant"}""")
                        else MockResponse().setBody("""{"access_token":"a-$who","refresh_token":"r-$who","expires_in":3600,"scope":"${DriveAuth.SCOPE}"}""")
                    "/drive/v3/about" -> if (driveOff) MockResponse().setResponseCode(404) else MockResponse().setBody("""{"user":{"emailAddress":"$who@example.com"},"storageQuota":{"usage":"5","limit":"10"}}""")
                    "/drive/v3/files" -> MockResponse().setBody("""{"files":[{"id":"1","name":"$who.txt","mimeType":"text/plain"}]}""")
                    else -> MockResponse()
                }
            }
        }
        google.start(); accounts = make(); accounts.save(DriveKeys("id", "secret"))
    }
    @After fun down() = google.shutdown()

    private fun make() = google.url("/").let { u ->
        DriveAccounts(vault, { DriveAuth(http, vault, "${u}auth", "${u}token", "${u}revoke", it) }, { id, a -> DriveApi(http, { a.token(it) }, "$u", id) })
    }
    private fun add(who: String): String = runBlocking {
        val url = CompletableDeferred<String>()
        val id = async(Dispatchers.IO) { runCatching { accounts.signIn { url.complete(it) } } }
        val u = url.await().toHttpUrl()
        withContext(Dispatchers.IO) { http.newCall(Request.Builder().url("${u.queryParameter("redirect_uri")}/?code=$who&state=${u.queryParameter("state")}").build()).execute().close() }
        id.await().getOrThrow()
    }
    private fun emails() = accounts.list().map { it.email }

    @Test fun eachAccountSeesItsOwnDrive() = runBlocking {
        val home = add("home"); val work = add("work")
        accounts = make() // after a restart
        assertEquals(listOf("home@example.com", "work@example.com"), emails())
        val a = accounts.api(home).list("root").single(); val b = accounts.api(work).list("root").single()
        assertEquals("home.txt" to "work.txt", a.name to b.name)
        assertEquals(home to work, a.drive!!.account to b.drive!!.account)
        assertNotEquals(a.path, b.path) // the same shared file in both is still two things to choose
    }

    @Test fun theAccountFromBeforeIsKept() {
        held["driveRefresh"] = "r-home" // as 0.1.7 left it
        accounts = make()
        assertEquals(1, accounts.list().size); assertTrue(accounts.list()[0].on)
        add("work"); assertEquals(listOf("home@example.com", "work@example.com"), emails())
        add("home"); assertEquals(2, accounts.list().size)
    }

    @Test fun signingInAgainRenewsTheSameAccount() {
        val id = add("home"); add("work")
        gone += "home"; accounts = make()
        assertThrows(OpFailed::class.java) { runBlocking { accounts.space(id) } }
        assertEquals(listOf(false, true), accounts.list().map { it.on }) // still listed, and the other is untouched
        gone.clear(); assertEquals(id, add("home"))
        assertEquals(listOf(true, true), accounts.list().map { it.on }); assertEquals("home@example.com", runBlocking { accounts.space(id) }.email)
    }

    @Test fun removingOneLeavesTheRest() {
        val home = add("home"); add("work")
        accounts.remove(home)
        assertEquals(listOf("work@example.com"), emails()); assertNotNull(accounts.keys)
        assertThrows(OpFailed::class.java) { runBlocking { accounts.api(home).list("root") } }
        assertNotEquals(home, add("home"))
        accounts.forget(); assertEquals(emptyList<DriveAccount>(), accounts.list()); assertNull(accounts.keys)
        assertEquals(setOf("driveAccounts"), held.keys) // no sign-in is left behind
    }

    @Test fun aFailedSignInLeavesNothing() {
        add("home"); val before = held.toMap(); driveOff = true
        assertThrows(OpFailed::class.java) { add("work") }; assertEquals(before, held.toMap())
    }
}
