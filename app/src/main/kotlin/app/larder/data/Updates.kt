package app.larder.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class Release(val build: Long, val version: String, val apk: String)

/** Looks for a newer release on GitHub. It only ever finds the link: the browser downloads it and you open it. */
object Updates {
    private const val REPO = "manor7777/Larder"
    private val tag = Regex("v?(\\d+\\.\\d+\\.(\\d+))")

    /** The newest release, or null if it has no APK to offer. Tag v0.1.N is build N. */
    fun parse(json: String): Release? = runCatching {
        val o = JSONObject(json)
        val m = tag.matchEntire(o.getString("tag_name")) ?: return null
        val a = o.getJSONArray("assets")
        val url = (0 until a.length()).map { a.getJSONObject(it) }.first { it.getString("name").endsWith(".apk") }.getString("browser_download_url")
        if (!url.startsWith("https://github.com/$REPO/releases/download/")) return null
        Release(m.groupValues[2].toLong(), m.groupValues[1], url)
    }.getOrNull()

    /** The release to offer, or null if this [build] is the newest. */
    fun check(http: OkHttpClient, build: Long): Release? {
        val r = Request.Builder().url("https://api.github.com/repos/$REPO/releases/latest").header("Accept", "application/vnd.github+json").header("User-Agent", "Larder").build()
        http.newCall(r).execute().use {
            if (!it.isSuccessful) throw OpFailed("GitHub didn't answer (error ${it.code})")
            val latest = parse(it.body!!.string()) ?: throw OpFailed("The latest release has no APK")
            return latest.takeIf { l -> l.build > build }
        }
    }
}
