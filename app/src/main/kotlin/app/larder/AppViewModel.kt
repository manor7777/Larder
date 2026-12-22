package app.larder

import android.app.Application
import android.database.ContentObserver
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.webkit.MimeTypeMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.larder.data.*
import app.larder.platform.KeyVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.Collections
import java.util.concurrent.TimeUnit

/** Where you are. Home is the empty stack. [key] names the kind of list, for remembering its sorting and layout. */
sealed interface Place {
    val title: String
    val key: String
    data class InCategory(val category: Category) : Place { override val title get() = category.title; override val key get() = category.name }
    data class InFolder(val path: String, override val title: String) : Place { override val key get() = "folder" }
    data class InDrive(val account: String, val id: String, override val title: String, val team: String? = null) : Place {
        override val key get() = if (id == DriveApi.SHARED) "driveShared" else "drive"
        /** One of the account's top pages: My Drive, Shared with me or Shared drives. */
        val top get() = id == "root" || !real
        /** An actual folder, and not just a list. */
        val real get() = id != DriveApi.SHARED && id != DriveApi.TEAMS
    }
    data object Recent : Place { override val title = "Recent files"; override val key = "recent" }
    data object Search : Place { override val title = "Search"; override val key = "search" }
    data object InBin : Place { override val title = "Recycle bin"; override val key = "bin" }
    data object Large : Place { override val title = "Large files"; override val key = "large" }
    data object Duplicates : Place { override val title = "Duplicates"; override val key = "duplicates" }
    data object Storage : Place { override val title = "Manage storage"; override val key = "storage" }
    data object Settings : Place { override val title = "Settings"; override val key = "settings" }
    data object DriveSetup : Place { override val title = "Google Drive"; override val key = "driveSetup" }
    data object Graph : Place { override val title = "Larder, inside"; override val key = "graph" }

    /** Files can be put here. */
    val takesFiles get() = this is InFolder || this is InDrive && real
}

/** [items] is null while loading. [problem] says why there is nothing to show. */
data class Listing(val place: Place, val items: List<Item>? = null, val problem: String? = null, val sort: Sort = Sort(SortBy.Date, true), val grid: Boolean = false)

/** [ready] once keys are saved. */
data class DriveState(val ready: Boolean = false, val accounts: List<DriveAccount> = emptyList()) {
    /** Told apart by address once there are several. */
    fun title(a: DriveAccount) = if (accounts.size > 1) a.email ?: "Google Drive" else "Google Drive"
    fun with(id: String, change: (DriveAccount) -> DriveAccount) = copy(accounts = accounts.map { if (it.id == id) change(it) else it })
}

data class HomeState(
    val recent: List<Item>? = null, val seenUpTo: Long = Long.MAX_VALUE, val volumes: List<Volume> = emptyList(),
    val favourites: List<Item> = emptyList(), val binned: Int = 0, val drive: DriveState = DriveState(), val update: Release? = null,
) {
    val newCount get() = recent.orEmpty().count { it.added > seenUpTo }
}

data class Slice(val label: String, val bytes: Long, val place: Place?)
data class StorageState(val total: Long = 0, val used: Long = 0, val slices: List<Slice>? = null)
data class Clip(val items: List<Item>, val move: Boolean)
/** [account] is the Google account being searched, or null for this phone. */
data class SearchState(val text: String = "", val account: String? = null) { val onDrive get() = account != null }

/** Things only the activity can do. */
sealed interface Event {
    data class Say(val text: String) : Event
    data class Open(val item: Item) : Event
    data class Web(val url: String) : Event
    data class Share(val files: List<File>) : Event
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val library = Library(app)
    val prefs = Prefs(app)
    val jobs = (app as LarderApp).jobs
    private val bin = Bin(library::roots)
    private val http = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS).build()
    private val accounts = DriveAccounts(http, KeyVault(app))
    private fun drive(i: Item) = accounts.api(i.drive!!.account)
    private val cache = File(app.cacheDir, "drive")

    val allowed = MutableStateFlow(false)
    val home = MutableStateFlow(HomeState())
    val stack = MutableStateFlow<List<Listing>>(emptyList())
    val picked = MutableStateFlow<Set<String>>(emptySet())
    val clip = MutableStateFlow<Clip?>(null)
    val search = MutableStateFlow(SearchState())
    val storage = MutableStateFlow(StorageState())
    val checking = MutableStateFlow(false) // init checks for an update, so this has to be above it
    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private var pending: Job? = null
    private var searching: Job? = null
    private var tidied = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh(wait = 400) // a batch of files arrives as many changes
    }

    init {
        // "New" means since the last time Larder was opened. On first run nothing is.
        val now = System.currentTimeMillis() / 1000
        home.value = HomeState(seenUpTo = prefs.lastOpened.takeIf { it > 0 } ?: now)
        prefs.lastOpened = now
        app.contentResolver.registerContentObserver(library.uri, true, observer)
        viewModelScope.launch {
            showAccounts()
            checkDrives()
        }
        if (prefs.checkUpdates.value && now - prefs.lastUpdateCheck > 86_400) checkForUpdate(quietly = true)
    }

    override fun onCleared() = getApplication<Application>().contentResolver.unregisterContentObserver(observer)

    private fun say(text: String) { _events.trySend(Event.Say(text)) }

    /** Called whenever the app comes to the front: access may have been given, or files changed. */
    fun resume() {
        allowed.value = Environment.isExternalStorageManager()
        refresh()
        if (allowed.value && !tidied) {
            tidied = true
            viewModelScope.launch(Dispatchers.IO) {
                bin.purgeOld()
                cache.listFiles().orEmpty().filter { it.lastModified() < System.currentTimeMillis() - 86_400_000 }.forEach { it.deleteRecursively() }
            }
        }
    }

    private fun refresh(wait: Long = 0) {
        if (!allowed.value) return
        pending?.cancel()
        pending = viewModelScope.launch {
            // While a big job runs, keep redrawing rare rather than after every file.
            delay(if (jobs.state.value?.finished == false) 2000 else wait)
            withContext(Dispatchers.IO) {
                val recent = library.recent(30, prefs.quiet.value)
                val volumes = library.volumes()
                val favourites = prefs.favourites.value.map(::File).filter { it.exists() }.map(Files::item)
                val binned = bin.count()
                home.update { it.copy(recent = recent, volumes = volumes, favourites = favourites, binned = binned) }
            }
            stack.value.lastOrNull()?.takeIf { it.place !is Place.InDrive && !(it.place == Place.Search && search.value.onDrive) }?.let { load(it.place) }
        }
    }

    // Getting about

    fun open(place: Place) {
        picked.value = emptySet()
        if (place == Place.Search) search.value = SearchState(account = (stack.value.lastOrNull()?.place as? Place.InDrive)?.account)
        stack.update { it + blank(place) }
        viewModelScope.launch { load(place) }
    }

    fun back() {
        if (picked.value.isNotEmpty()) { picked.value = emptySet(); return }
        stack.update { it.dropLast(1) }
        stack.value.lastOrNull()?.let { viewModelScope.launch { load(it.place) } }
    }

    fun openItem(item: Item) {
        val d = item.drive
        when {
            item.binned != null -> toggle(item)
            d != null && item.isDir -> open(Place.InDrive(d.account, d.id, item.name, d.team))
            item.isDir -> open(Place.InFolder(item.path, item.name))
            d == null -> _events.trySend(Event.Open(item))
            d.mime.startsWith("application/vnd.google-apps") && d.link != null -> _events.trySend(Event.Web(d.link))
            else -> fetch(listOf(item)) { _events.trySend(Event.Open(Files.item(it.single()))) }
        }
    }

    /** Downloads Drive files to a private place, to open or share. */
    private fun fetch(items: List<Item>, then: (List<File>) -> Unit) {
        val got = Collections.synchronizedList(ArrayList<File>())
        jobs.start("Downloading", "Downloaded", items, after = { failed -> if (failed.isEmpty() && got.size == items.size) then(got.toList()) }) { i, tick ->
            val dir = File(cache, "${System.nanoTime()}").apply { mkdirs() }
            got += drive(i).download(i, dir, tick)
        }
    }

    private fun defaultSort(p: Place) = when (p) {
        is Place.InDrive -> if (p.id == DriveApi.SHARED) Sort(SortBy.Date, true) else Sort(SortBy.Name, false)
        is Place.InFolder -> Sort(SortBy.Name, false)
        Place.Large -> Sort(SortBy.Size, true)
        else -> Sort(SortBy.Date, true)
    }

    private fun blank(p: Place) = Listing(p, sort = prefs.sort(p.key, defaultSort(p)), grid = prefs.grid(p.key, p == Place.InCategory(Category.Images) || p == Place.InCategory(Category.Videos)))

    private suspend fun load(place: Place) {
        val before = stack.value.lastOrNull { it.place == place }?.items
        val fresh = withContext(Dispatchers.IO) {
            try {
                val items = when (place) {
                    is Place.InCategory -> library.category(place.category)
                    is Place.InFolder -> Files.list(File(place.path), prefs.showHidden.value)?.filter { it.name != Bin.FOLDER } ?: throw OpFailed("Android doesn't let any app look in this folder.")
                    is Place.InDrive -> accounts.api(place.account).list(place.id, place.team)
                    Place.Recent -> library.recent(300, prefs.quiet.value)
                    Place.Search -> search.value.let { s -> if (s.text.isBlank()) emptyList() else if (s.account != null) accounts.api(s.account).search(s.text.trim()) else library.search(s.text.trim()) }
                    Place.InBin -> bin.list()
                    Place.Large -> library.large()
                    // Reading every file again after each change would take too long, so only drop what has gone.
                    Place.Duplicates -> before?.filter { it.file.exists() }?.groupBy { it.set }?.values?.filter { it.size > 1 }?.flatten()
                        ?: Dupes.find(library.all()) { coroutineContextCheck() }
                    Place.Storage -> { loadStorage(); emptyList() }
                    Place.Settings, Place.Graph, Place.DriveSetup -> emptyList()
                }
                val b = blank(place)
                b.copy(items = if (place == Place.Duplicates) items else b.sort.apply(items))
            } catch (e: CancellationException) { throw e } catch (e: Exception) { blank(place).copy(items = emptyList(), problem = Ops.explain(e)) }
        }
        // Every copy of the place in the stack gets the fresh list. If it has been closed meanwhile, nothing happens.
        stack.update { s -> s.map { if (it.place == place) fresh else it } }
        if (stack.value.lastOrNull()?.place == place) fresh.items?.let { all -> val now = all.mapTo(HashSet()) { it.path }; picked.update { p -> p.filterTo(LinkedHashSet()) { it in now } } }
    }

    /** Stops a long search for duplicates once you leave it. */
    private fun coroutineContextCheck() { if (stack.value.none { it.place == Place.Duplicates }) throw CancellationException() }

    private fun loadStorage() {
        val v = library.volumes().firstOrNull { it.internal } ?: return
        val sums = library.all().filter { it.path.startsWith(v.path + "/") }.groupBy { it.kind }.mapValues { (_, l) -> l.sumOf { it.size } }
        fun s(vararg k: Kind) = k.sumOf { sums[it] ?: 0 }
        val inBin = bin.list().sumOf { Ops.sizeOf(it.file) }
        val known = listOf(
            Slice("Videos", s(Kind.Video), Place.InCategory(Category.Videos)), Slice("Images", s(Kind.Image), Place.InCategory(Category.Images)),
            Slice("Audio", s(Kind.Audio), Place.InCategory(Category.Audio)), Slice("Documents", s(Kind.Document), Place.InCategory(Category.Documents)),
            Slice("APKs", s(Kind.Apk), Place.InCategory(Category.Apks)), Slice("Other files", s(Kind.Archive, Kind.Other), null), Slice("Recycle bin", inBin, Place.InBin),
        )
        val rest = (v.used - known.sumOf { it.bytes }).coerceAtLeast(0)
        storage.value = StorageState(v.total, v.used, (known + Slice("Apps and Android", rest, null)).filter { it.bytes > 0 }.sortedByDescending { it.bytes })
    }

    fun searchFor(s: SearchState) {
        search.value = s
        searching?.cancel()
        searching = viewModelScope.launch { delay(if (s.onDrive) 450 else 180); load(Place.Search) }
    }

    fun setSort(s: Sort) { val p = stack.value.last().place; prefs.setSort(p.key, s); resort() }
    fun setGrid(v: Boolean) { val p = stack.value.last().place; prefs.setGrid(p.key, v); resort() }
    private fun resort() = stack.update { l -> l.map { val b = blank(it.place); it.copy(sort = b.sort, grid = b.grid, items = if (it.place == Place.Duplicates) it.items else it.items?.let(b.sort::apply)) } }
    fun reload() { stack.value.lastOrNull()?.let { viewModelScope.launch { load(it.place) } }; refresh() }

    // Choosing

    /** Shared drives themselves can only be opened. */
    fun toggle(item: Item) { if ((stack.value.lastOrNull()?.place as? Place.InDrive)?.id != DriveApi.TEAMS) pick(item) }
    private fun pick(item: Item) = picked.update { if (item.path in it) it - item.path else it + item.path }
    fun pickAll() { val all = stack.value.last().items.orEmpty().map { it.path }.toSet(); picked.update { if (it.size == all.size) emptySet() else all } }
    fun pickExtras() { picked.value = Dupes.extras(stack.value.last().items.orEmpty()).map { it.path }.toSet() }
    fun pickFromRecent(item: Item) { open(Place.Recent); picked.value = setOf(item.path) }

    /** What's chosen, and the choosing is over. */
    private fun take(): List<Item> {
        val p = picked.value
        return stack.value.lastOrNull()?.items.orEmpty().filter { it.path in p }.also { picked.value = emptySet() }
    }

    // Doing things

    private suspend fun settle() = withContext(Dispatchers.Main) {
        stack.value.lastOrNull()?.let { load(it.place) }
        refresh()
        checkDrives()
    }

    private fun moved(from: Item, to: String?) { if (from.drive == null) prefs.setFavourites(Prefs.moved(prefs.favourites.value, from.path, to)) }

    fun delete(forever: Boolean) {
        val items = take()
        if (items.isEmpty()) return
        when {
            items[0].drive != null -> jobs.start("Deleting", "Moved to Drive's bin:", items, after = { settle() }) { i, _ -> drive(i).trash(i.drive!!.id) }
            items[0].binned != null -> jobs.start("Deleting", "Deleted", items, after = { settle() }) { i, t -> bin.purge(i, t) }
            forever -> jobs.start("Deleting", "Deleted", items, after = { settle() }) { i, t -> Ops.delete(i.file, t); moved(i, null) }
            else -> {
                val gone = Collections.synchronizedList(ArrayList<Item>())
                val undo = { val back = synchronized(gone) { gone.toList().also { gone.clear() } }; if (back.isNotEmpty()) restoreAll(back) }
                jobs.start("Moving to the bin", "Moved to the bin:", items, undo = undo, after = { settle() }) { i, _ -> gone += bin.put(i.file); moved(i, null) }
            }
        }
    }

    private fun restoreAll(items: List<Item>) { jobs.start("Restoring", "Restored", items, after = { settle() }) { i, _ -> bin.restore(i) } }
    fun restore() { take().takeIf { it.isNotEmpty() }?.let(::restoreAll) }
    fun emptyBin() { val all = stack.value.last().items.orEmpty(); picked.value = emptySet(); if (all.isNotEmpty()) jobs.start("Deleting", "Deleted", all, after = { settle() }) { i, t -> bin.purge(i, t) } }

    fun hold(move: Boolean) { clip.value = Clip(take(), move).takeIf { it.items.isNotEmpty() } }
    fun dropClip() { clip.value = null }

    fun paste() {
        val c = clip.value ?: return
        val to = stack.value.lastOrNull()?.place ?: return
        clip.value = null
        jobs.start(if (c.move) "Moving" else "Copying", if (c.move) "Moved" else "Copied", c.items, size = { if (it.drive == null) Ops.sizeOf(it.file) else if (to is Place.InDrive && to.account != it.drive.account) it.size * 2 else it.size }, after = { settle() }) { i, tick ->
            when (to) {
                is Place.InFolder -> if (i.drive == null) {
                    if (c.move) moved(i, Ops.move(i.file, File(to.path), tick).path) else Ops.copy(i.file, File(to.path), tick)
                } else {
                    if (c.move) whole(i, "to the phone")
                    drive(i).download(i, File(to.path), tick)
                    if (c.move) drive(i).trash(i.drive.id)
                }
                is Place.InDrive -> if (i.drive == null) {
                    accounts.api(to.account).upload(i.file, to.id, ::mime, tick)
                    if (c.move) { bin.put(i.file); moved(i, null) }
                } else if (i.drive.account == to.account) {
                    if (c.move) drive(i).move(i.drive, to.id) else drive(i).copy(i, to.id)
                } else {
                    // Google won't hand a file from one account to another, so it comes through the phone.
                    if (c.move) whole(i, "to another account")
                    val dir = File(cache, "${System.nanoTime()}").apply { mkdirs() }
                    try { accounts.api(to.account).upload(drive(i).download(i, dir, tick), to.id, ::mime, tick) } finally { dir.deleteRecursively() }
                    if (c.move) drive(i).trash(i.drive.id)
                }
                else -> throw OpFailed("Files can't go here")
            }
        }
    }

    private fun mime(f: File) = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase())

    /** A converted copy isn't the same document, and folders may hold some, so those originals stay where they are. */
    private fun whole(i: Item, where: String) { if (i.isDir || i.drive!!.mime.startsWith("application/vnd.google-apps")) throw OpFailed("Drive folders and Google documents can only be copied $where") }

    /** Small, quick changes, away from the main thread, that say so if they fail. */
    private fun quick(block: suspend () -> Unit) = viewModelScope.launch {
        try { withContext(Dispatchers.IO) { block() } } catch (e: CancellationException) { throw e } catch (e: Exception) { say(Ops.explain(e)) }
        settle()
    }

    fun rename(name: String) {
        val i = take().singleOrNull() ?: return
        quick { if (i.drive != null) drive(i).rename(i.drive.id, name.trim()) else moved(i, Ops.rename(i.file, name.trim()).path) }
    }

    fun newFolder(name: String) {
        val p = stack.value.lastOrNull()?.place
        quick { if (p is Place.InDrive) accounts.api(p.account).newFolder(p.id, name.trim()) else if (p is Place.InFolder) Ops.newFolder(File(p.path), name.trim()) }
    }

    fun zip() {
        val items = take()
        val first = items.firstOrNull()?.file ?: return
        val dir = (stack.value.last().place as? Place.InFolder)?.let { File(it.path) } ?: first.parentFile!!
        val name = if (items.size == 1) (if (first.isDirectory) first.name else first.nameWithoutExtension) else dir.name.takeIf { it != "0" } ?: "Files"
        jobs.start("Zipping", "Zipped", listOf(items[0].copy(name = "$name.zip")), size = { items.sumOf { Ops.sizeOf(it.file) } }, after = { settle() }) { _, tick ->
            Ops.zip(items.map { it.file }, Ops.freeName(dir, "$name.zip"), tick)
        }
    }

    fun unzip(item: Item) {
        picked.value = emptySet()
        jobs.start("Extracting", "Extracted", listOf(item), after = { settle() }) { i, tick -> Ops.unzip(i.file, i.file.parentFile!!, tick) }
    }

    fun share() {
        val items = take()
        when {
            items.any { it.isDir } -> say("Folders can't be shared. Zip them first")
            items.isEmpty() -> Unit
            items[0].drive != null -> fetch(items) { _events.trySend(Event.Share(it)) }
            else -> _events.trySend(Event.Share(items.map { it.file }))
        }
    }

    /** Adds what's chosen to favourites, or takes it out if all of it is already there. */
    fun favourite() {
        val paths = take().map { it.path }
        val now = prefs.favourites.value
        val remove = now.containsAll(paths)
        prefs.setFavourites(if (remove) now - paths.toSet() else (now + paths).distinct())
        say(if (remove) "Removed from favourites" else "Added to favourites")
        refresh()
    }

    fun quieten() {
        val folders = take().mapNotNull { it.file.parent }.distinct()
        prefs.setQuiet((prefs.quiet.value + folders).distinct())
        say("Hidden from Recent files: ${folders.joinToString { it.substringAfterLast('/') }}")
        reload()
    }

    fun unquieten(folder: String) { prefs.setQuiet(prefs.quiet.value - folder); refresh() }

    // Google Drive

    val driveId: String? get() = accounts.keys?.id

    /** Opens an account, or the page to sign in when there is none or its sign-in has run out. */
    fun openDrive(a: DriveAccount?) = open(if (a?.on == true) Place.InDrive(a.id, "root", home.value.drive.title(a)) else Place.DriveSetup)
    /** Swaps between an account's top pages, so Back still leaves the account. */
    fun switchDrive(id: String) {
        val p = stack.value.lastOrNull()?.place as? Place.InDrive ?: return
        if (p.id == id) return
        stack.update { it.dropLast(1) }
        open(p.copy(id = id, team = null))
    }
    fun openGuide() { _events.trySend(Event.Web("https://github.com/manor7777/Larder/blob/main/docs/google-drive.md")) }

    fun saveKeys(k: DriveKeys) = quickDrive { accounts.save(k) }
    fun forgetKeys() = quickDrive { accounts.forget(); cache.deleteRecursively() }
    fun disconnect(a: DriveAccount) = quickDrive { accounts.remove(a.id); cache.deleteRecursively() }

    private fun quickDrive(block: () -> Unit) {
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) { block() } } catch (e: Exception) { say(Ops.explain(e)) }
            showAccounts()
        }
    }

    /** Lists the accounts as they're saved, keeping what's known about how full each is. */
    private suspend fun showAccounts() {
        val (ready, now) = withContext(Dispatchers.IO) { (accounts.keys != null) to accounts.list() } // unlocking the keys takes a moment
        home.update { h -> h.copy(drive = DriveState(ready, now.map { a -> h.drive.accounts.find { it.id == a.id }?.let { a.copy(space = it.space, problem = it.problem, teams = it.teams) } ?: a })) }
    }

    /** Runs as a job, so Android keeps Larder awake to hear Google's answer while the browser is in front. */
    fun signIn() {
        if (jobs.state.value?.finished == false) return say("Let the current job finish first")
        val google = Item("google", "Google Drive", 0, 0)
        jobs.start("Waiting for Google", "Connected to Google Drive", listOf(google), counted = false) { _, _ ->
            accounts.signIn { _events.trySend(Event.Web(it)) }
            withContext(Dispatchers.Main) {
                showAccounts()
                if (stack.value.lastOrNull()?.place == Place.DriveSetup) back()
                checkDrives()
            }
        }
    }

    private fun checkDrives() = home.value.drive.accounts.filter { it.on }.forEach { a ->
        viewModelScope.launch {
            try {
                val (s, teams) = withContext(Dispatchers.IO) { accounts.space(a.id) to runCatching { accounts.api(a.id).teams().isNotEmpty() }.getOrDefault(a.teams) }
                home.update { it.copy(drive = it.drive.with(a.id) { d -> d.copy(email = s.email, on = true, space = s, problem = null, teams = teams) }) }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                val on = withContext(Dispatchers.IO) { accounts.signedIn(a.id) } // a withdrawn sign-in goes back to the sign-in page
                home.update { it.copy(drive = it.drive.with(a.id) { d -> d.copy(on = on, space = d.space.takeIf { on }, problem = Ops.explain(e)) }) }
            }
        }
    }

    // Updates

    fun checkNow() = checkForUpdate(quietly = false)

    private fun checkForUpdate(quietly: Boolean) {
        if (checking.value) return
        checking.value = true
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val found = withContext(Dispatchers.IO) { Updates.check(http, app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode) }
                prefs.lastUpdateCheck = System.currentTimeMillis() / 1000
                home.update { it.copy(update = found) }
                if (found == null && !quietly) say("You have the latest version")
            } catch (e: CancellationException) { throw e } catch (e: Exception) { if (!quietly) say(Ops.explain(e)) } finally { checking.value = false }
        }
    }

    /** Hands the download to the browser. */
    fun getUpdate() { home.value.update?.let { _events.trySend(Event.Web(it.apk)) } }
}
