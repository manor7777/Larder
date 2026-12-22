package app.larder.data

import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * The recycle bin. Each drive has its own hidden folder, so binning is an instant move, whatever the size. Every binned file sits in a
 * folder of its own beside a note of where it came from, so there is no central list to lose, and the bin survives a reinstall.
 */
class Bin(private val roots: () -> List<File>, private val clock: () -> Long = System::currentTimeMillis) {
    private val counter = AtomicInteger()

    /** The files inside each of the bin's folders on every drive. */
    private fun entries(): List<File> = roots().flatMap { File(it, FOLDER).listFiles().orEmpty().toList() }.filter { it.isDirectory }

    fun put(f: File): Item {
        if (!f.exists()) throw OpFailed("It's no longer there")
        val root = roots().filter { f.path.startsWith(it.path + "/") }.maxByOrNull { it.path.length } ?: throw OpFailed("This place has no recycle bin")
        val now = clock()
        val home = File(root, FOLDER)
        if (!home.isDirectory && !home.mkdirs()) throw OpFailed("Android doesn't allow a recycle bin here")
        File(home, ".nomedia").createNewFile()
        val entry = File(home, "$now-${counter.incrementAndGet()}")
        try {
            if (!entry.mkdir()) throw OpFailed("Android doesn't allow a recycle bin here")
            File(entry, NOTE).writeText(JSONObject().put("path", f.path).put("deleted", now / 1000).toString())
            val held = File(entry, HELD).apply { mkdir() }
            val target = File(held, f.name)
            if (!Ops.jump(f, target)) throw OpFailed("It couldn't be moved to the bin")
            return read(entry)!!
        } catch (e: Throwable) {
            // Only tidy up if the file never arrived: this must not be what deletes it.
            if (File(entry, HELD).listFiles().isNullOrEmpty()) entry.deleteRecursively()
            throw e
        }
    }

    private fun read(entry: File): Item? = runCatching {
        val note = JSONObject(File(entry, NOTE).readText())
        val f = File(entry, HELD).listFiles()!!.single()
        val at = note.getLong("deleted")
        Files.item(f).copy(added = at, binned = Binned(note.getString("path"), at, entry.path))
    }.getOrNull()

    /** Quick: it doesn't read the notes. */
    fun count(): Int = entries().size

    fun list(): List<Item> = entries().mapNotNull(::read).sortedByDescending { it.added }

    /** Puts a file back where it was, making its folder again if that has gone. */
    fun restore(item: Item): File {
        val b = item.binned ?: throw OpFailed("It isn't in the bin")
        val dir = File(b.original).parentFile!!
        if (!dir.isDirectory && !dir.mkdirs()) throw OpFailed("Its old folder can't be made again")
        val target = Ops.freeName(dir, item.name, item.isDir)
        if (!Ops.jump(item.file, target)) throw OpFailed("It couldn't be moved back")
        File(b.entry).deleteRecursively()
        return target
    }

    fun purge(item: Item, tick: Tick = Tick.None) = Ops.delete(File((item.binned ?: throw OpFailed("It isn't in the bin")).entry), tick)

    /** Removes what has been here longer than [DAYS]. */
    fun purgeOld() {
        val cut = clock() / 1000 - DAYS * 86_400L
        list().filter { it.added < cut }.forEach { runCatching { purge(it) } }
    }

    companion object {
        const val DAYS = 30
        const val FOLDER = ".larder-bin"
        private const val NOTE = "info.json"
        private const val HELD = "file"
    }
}
