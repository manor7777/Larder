package app.larder.data

import okhttp3.OkHttpClient
import org.json.JSONArray
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** A Google account you've added. [on] is false once its sign-in has run out or been withdrawn: it stays listed, to sign in to again. [teams] is true if it belongs to any shared drives. */
data class DriveAccount(val id: String, val email: String? = null, val on: Boolean = true, val space: DriveSpace? = null, val problem: String? = null, val teams: Boolean = false)

/**
 * The Google accounts you've added, all through the one set of keys. Each has its own sign-in and an [id][DriveAccount.id] that's never used
 * again, so a file from an account you've removed can't be mistaken for another's. Call off the main thread.
 */
class DriveAccounts(
    private val vault: Vault, private val makeAuth: (String) -> DriveAuth,
    private val makeApi: (String, DriveAuth) -> DriveApi,
) {
    constructor(http: OkHttpClient, vault: Vault) : this(vault, { DriveAuth(http, vault, account = it) }, { id, a -> DriveApi(http, { a.token(it) }, account = id) })

    private val auths = ConcurrentHashMap<String, DriveAuth>()
    private val apis = ConcurrentHashMap<String, DriveApi>()
    private fun auth(id: String) = auths.getOrPut(id) { makeAuth(id) }

    val keys: DriveKeys? get() = auth(FIRST).keys

    /** The first account needs no list: before Larder could hold several, there was only its sign-in. */
    private var ids: List<String>
        get() = vault["driveAccounts"]?.let { s -> JSONArray(s).let { a -> List(a.length()) { a.getString(it) } } } ?: if (vault["driveRefresh"] != null) listOf(FIRST) else emptyList()
        set(v) { vault["driveAccounts"] = JSONArray(v).toString() }

    private fun email(id: String) = vault["driveEmail$id"]
    fun signedIn(id: String) = auth(id).signedIn
    fun list(): List<DriveAccount> = ids.map { DriveAccount(it, email(it), signedIn(it)) }

    /** Drive as this account sees it. */
    fun api(id: String): DriveApi = apis.getOrPut(id) { makeApi(id, auth(id)) }

    suspend fun space(id: String): DriveSpace = api(id).space().also { if (id in ids && email(id) != it.email) vault["driveEmail$id"] = it.email }

    /** Signs in through [browse] and gives the account's id. An account that's already here is renewed, not added twice. */
    suspend fun signIn(browse: (String) -> Unit): String {
        val id = UUID.randomUUID().toString()
        try {
            auth(id).signIn(browse = browse)
            val email = api(id).space().email
            ids.filter { email(it) == null && signedIn(it) }.forEach { runCatching { space(it) } }
            val known = ids.firstOrNull { email(it).equals(email, ignoreCase = true) }
            if (known != null) {
                auth(id).handTo(auth(known)); auths -= id; apis -= id
                return known
            }
            vault["driveEmail$id"] = email
            ids = ids + id
            return id
        } catch (e: Throwable) { auth(id).signOut(); auths -= id; apis -= id; throw e }
    }

    fun remove(id: String) {
        auth(id).disconnect()
        ids = ids - id
        vault["driveEmail$id"] = null
        auths -= id; apis -= id
    }

    fun save(k: DriveKeys) = auth(FIRST).save(k)
    /** Forgets the keys, and so every account that was signed in with them. */
    fun forget() { ids.forEach(::remove); auth(FIRST).forget() }

    private companion object { const val FIRST = "" }
}
