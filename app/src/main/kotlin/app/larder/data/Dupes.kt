package app.larder.data

import java.io.File
import java.security.MessageDigest

/** Finds files with identical contents: same size, then same first part, then the same whole. */
object Dupes {
    private const val HEAD = 16 * 1024

    private fun hash(f: File, limit: Long, tick: Tick): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i ->
            val buf = ByteArray(if (limit < Long.MAX_VALUE) HEAD else 256 * 1024)
            var left = limit
            while (left > 0) {
                val n = i.read(buf, 0, minOf(left, buf.size.toLong()).toInt())
                if (n < 0) break
                md.update(buf, 0, n); left -= n
                tick.on(n.toLong())
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrElse { if (it is java.io.IOException) null else throw it }

    /** Sets of copies, biggest waste first, each with its oldest file first. [Item.set] numbers them from 1. */
    fun find(items: List<Item>, tick: Tick = Tick.None): List<Item> {
        fun split(sets: List<List<Item>>, key: (Item) -> Any?) = sets.flatMap { s -> s.groupBy(key).filterKeys { it != null }.values }.filter { it.size > 1 }
        var sets = split(listOf(items.filter { !it.isDir && it.size > 0 }.distinctBy { it.path })) { it.size }
        sets = split(sets) { hash(it.file, HEAD.toLong(), tick) }
        sets = split(sets) { if (it.size <= HEAD) "" else hash(it.file, Long.MAX_VALUE, tick) }
        return sets.sortedByDescending { it[0].size * (it.size - 1) }.flatMapIndexed { i, s -> s.sortedBy { it.modified }.map { it.copy(set = i + 1) } }
    }

    /** Every copy but the first of each set. */
    fun extras(items: List<Item>): List<Item> = items.groupBy { it.set }.values.flatMap { it.drop(1) }
}
