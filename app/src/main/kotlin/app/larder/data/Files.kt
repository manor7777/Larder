package app.larder.data

import java.io.File
import java.util.Locale

/** Where a Drive file lives, and in which [account]. [team] is the shared drive it's in, if any, and [shared] is true when others can see it. [mime] matters because Google's own documents have no extension and can't be downloaded as they are. */
data class DriveRef(val id: String, val mime: String, val parent: String?, val link: String?, val account: String = "", val team: String? = null, val shared: Boolean = false)

/** Where a file in the recycle bin came from. [entry] is its own folder in the bin. */
data class Binned(val original: String, val deletedAt: Long, val entry: String)

/**
 * One file or folder, on the phone or on Drive. [added] is when it arrived on the phone (Unix seconds), which can be much later than
 * [modified]. [set] numbers groups of identical files.
 */
data class Item(
    val path: String, val name: String, val size: Long, val modified: Long, val isDir: Boolean = false, val added: Long = modified,
    val drive: DriveRef? = null, val binned: Binned? = null, val set: Int = 0,
) {
    val ext: String get() = if ('.' in name) name.substringAfterLast('.').lowercase(Locale.ROOT) else ""
    val kind: Kind get() = when {
        isDir -> Kind.Folder
        drive != null && drive.mime.startsWith("application/vnd.google-apps") -> Kind.Document
        else -> Kind.of(ext)
    }
    val file: File get() = File(path)
}

enum class SortBy(val label: String) { Date("Date"), Name("Name"), Size("Size"), Type("Type") }

data class Sort(val by: SortBy, val descending: Boolean) {
    /** Folders always come first; ties are settled by name. */
    fun apply(items: List<Item>): List<Item> {
        val key: Comparator<Item> = when (by) {
            SortBy.Date -> compareBy { it.added }
            SortBy.Name -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortBy.Size -> compareBy { it.size }
            SortBy.Type -> compareBy({ it.kind }, { it.ext })
        }
        return items.sortedWith(compareByDescending<Item> { it.isDir }.then(if (descending) key.reversed() else key).thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
}

enum class Kind {
    Folder, Image, Video, Audio, Document, Archive, Apk, Other;

    companion object {
        private val byExt: Map<String, Kind> = buildMap {
            fun put(k: Kind, list: String) = list.split(' ').forEach { put(it, k) }
            put(Image, "jpg jpeg png gif webp heic heif avif bmp svg dng")
            put(Video, "mp4 mkv webm mov avi 3gp m4v ts")
            put(Audio, "mp3 m4a flac ogg opus wav aac amr mid")
            put(Document, "pdf doc docx xls xlsx ppt pptx odt ods odp txt md rtf csv epub json xml html log")
            put(Archive, "zip rar 7z tar gz xz bz2 zst")
            put(Apk, "apk apks xapk apkm")
        }
        fun of(ext: String): Kind = byExt[ext] ?: Other
    }
}

object Files {
    fun item(f: File): Item {
        val isDir = f.isDirectory
        return Item(f.path, f.name, if (isDir) 0 else f.length(), f.lastModified() / 1000, isDir)
    }

    /** What's in a folder, or null if it can't be read (Android closes Android/data to every app). */
    fun list(dir: File, hidden: Boolean = false): List<Item>? = dir.listFiles()?.filter { hidden || !it.name.startsWith(".") }?.map(::item)

    /** Sizes the way Android's own settings show them: 1 GB = 1000 MB. */
    fun size(bytes: Long): String {
        if (bytes < 1000) return "$bytes B"
        var v = bytes / 1000.0
        val units = listOf("KB", "MB", "GB", "TB")
        var i = 0
        while (v >= 999.5 && i < units.lastIndex) { v /= 1000; i++ }
        return String.format(Locale.UK, if (v < 9.95 && i > 0) "%.1f %s" else "%.0f %s", v, units[i])
    }

    /** "Just now", "5 min ago", "3 hours ago", "Yesterday"..., from two Unix times in seconds. */
    fun ago(then: Long, now: Long): String {
        val s = (now - then).coerceAtLeast(0)
        fun n(v: Long, unit: String) = "$v $unit${if (v == 1L) "" else "s"} ago"
        return when {
            s < 60 -> "Just now"
            s < 3600 -> "${s / 60} min ago"
            s < 86_400 -> n(s / 3600, "hour")
            s < 7 * 86_400 -> n(s / 86_400, "day")
            s < 30 * 86_400L -> n(s / (7 * 86_400), "week")
            s < 365 * 86_400L -> n(s / (30 * 86_400L), "month")
            else -> n(s / (365 * 86_400L), "year")
        }
    }

    fun recentTitle(newCount: Int): String = when (newCount) {
        0 -> "Recent files"
        1 -> "1 new file"
        else -> "$newCount new files"
    }
}
