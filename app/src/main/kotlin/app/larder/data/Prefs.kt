package app.larder.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray

data class Look(val accent: String, val mode: String, val corners: String)

/** Everything Larder remembers. */
class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("larder", Context.MODE_PRIVATE)
    private fun put(key: String, value: String) = p.edit().putString(key, value).apply()

    val look = MutableStateFlow(Look(p.getString("accent", null) ?: "#9FC1D6", p.getString("mode", null) ?: "system", p.getString("corners", null) ?: "square"))
    fun setLook(l: Look) { look.value = l; p.edit().putString("accent", l.accent).putString("mode", l.mode).putString("corners", l.corners).apply() }

    private fun strings(key: String): List<String> = runCatching { JSONArray(p.getString(key, "[]")).let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(emptyList())
    private fun putStrings(key: String, v: List<String>) = put(key, JSONArray(v).toString())

    val favourites = MutableStateFlow(strings("favourites"))
    fun setFavourites(v: List<String>) { favourites.value = v; putStrings("favourites", v) }

    /** Folders kept out of Recent files. */
    val quiet = MutableStateFlow(strings("quiet"))
    fun setQuiet(v: List<String>) { quiet.value = v; putStrings("quiet", v) }

    val showHidden = MutableStateFlow(p.getBoolean("hidden", false))
    fun setShowHidden(v: Boolean) { showHidden.value = v; p.edit().putBoolean("hidden", v).apply() }

    val checkUpdates = MutableStateFlow(p.getBoolean("updates", true))
    fun setCheckUpdates(v: Boolean) { checkUpdates.value = v; p.edit().putBoolean("updates", v).apply() }
    var lastUpdateCheck: Long get() = p.getLong("lastUpdateCheck", 0); set(v) = p.edit().putLong("lastUpdateCheck", v).apply()
    var lastOpened: Long get() = p.getLong("lastOpened", 0); set(v) = p.edit().putLong("lastOpened", v).apply()

    /** Sorting and layout are remembered for each kind of list. */
    fun sort(list: String, default: Sort): Sort = p.getString("sort.$list", null)?.split(' ')?.let { s -> runCatching { Sort(SortBy.valueOf(s[0]), s[1] == "down") }.getOrNull() } ?: default
    fun setSort(list: String, s: Sort) = put("sort.$list", "${s.by.name} ${if (s.descending) "down" else "up"}")
    fun grid(list: String, default: Boolean) = p.getBoolean("grid.$list", default)
    fun setGrid(list: String, v: Boolean) = p.edit().putBoolean("grid.$list", v).apply()

    companion object {
        /** Favourites after something moved or was renamed, including favourites inside it. */
        fun moved(list: List<String>, from: String, to: String?): List<String> = list.mapNotNull {
            if (it == from || it.startsWith("$from/")) to?.plus(it.removePrefix(from)) else it
        }.distinct()
    }
}
