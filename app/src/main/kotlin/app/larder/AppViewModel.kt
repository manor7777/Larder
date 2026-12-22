package app.larder

import android.app.Application
import android.content.Context
import android.database.ContentObserver
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.larder.data.Category
import app.larder.data.Files
import app.larder.data.Item
import app.larder.data.Library
import app.larder.data.Volume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Where you are. Home is the empty stack. */
sealed interface Place {
    val title: String
    data class InCategory(val category: Category) : Place { override val title get() = category.title }
    data class InFolder(val path: String, override val title: String) : Place
    data object Recent : Place { override val title = "Recent files" }
}

/** [items] is null while loading. [closed] means Android won't let any app look inside. */
data class Listing(val place: Place, val items: List<Item>? = null, val closed: Boolean = false)

data class HomeState(val recent: List<Item>? = null, val seenUpTo: Long = Long.MAX_VALUE, val volumes: List<Volume> = emptyList()) {
    val newCount get() = recent.orEmpty().count { it.added > seenUpTo }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val library = Library(app)
    private val prefs = app.getSharedPreferences("larder", Context.MODE_PRIVATE)

    val allowed = MutableStateFlow(false)
    val home = MutableStateFlow(HomeState())
    val stack = MutableStateFlow<List<Listing>>(emptyList())
    private var pending: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh(wait = 400) // a batch of files arrives as many changes
    }

    init {
        // "New" means since the last time Larder was opened. On first run nothing is.
        val now = System.currentTimeMillis() / 1000
        home.value = HomeState(seenUpTo = prefs.getLong("lastOpened", now))
        prefs.edit().putLong("lastOpened", now).apply()
        app.contentResolver.registerContentObserver(library.uri, true, observer)
    }

    override fun onCleared() = getApplication<Application>().contentResolver.unregisterContentObserver(observer)

    /** Called whenever the app comes to the front: access may have been given, or files changed. */
    fun resume() {
        allowed.value = Environment.isExternalStorageManager()
        refresh()
    }

    private fun refresh(wait: Long = 0) {
        if (!allowed.value) return
        pending?.cancel()
        pending = viewModelScope.launch {
            delay(wait)
            val (recent, volumes) = withContext(Dispatchers.IO) { library.recent() to library.volumes() }
            home.update { it.copy(recent = recent, volumes = volumes) }
            stack.value.lastOrNull()?.let { load(it.place) }
        }
    }

    fun open(place: Place) {
        stack.update { it + Listing(place) }
        viewModelScope.launch { load(place) }
    }

    fun back() {
        stack.update { it.dropLast(1) }
        stack.value.lastOrNull()?.let { viewModelScope.launch { load(it.place) } }
    }

    private suspend fun load(place: Place) {
        val items = withContext(Dispatchers.IO) {
            when (place) {
                is Place.InCategory -> library.category(place.category)
                is Place.InFolder -> Files.list(File(place.path))
                Place.Recent -> library.recent(300)
            }
        }
        // It may have been closed while loading; every copy of the place in the stack gets the fresh list.
        stack.update { s -> s.map { if (it.place == place) Listing(place, items.orEmpty(), closed = items == null) else it } }
    }
}
