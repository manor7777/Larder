package app.larder.data

import android.app.usage.StorageStatsManager
import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import java.io.File

enum class Category(val title: String, internal val where: String?) {
    Images("Images", "${FileColumns.MEDIA_TYPE}=${FileColumns.MEDIA_TYPE_IMAGE}"),
    Videos("Videos", "${FileColumns.MEDIA_TYPE}=${FileColumns.MEDIA_TYPE_VIDEO}"),
    Audio("Audio", "${FileColumns.MEDIA_TYPE}=${FileColumns.MEDIA_TYPE_AUDIO}"),
    Documents("Documents", "(${FileColumns.MEDIA_TYPE}=${FileColumns.MEDIA_TYPE_DOCUMENT} OR ${FileColumns.MIME_TYPE} LIKE 'text/%')"),
    /** The Download folder itself, not a search. */
    Downloads("Downloads", null),
    Apks("APKs", "${FileColumns.DATA} LIKE '%.apk'"),
}

data class Volume(val name: String, val path: String, val used: Long, val total: Long, val internal: Boolean)

/** Reads the phone's storage. Lists come from Android's own media index, which keeps itself current. Call off the main thread. */
class Library(private val ctx: Context) {
    val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)

    // Android/media stays in: WhatsApp and others keep real pictures there.
    private val visible = "${FileColumns.MIME_TYPE} IS NOT NULL AND ${FileColumns.DATA} NOT LIKE '%/Android/data/%' " +
        "AND ${FileColumns.DATA} NOT LIKE '%/Android/obb/%' AND ${FileColumns.DATA} NOT LIKE '%/.%'"

    fun recent(limit: Int = 30): List<Item> = query(visible, limit)

    fun category(c: Category): List<Item> = c.where?.let { query("$visible AND $it") } ?: Files.list(downloads).orEmpty().sortedByDescending { it.modified }

    val downloads: File get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

    fun volumes(): List<Volume> = ctx.getSystemService(StorageManager::class.java).storageVolumes.mapNotNull { v ->
        val dir = v.directory ?: return@mapNotNull null
        runCatching {
            if (v.isPrimary) {
                // The size on the box (256 GB), as in Android's settings, not just the part left after the system.
                val s = ctx.getSystemService(StorageStatsManager::class.java)
                val total = s.getTotalBytes(StorageManager.UUID_DEFAULT)
                Volume("Internal storage", dir.path, total - s.getFreeBytes(StorageManager.UUID_DEFAULT), total, true)
            } else StatFs(dir.path).let { Volume(v.getDescription(ctx), dir.path, it.totalBytes - it.availableBytes, it.totalBytes, false) }
        }.getOrNull()
    }

    private fun query(where: String, limit: Int? = null): List<Item> {
        val columns = arrayOf(FileColumns.DATA, FileColumns.SIZE, FileColumns.DATE_MODIFIED, FileColumns.DATE_ADDED)
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, where)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${FileColumns.DATE_ADDED} DESC, ${FileColumns._ID} DESC")
            limit?.let { putInt(ContentResolver.QUERY_ARG_LIMIT, it) }
        }
        val out = ArrayList<Item>()
        ctx.contentResolver.query(uri, columns, args, null)?.use { c ->
            while (c.moveToNext()) {
                val path = c.getString(0) ?: continue
                out += Item(path, path.substringAfterLast('/'), c.getLong(1), c.getLong(2), added = c.getLong(3))
            }
        }
        return out
    }
}
