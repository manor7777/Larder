package app.larder.data

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.AccessDeniedException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.FileSystemException
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.nio.file.Files as Nio

/** Told how many more bytes are done. It throws to stop the work when you cancel. */
fun interface Tick {
    fun on(bytes: Long)
    companion object { val None = Tick { } }
}

/** A failure whose message is fit to show as it is. */
class OpFailed(message: String) : IOException(message)

/**
 * Changes to files on the phone. Two rules hold throughout: nothing is ever overwritten (a clash gets "name (1)"), and a move only
 * removes the original once the whole copy exists.
 */
object Ops {
    fun freeName(dir: File, name: String, isDir: Boolean = false): File {
        val plain = File(dir, name)
        if (!plain.exists()) return plain
        val dot = if (isDir) -1 else name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        return generateSequence(1) { it + 1 }.map { File(dir, "$stem ($it)$ext") }.first { !it.exists() }
    }

    /** Why a name can't be used, or null if it can. */
    fun badName(name: String): String? = when {
        name.isBlank() -> "Type a name"
        name == "." || name == ".." -> "That name is reserved"
        name.any { it in "/\\:*?\"<>|" || it < ' ' } -> "Names can't contain / \\ : * ? \" < > |"
        name.toByteArray().size > 250 -> "That name is too long"
        else -> null
    }

    private fun isRealDir(f: File) = Nio.isDirectory(f.toPath(), LinkOption.NOFOLLOW_LINKS)
    private fun children(f: File): Array<File> = f.listFiles() ?: throw OpFailed("Android won't let Larder open \"${f.name}\"")

    fun sizeOf(f: File): Long = if (isRealDir(f)) f.listFiles().orEmpty().sumOf(::sizeOf) else f.length()

    private fun checkInto(src: File, dir: File) {
        if (!src.exists()) throw OpFailed("It's no longer there")
        val s = src.canonicalFile
        val d = dir.canonicalFile
        if (src.isDirectory && generateSequence(d) { it.parentFile }.any { it == s }) throw OpFailed("A folder can't go inside itself")
    }

    fun copy(src: File, dir: File, tick: Tick = Tick.None): File {
        checkInto(src, dir)
        val target = freeName(dir, src.name, src.isDirectory)
        try { copyTo(src, target, tick) } catch (e: Throwable) { target.deleteRecursively(); throw e } // never leave half a file behind
        return target
    }

    private fun copyTo(src: File, target: File, tick: Tick) {
        if (src.isDirectory) {
            if (!target.mkdirs()) throw OpFailed("Couldn't make the folder \"${target.name}\"")
            children(src).forEach { copyTo(it, File(target, it.name), tick) }
        } else FileInputStream(src).use { i -> FileOutputStream(target).use { o -> pump(i, o, tick) } }
        target.setLastModified(src.lastModified())
    }

    fun pump(i: InputStream, o: OutputStream, tick: Tick) {
        val buf = ByteArray(256 * 1024)
        while (true) {
            val n = i.read(buf)
            if (n < 0) return
            o.write(buf, 0, n)
            tick.on(n.toLong())
        }
    }

    fun move(src: File, dir: File, tick: Tick = Tick.None): File {
        checkInto(src, dir)
        if (src.parentFile?.canonicalFile == dir.canonicalFile) throw OpFailed("It's already in this folder")
        val target = freeName(dir, src.name, src.isDirectory)
        if (jump(src, target)) return target
        try { copyTo(src, target, tick) } catch (e: Throwable) { target.deleteRecursively(); throw e }
        delete(src)
        return target
    }

    /** An instant move within one drive. False if the two places are on different drives. */
    fun jump(src: File, target: File): Boolean = try {
        Nio.move(src.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE); true
    } catch (e: AtomicMoveNotSupportedException) { false }

    fun rename(f: File, name: String): File {
        badName(name)?.let { throw OpFailed(it) }
        val target = File(f.parentFile, name)
        if (target.path == f.path) return f
        // Changing only capitals finds the file itself, which isn't a clash.
        if (target.exists() && !(name.equals(f.name, ignoreCase = true) && Nio.isSameFile(f.toPath(), target.toPath()))) throw OpFailed("\"$name\" already exists here")
        Nio.move(f.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
        return target
    }

    fun newFolder(dir: File, name: String): File {
        badName(name)?.let { throw OpFailed(it) }
        val f = File(dir, name)
        if (f.exists()) throw OpFailed("\"$name\" already exists here")
        if (!f.mkdir()) throw OpFailed("Android won't allow a new folder here")
        return f
    }

    /** Deletes for good. In a folder it removes everything it can, then says what was left. Something already gone counts as deleted. */
    fun delete(f: File, tick: Tick = Tick.None) {
        var left = 0
        var why: Throwable? = null
        fun go(x: File) {
            tick.on(0)
            if (isRealDir(x)) x.listFiles().orEmpty().forEach(::go)
            try { Nio.deleteIfExists(x.toPath()) } catch (e: DirectoryNotEmptyException) { /* its contents are already counted */ } catch (e: IOException) { left++; if (why == null) why = e }
        }
        go(f)
        if (Nio.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS)) throw if (left > 1) OpFailed("$left files inside couldn't be deleted. ${explain(why!!)}") else why ?: OpFailed("Android refused to delete it")
    }

    fun zip(items: List<File>, target: File, tick: Tick = Tick.None) {
        try {
            ZipOutputStream(FileOutputStream(target).buffered()).use { z ->
                val used = HashSet<String>()
                fun add(f: File, path: String) {
                    if (f.isDirectory) {
                        z.putNextEntry(ZipEntry("$path/").apply { time = f.lastModified() }); z.closeEntry()
                        children(f).forEach { add(it, "$path/${it.name}") }
                    } else {
                        z.putNextEntry(ZipEntry(path).apply { time = f.lastModified() })
                        FileInputStream(f).use { pump(it, z, tick) }
                        z.closeEntry()
                    }
                }
                items.forEach { f ->
                    // Two files picked from different folders can share a name.
                    var n = f.name; var i = 1
                    while (!used.add(n.lowercase())) n = "${f.nameWithoutExtension} (${i++})" + if (f.extension.isEmpty()) "" else ".${f.extension}"
                    add(f, n)
                }
            }
        } catch (e: Throwable) { target.delete(); throw e }
    }

    /** Unpacks into a new folder named after the zip. */
    fun unzip(zip: File, dir: File, tick: Tick = Tick.None): File {
        val out = freeName(dir, zip.nameWithoutExtension, isDir = true)
        try {
            ZipFile(zip).use { z ->
                if (!out.mkdirs()) throw OpFailed("Android won't allow a new folder here")
                val root = out.canonicalPath + File.separator
                z.entries().asSequence().forEach { e ->
                    val f = File(out, e.name)
                    // A crafted zip can name files like ../../elsewhere.
                    if (!(f.canonicalPath + File.separator).startsWith(root)) throw OpFailed("This zip tries to write outside its folder, so it was stopped")
                    if (e.isDirectory) f.mkdirs() else {
                        f.parentFile?.mkdirs()
                        z.getInputStream(e).use { i -> FileOutputStream(f).use { o -> pump(i, o, tick) } }
                        if (e.time > 0) f.setLastModified(e.time)
                    }
                }
            }
        } catch (e: Throwable) { out.deleteRecursively(); throw e }
        return out
    }

    /** A failure in plain words. */
    fun explain(e: Throwable): String {
        val text = listOfNotNull((e as? FileSystemException)?.reason, e.message, e.cause?.message).joinToString(" ")
        return when {
            e is OpFailed -> e.message!!
            "ENOSPC" in text || "No space left" in text -> "There isn't enough space"
            e is NoSuchFileException || "ENOENT" in text || "No such file" in text -> "It's no longer there"
            e is AccessDeniedException || e is SecurityException || "EACCES" in text || "EPERM" in text || "ermission denied" in text || "not permitted" in text -> "Android doesn't allow it here"
            "EROFS" in text || "Read-only" in text -> "This storage is read-only"
            "EFBIG" in text || "File too large" in text -> "The file is too big for this card or drive"
            e is ZipException -> "The zip is damaged or has a password"
            e is java.net.UnknownHostException || e is java.net.ConnectException -> "No internet connection"
            e is java.net.SocketTimeoutException -> "The connection timed out"
            else -> e.message ?: e.javaClass.simpleName
        }
    }
}
