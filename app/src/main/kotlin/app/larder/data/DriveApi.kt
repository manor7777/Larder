package app.larder.data

import kotlinx.coroutines.delay
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.Instant

data class DriveSpace(val email: String, val used: Long, val total: Long?)

/** Google Drive's web API. [token] gives an access token; asked with the token that was just refused, it gives a new one. Blocking calls: use off the main thread. */
class DriveApi(private val http: OkHttpClient, private val token: suspend (refused: String?) -> String, base: String = "https://www.googleapis.com/", private val account: String = "") {
    private val files = "${base}drive/v3/files".toHttpUrl()
    private val about = "${base}drive/v3/about".toHttpUrl()
    private val teams = "${base}drive/v3/drives".toHttpUrl()
    private val uploads = "${base}upload/drive/v3/files".toHttpUrl()
    private val json = "application/json; charset=utf-8".toMediaType()

    private suspend fun call(retry: Boolean = true, build: Request.Builder.() -> Unit): Response {
        var t = token(null)
        var renewed = false
        var tries = 0
        while (true) {
            val r = http.newCall(Request.Builder().apply(build).header("Authorization", "Bearer $t").build()).execute()
            if (r.isSuccessful) return r
            val body = r.use { it.body?.string().orEmpty() }
            if (r.code == 401 && !renewed) { renewed = true; t = token(t); continue }
            val reason = runCatching { JSONObject(body).getJSONObject("error").getJSONArray("errors").getJSONObject(0).getString("reason") }.getOrDefault("")
            val busy = r.code == 429 || r.code >= 500 || reason.endsWith("ateLimitExceeded")
            if (busy && retry && tries < 4) { delay(500L shl tries++); continue }
            throw OpFailed(when {
                r.code == 401 -> "Sign in to Google Drive again"
                reason == "storageQuotaExceeded" -> "Your Google Drive is full"
                reason == "accessNotConfigured" || reason == "SERVICE_DISABLED" -> "The Drive API isn't switched on in your Google Cloud project"
                reason == "exportSizeLimitExceeded" -> "Google won't convert a document this big"
                r.code == 404 -> "It's no longer on Drive"
                r.code == 403 -> "Google Drive doesn't allow this"
                busy -> "Google Drive is busy. Try again shortly"
                else -> "Google Drive said no (error ${r.code})"
            })
        }
    }

    private suspend fun ask(url: HttpUrl, method: String = "GET", body: JSONObject? = null, retry: Boolean = true): JSONObject =
        call(retry) { url(url).method(method, body?.toString()?.toRequestBody(json) ?: if (method == "GET") null else ByteArray(0).toRequestBody()) }
            .use { JSONObject(it.body!!.string()) }

    private fun item(o: JSONObject): Item {
        val mime = o.getString("mimeType")
        val at = runCatching { Instant.parse(o.getString("modifiedTime")).epochSecond }.getOrDefault(0)
        val team = o.optString("driveId").ifEmpty { null }
        return Item(
            "drive:$account:${o.getString("id")}", o.getString("name"), o.optString("size").toLongOrNull() ?: 0, at, mime == FOLDER,
            drive = DriveRef(o.getString("id"), mime, o.optJSONArray("parents")?.optString(0), o.optString("webViewLink").ifEmpty { null }, account, team, team != null || o.optBoolean("shared")),
            added = runCatching { Instant.parse(o.getString("sharedWithMeTime")).epochSecond }.getOrDefault(at),
        )
    }

    /** Looks in [corpora]: "user" (My Drive and what's shared with you), "allDrives", or "drive" with the [team] it means. */
    private suspend fun query(q: String, max: Int = Int.MAX_VALUE, corpora: String = "user", team: String? = null): List<Item> {
        val out = ArrayList<Item>()
        var page: String? = null
        do {
            val u = files.newBuilder().addQueryParameter("q", q).addQueryParameter("pageSize", "1000").addQueryParameter("fields", "nextPageToken,files($FIELDS)")
                .addQueryParameter("corpora", corpora).addQueryParameter("includeItemsFromAllDrives", "true").all()
            team?.let { u.addQueryParameter("driveId", it) }
            page?.let { u.addQueryParameter("pageToken", it) }
            val o = ask(u.build())
            val a: JSONArray = o.getJSONArray("files")
            for (i in 0 until a.length()) out += item(a.getJSONObject(i))
            page = o.optString("nextPageToken").ifEmpty { null }
        } while (page != null && out.size < max)
        return out
    }

    private fun quote(s: String) = "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'"

    /** What's in a folder. [team] is the shared drive it belongs to, if any. */
    suspend fun list(folder: String, team: String? = null): List<Item> = when (folder) {
        SHARED -> query("sharedWithMe = true and trashed = false")
        TEAMS -> teams()
        else -> query("${quote(folder)} in parents and trashed = false", corpora = if (team != null) "drive" else "user", team = team)
    }
    suspend fun search(text: String) = query("name contains ${quote(text)} and trashed = false", 500, "allDrives")

    /** The shared drives this account belongs to, as folders. */
    suspend fun teams(): List<Item> {
        val out = ArrayList<Item>()
        var page: String? = null
        do {
            val u = teams.newBuilder().addQueryParameter("pageSize", "100").addQueryParameter("fields", "nextPageToken,drives(id,name)")
            page?.let { u.addQueryParameter("pageToken", it) }
            val o = ask(u.build())
            val a = o.getJSONArray("drives")
            for (i in 0 until a.length()) a.getJSONObject(i).let { val id = it.getString("id"); out += Item("drive:$account:$id", it.getString("name"), 0, 0, true, drive = DriveRef(id, FOLDER, null, null, account, id, true)) }
            page = o.optString("nextPageToken").ifEmpty { null }
        } while (page != null)
        return out
    }

    suspend fun space(): DriveSpace {
        val o = ask(about.newBuilder().addQueryParameter("fields", "user(emailAddress),storageQuota(limit,usage)").build())
        val q = o.getJSONObject("storageQuota")
        return DriveSpace(o.getJSONObject("user").optString("emailAddress"), q.optString("usage").toLongOrNull() ?: 0, q.optString("limit").toLongOrNull())
    }

    /** Without this, Google pretends that anything in a shared drive doesn't exist. */
    private fun HttpUrl.Builder.all() = addQueryParameter("supportsAllDrives", "true")
    private fun one(id: String) = files.newBuilder().addPathSegment(id).all()
    private fun HttpUrl.Builder.fields() = addQueryParameter("fields", FIELDS)

    suspend fun newFolder(parent: String, name: String): Item =
        item(ask(files.newBuilder().all().fields().build(), "POST", JSONObject().put("name", name).put("mimeType", FOLDER).put("parents", JSONArray().put(parent)), retry = false))

    suspend fun rename(id: String, name: String): Item = item(ask(one(id).fields().build(), "PATCH", JSONObject().put("name", name)))

    /** To Drive's own bin, where Google keeps it for 30 days. */
    suspend fun trash(id: String) { ask(one(id).build(), "PATCH", JSONObject().put("trashed", true)) }

    suspend fun move(ref: DriveRef, to: String) {
        if (ref.parent == to) throw OpFailed("It's already in this folder")
        val u = one(ref.id).addQueryParameter("addParents", to)
        ref.parent?.let { u.addQueryParameter("removeParents", it) }
        ask(u.build(), "PATCH", JSONObject())
    }

    suspend fun copy(item: Item, to: String) {
        if (!item.isDir) { ask(one(item.drive!!.id).addPathSegment("copy").build(), "POST", JSONObject().put("name", item.name).put("parents", JSONArray().put(to)), retry = false); return }
        val inside = list(item.drive!!.id, item.drive.team) // read first, or copying a folder into itself would never end
        val made = newFolder(to, item.name)
        inside.forEach { copy(it, made.drive!!.id) }
    }

    /** Uploads a file or a whole folder. What was made is binned again if any of it fails, so a retry doesn't leave doubles. */
    suspend fun upload(f: File, parent: String, mime: (File) -> String?, tick: Tick = Tick.None) {
        if (f.isDirectory) {
            val made = newFolder(parent, f.name)
            try {
                (f.listFiles() ?: throw OpFailed("Android won't let Larder open \"${f.name}\"")).forEach { upload(it, made.drive!!.id, mime, tick) }
            } catch (e: Throwable) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { runCatching { trash(made.drive!!.id) } }
                throw e
            }
            return
        }
        val type = mime(f) ?: "application/octet-stream"
        val meta = JSONObject().put("name", f.name).put("parents", JSONArray().put(parent)).put("modifiedTime", Instant.ofEpochMilli(f.lastModified()).toString())
        val session = call { url(uploads.newBuilder().all().addQueryParameter("uploadType", "resumable").build()).header("X-Upload-Content-Type", type).post(meta.toString().toRequestBody(json)) }
            .use { it.header("Location") } ?: throw OpFailed("Google Drive didn't accept the upload")
        val body = object : RequestBody() {
            override fun contentType() = type.toMediaTypeOrNull()
            override fun contentLength() = f.length()
            override fun isOneShot() = true
            override fun writeTo(sink: BufferedSink) = f.inputStream().use { Ops.pump(it, sink.outputStream(), tick) }
        }
        call(retry = false) { url(session).put(body) }.close()
    }

    /** Downloads into [dir] without overwriting. Google's own documents arrive as Word, Excel, PowerPoint or PDF files. */
    suspend fun download(item: Item, dir: File, tick: Tick = Tick.None): File {
        val ref = item.drive!!
        if (item.isDir) {
            val inside = list(ref.id, ref.team)
            val made = Ops.freeName(dir, safe(item.name), true)
            if (!made.mkdirs()) throw OpFailed("Android won't allow a new folder here")
            try { inside.forEach { download(it, made, tick) } } catch (e: Throwable) { made.deleteRecursively(); throw e }
            return made
        }
        val export = EXPORTS[ref.mime]
        if (export == null && ref.mime.startsWith("application/vnd.google-apps")) throw OpFailed("\"${item.name}\" only exists on the web, so it can't be downloaded")
        val url = if (export != null) files.newBuilder().addPathSegment(ref.id).addPathSegment("export").addQueryParameter("mimeType", export.first).build() else one(ref.id).addQueryParameter("alt", "media").build()
        val target = Ops.freeName(dir, safe(item.name) + (export?.second.orEmpty()))
        try {
            call { url(url) }.use { r -> FileOutputStream(target).use { o -> Ops.pump(r.body!!.byteStream(), o, tick) } }
        } catch (e: Throwable) { target.delete(); throw e }
        if (item.modified > 0) target.setLastModified(item.modified * 1000)
        return target
    }

    /** Drive allows names that a phone doesn't. */
    private fun safe(name: String) = name.map { if (it in "/\\:*?\"<>|" || it < ' ') '_' else it }.joinToString("").trim().ifEmpty { "file" }.let { if (it == "." || it == "..") "_" else it }

    companion object {
        /** Not real folders: what others have shared with you, and the list of shared drives. */
        const val SHARED = "shared-with-me"
        const val TEAMS = "shared-drives"
        const val FOLDER = "application/vnd.google-apps.folder"
        private const val FIELDS = "id,name,mimeType,size,modifiedTime,parents,webViewLink,driveId,shared,sharedWithMeTime"
        private const val OFFICE = "application/vnd.openxmlformats-officedocument"
        private val EXPORTS = mapOf(
            "application/vnd.google-apps.document" to ("$OFFICE.wordprocessingml.document" to ".docx"),
            "application/vnd.google-apps.spreadsheet" to ("$OFFICE.spreadsheetml.sheet" to ".xlsx"),
            "application/vnd.google-apps.presentation" to ("$OFFICE.presentationml.presentation" to ".pptx"),
            "application/vnd.google-apps.drawing" to ("application/pdf" to ".pdf"),
        )
    }
}
