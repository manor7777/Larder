package app.larder.data

import java.io.File
import java.util.Locale

/** One file or folder. [added] is when it arrived on the phone (Unix seconds), which can be much later than [modified]. */
data class Item(val path: String, val name: String, val size: Long, val modified: Long, val isDir: Boolean = false, val added: Long = modified) {
    val ext: String get() = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val kind: Kind get() = if (isDir) Kind.Folder else Kind.of(ext)
    val file: File get() = File(path)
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
    /** Folders first, then by name, ignoring case. */
    val byName: Comparator<Item> = compareByDescending<Item> { it.isDir }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }

    /** What's in a folder, or null if it can't be read (Android closes Android/data to every app). Hidden files are left out. */
    fun list(dir: File): List<Item>? = dir.listFiles()?.filterNot { it.name.startsWith(".") }?.map {
        val isDir = it.isDirectory
        Item(it.path, it.name, if (isDir) 0 else it.length(), it.lastModified() / 1000, isDir)
    }?.sortedWith(byName)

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
