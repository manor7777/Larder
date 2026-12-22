package app.larder.data

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Against a stand-in server that replies the way Google's documentation says Drive does. */
class DriveApiTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer()
    private var refusals = 0
    private lateinit var api: DriveApi

    @Before fun up() { server.start(); api = DriveApi(OkHttpClient(), { if (it == null) "old" else { refusals++; "new" } }, server.url("/").toString()) }
    @After fun down() = server.shutdown()

    private fun reply(body: String, code: Int = 200) = server.enqueue(MockResponse().setResponseCode(code).setBody(body))
    private fun file(id: String, name: String, mime: String = "text/plain") = """{"id":"$id","name":"$name","mimeType":"$mime","size":"12","modifiedTime":"2026-12-01T10:00:00.000Z","parents":["p"]}"""
    private fun fails(block: suspend () -> Unit): String = runBlocking { try { block(); "" } catch (e: Exception) { Ops.explain(e) } }

    @Test fun listsEveryPage() = runBlocking {
        reply("""{"nextPageToken":"two","files":[${file("1", "a.txt")}]}"""); reply("""{"files":[${file("2", "Docs", DriveApi.FOLDER)}]}""")
        val items = api.list("root")
        assertEquals(listOf("a.txt", "Docs"), items.map { it.name }); assertTrue(items[1].isDir); assertEquals(12, items[0].size)
        assertEquals("'root' in parents and trashed = false", server.takeRequest().requestUrl!!.queryParameter("q"))
        assertEquals("two", server.takeRequest().requestUrl!!.queryParameter("pageToken"))
    }

    @Test fun sharedDrivesAndSharedWithMe() = runBlocking {
        reply("""{"nextPageToken":"n","drives":[{"id":"T1","name":"Team"}]}"""); reply("""{"drives":[{"id":"T2","name":"Sales"}]}""")
        val teams = api.list(DriveApi.TEAMS)
        assertEquals(listOf("Team" to "T1", "Sales" to "T2"), teams.map { it.name to it.drive!!.team }); assertTrue(teams.all { it.isDir })
        repeat(2) { assertEquals("/drive/v3/drives", server.takeRequest().requestUrl!!.encodedPath) }

        reply("""{"files":[{"id":"f","name":"Plans","mimeType":"${DriveApi.FOLDER}","driveId":"T1","parents":["T1"]}]}""")
        val inside = api.list("T1", "T1").single()
        val u = server.takeRequest().requestUrl!!
        assertEquals(listOf("drive", "T1", "true", "true"), listOf("corpora", "driveId", "includeItemsFromAllDrives", "supportsAllDrives").map(u::queryParameter))
        assertEquals("T1", inside.drive!!.team); assertTrue(inside.drive!!.shared) // so opening it stays in that drive

        reply("""{"files":[{"id":"s","name":"a.txt","mimeType":"text/plain","shared":true,"modifiedTime":"2026-01-01T00:00:00Z","sharedWithMeTime":"2026-12-01T00:00:00Z"}]}""")
        val given = api.list(DriveApi.SHARED).single()
        assertEquals("sharedWithMe = true and trashed = false", server.takeRequest().requestUrl!!.queryParameter("q")); assertTrue(given.added > given.modified)

        // Changes have to say they know about shared drives, or Google answers that the file doesn't exist.
        reply(file("s", "b.txt")); api.rename("s", "b.txt"); reply("{}"); api.trash("s"); reply("{}"); api.move(DriveRef("s", "text/plain", "T1", null), "root")
        reply(file("n", "New")); api.newFolder("T1", "New"); reply("data"); api.download(given, tmp.root)
        repeat(5) { assertEquals("true", server.takeRequest().requestUrl!!.queryParameter("supportsAllDrives")) }
    }

    @Test fun searchEscapesQuotes() = runBlocking {
        reply("""{"files":[]}"""); api.search("Norman's \\ list")
        assertEquals("name contains 'Norman\\'s \\\\ list' and trashed = false", server.takeRequest().requestUrl!!.queryParameter("q"))
    }

    @Test fun anExpiredTokenIsRenewedOnce() {
        reply("{}", 401); reply("""{"files":[]}"""); runBlocking { api.list("root") }
        assertEquals("Bearer old", server.takeRequest().getHeader("Authorization")); assertEquals("Bearer new", server.takeRequest().getHeader("Authorization"))
        reply("{}", 401); reply("{}", 401); assertEquals("Sign in to Google Drive again", fails { api.list("root") }); assertEquals(2, refusals)
    }

    @Test fun waitsWhenDriveIsBusy() = runBlocking {
        reply("""{"error":{"errors":[{"reason":"userRateLimitExceeded"}]}}""", 403); reply("""{"files":[]}"""); assertEquals(0, api.list("root").size)
    }

    @Test fun plainErrors() {
        reply("""{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}""", 403)
        assertEquals("Your Google Drive is full", fails { api.newFolder("root", "x") })
    }

    @Test fun uploads() = runBlocking {
        val f = tmp.newFile("a.txt").apply { writeText("hello drive") }
        server.enqueue(MockResponse().setHeader("Location", server.url("/session").toString())); reply(file("9", "a.txt"))
        var sent = 0L
        api.upload(f, "folder", { "text/plain" }) { sent += it }
        val start = server.takeRequest(); assertTrue(start.path!!.contains("uploadType=resumable")); assertTrue("\"parents\":[\"folder\"]" in start.body.readUtf8())
        val put = server.takeRequest(); assertEquals("PUT", put.method); assertEquals("hello drive", put.body.readUtf8()); assertEquals(11, sent)
    }

    @Test fun aFolderThatFailsHalfwayIsTidiedUp() {
        val d = tmp.newFolder("d"); File(d, "x.txt").writeText("x")
        reply(file("made", "d", DriveApi.FOLDER)); reply("{}", 403); reply(file("made", "d", DriveApi.FOLDER))
        assertEquals("Google Drive doesn't allow this", fails { api.upload(d, "root", { null }) })
        server.takeRequest(); server.takeRequest()
        val last = server.takeRequest(); assertEquals("PATCH", last.method); assertTrue(last.path!!.contains("/made")); assertTrue("trashed" in last.body.readUtf8())
    }

    @Test fun downloadsAndConverts() = runBlocking {
        reply("data"); val a = api.download(Item("drive:1", "a:b.txt", 4, 1000, drive = DriveRef("1", "text/plain", null, null)), tmp.root)
        assertEquals("a_b.txt", a.name); assertEquals("data", a.readText()); assertEquals("media", server.takeRequest().requestUrl!!.queryParameter("alt"))
        reply("docx"); val doc = api.download(Item("drive:2", "Plan", 0, 1000, drive = DriveRef("2", "application/vnd.google-apps.document", null, null)), tmp.root)
        assertEquals("Plan.docx", doc.name); assertTrue(server.takeRequest().path!!.contains("/export"))
    }

    @Test fun aBrokenDownloadLeavesNothing() {
        reply("{}", 404)
        assertEquals("It's no longer on Drive", fails { api.download(Item("drive:1", "a.txt", 4, 1, drive = DriveRef("1", "text/plain", null, null)), tmp.root) })
        assertEquals(0, tmp.root.list()!!.size)
    }

    @Test fun moves() = runBlocking {
        reply("{}"); api.move(DriveRef("1", "text/plain", "from", null), "to")
        val u = server.takeRequest().requestUrl!!; assertEquals("to", u.queryParameter("addParents")); assertEquals("from", u.queryParameter("removeParents"))
    }
}
