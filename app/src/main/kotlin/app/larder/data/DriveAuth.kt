package app.larder.data

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** The client ID and secret of a "Desktop app" in your own Google Cloud project. */
data class DriveKeys(val id: String, val secret: String) {
    companion object {
        private val shape = Regex("[\\w-]+\\.apps\\.googleusercontent\\.com")

        /** Reads the file Google offers to download, pasted whole. Null if [text] isn't one. */
        fun fromFile(text: String): DriveKeys? {
            val o = runCatching { JSONObject(text.trim()) }.getOrNull() ?: return null
            if (o.has("web")) throw OpFailed("Those keys are for a web application. Make a client of the type Desktop app instead")
            val k = o.optJSONObject("installed") ?: return null
            if (!k.has("client_secret")) throw OpFailed("Those keys are for a phone app. Make a client of the type Desktop app instead")
            return DriveKeys(k.optString("client_id"), k.optString("client_secret"))
        }

        /** What's wrong with typed keys, or null. */
        fun problem(id: String, secret: String): String? = when {
            !shape.matches(id.trim()) -> "The client ID should end in .apps.googleusercontent.com"
            secret.isBlank() || secret.any { it.isWhitespace() } -> "Paste the client secret too"
            else -> null
        }
    }
}

/** Somewhere safe for small secrets. */
interface Vault {
    operator fun get(name: String): String?
    operator fun set(name: String, value: String?)
}

/**
 * Signs one [account] in to Google Drive in the browser with the owner's own keys. Google sends the answer to a one-off address on this phone that only
 * Larder is listening to, and it's worthless to anyone without the code Larder made up for it (PKCE).
 */
class DriveAuth(
    private val http: OkHttpClient, private val vault: Vault, private val consent: String = "https://accounts.google.com/o/oauth2/v2/auth",
    private val tokens: String = "https://oauth2.googleapis.com/token", private val revoke: String = "https://oauth2.googleapis.com/revoke",
    private val account: String = "", private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mine = "driveRefresh$account"
    private val lock = Mutex()
    private var access: String? = null
    private var until = 0L

    val keys: DriveKeys? get() = vault["driveId"]?.let { id -> vault["driveSecret"]?.let { DriveKeys(id, it) } }
    val signedIn: Boolean get() = keys != null && vault[mine] != null

    fun save(k: DriveKeys) { signOut(); vault["driveId"] = k.id.trim(); vault["driveSecret"] = k.secret.trim() }
    fun forget() { signOut(); vault["driveId"] = null; vault["driveSecret"] = null }
    fun signOut() { vault[mine] = null; access = null }

    /** Gives this sign-in to [other], replacing the one it had. */
    fun handTo(other: DriveAuth) { other.signOut(); vault[other.mine] = vault[mine]; signOut() }

    /** Opens Google's page with [browse] and waits up to [wait] ms for the answer. Cancelling stops it. */
    suspend fun signIn(wait: Long = 5 * 60_000, browse: (String) -> Unit) {
        val k = keys ?: throw OpFailed("Add your Google keys first")
        val verifier = random(); val state = random()
        val challenge = b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val code: String
        val redirect: String
        ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { server ->
            redirect = "http://127.0.0.1:${server.localPort}"
            browse(
                consent.toHttpUrl().newBuilder().addQueryParameter("client_id", k.id).addQueryParameter("redirect_uri", redirect).addQueryParameter("response_type", "code")
                    .addQueryParameter("scope", SCOPE).addQueryParameter("code_challenge", challenge).addQueryParameter("code_challenge_method", "S256")
                    .addQueryParameter("state", state).addQueryParameter("access_type", "offline").addQueryParameter("prompt", "select_account consent").build().toString(),
            )
            code = answer(server, state, clock() + wait)
        }
        val o = post(FormBody.Builder().add("client_id", k.id).add("client_secret", k.secret).add("code", code).add("code_verifier", verifier).add("grant_type", "authorization_code").add("redirect_uri", redirect).build())
        if (SCOPE !in o.optString("scope").split(' ')) throw OpFailed("Google left out access to Drive. Try again and tick its box")
        vault[mine] = o.optString("refresh_token").ifEmpty { throw OpFailed("Google didn't give Larder lasting access. Try again") }
        keep(o)
    }

    private suspend fun answer(server: ServerSocket, state: String, deadline: Long): String {
        server.soTimeout = 400
        while (true) {
            currentCoroutineContext().ensureActive()
            if (clock() > deadline) throw OpFailed("Google didn't answer in time. Try again")
            val s = try { server.accept() } catch (e: SocketTimeoutException) { continue }
            s.use {
                // Anything on the phone could knock here, so a caller that is slow, broken or without our state is ignored.
                val url = runCatching {
                    it.soTimeout = 2000
                    val line = it.getInputStream().bufferedReader().readLine().orEmpty()
                    "http://127.0.0.1${line.split(' ').getOrNull(1).orEmpty()}".toHttpUrl()
                }.getOrNull()
                val ours = url != null && url.queryParameter("state") == state
                val code = url?.queryParameter("code")
                val text = if (!ours) "Nothing here." else if (code != null) "Google Drive is connected." else "Google Drive wasn't connected."
                val page = "<!DOCTYPE html><meta name=viewport content='width=device-width'><title>Larder</title><body style='font:18px sans-serif;background:#0d0f11;color:#dae6f2;padding:48px 24px'><p>$text</p>" +
                    if (ours) "<p><a style='color:#8fb9d6' href='larder://back'>Back to Larder</a></p>" else ""
                runCatching {
                    val body = page.toByteArray()
                    it.getOutputStream().apply { write("HTTP/1.1 ${if (ours) "200 OK" else "404 Not Found"}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(body); flush() }
                }
                if (ours) return code ?: throw OpFailed(if (url!!.queryParameter("error") == "access_denied") "You didn't give Larder access" else "Google said: ${url.queryParameter("error")}")
            }
        }
    }

    /** An access token, renewed when it's old or was just [refused]. */
    suspend fun token(refused: String? = null): String = lock.withLock {
        access?.takeIf { it != refused && clock() < until }?.let { return it }
        val k = keys
        val refresh = vault[mine]
        if (k == null || refresh == null) throw OpFailed("Sign in to Google Drive again")
        keep(post(FormBody.Builder().add("client_id", k.id).add("client_secret", k.secret).add("refresh_token", refresh).add("grant_type", "refresh_token").build()))
    }

    private fun keep(o: JSONObject): String {
        until = clock() + (o.optLong("expires_in", 3600) - 60) * 1000
        return o.getString("access_token").also { access = it }
    }

    private fun post(form: FormBody): JSONObject = http.newCall(Request.Builder().url(tokens).post(form).build()).execute().use { r ->
        val o = runCatching { JSONObject(r.body!!.string()) }.getOrDefault(JSONObject())
        if (r.isSuccessful) return o
        throw OpFailed(when (o.optString("error")) {
            "invalid_client", "unauthorized_client" -> "Google doesn't recognise that client ID and secret"
            // The sign-in was withdrawn or ran out, so don't keep trying it.
            "invalid_grant" -> { signOut(); "Sign in to Google Drive again" }
            else -> "Google sign-in failed (error ${r.code})"
        })
    }

    /** Asks Google to forget this sign-in, and forgets it here even if Google can't be reached. The keys stay. */
    fun disconnect() {
        val t = vault[mine]
        signOut()
        if (t != null) runCatching { http.newCall(Request.Builder().url(revoke).post(FormBody.Builder().add("token", t).build()).build()).execute().close() }
    }

    private fun b64(b: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    private fun random() = b64(ByteArray(32).also { SecureRandom().nextBytes(it) })

    companion object { const val SCOPE = "https://www.googleapis.com/auth/drive" }
}
