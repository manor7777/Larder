package app.larder.platform

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import app.larder.data.Item
import app.larder.data.Kind
import java.io.File

fun say(ctx: Context, text: String) = Toast.makeText(ctx, text, Toast.LENGTH_LONG).show()

private fun mime(ext: String) = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase())
private fun uri(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)

/** Opens a file in whichever app handles it. */
fun openFile(ctx: Context, item: Item) {
    // Android refuses installs started by an app without the install permission.
    if (item.kind == Kind.Apk) return say(ctx, "Larder can't install apps. Open this one from your browser's downloads.")
    if (!item.file.exists()) return say(ctx, "That file has gone")
    // A Drive file opens as a temporary copy, so changes to it would be lost.
    val write = if (item.path.startsWith(ctx.cacheDir.path)) 0 else Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri(ctx, item.file), mime(item.ext) ?: "*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or write))
    } catch (e: ActivityNotFoundException) {
        say(ctx, if (item.ext.isEmpty()) "No app on this phone opens this file" else "No app on this phone opens .${item.ext} files")
    } catch (e: IllegalArgumentException) {
        say(ctx, "That file can't be opened from here")
    }
}

fun openWeb(ctx: Context, url: String) = try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: ActivityNotFoundException) { say(ctx, "No browser found") }

fun shareFiles(ctx: Context, files: List<File>) {
    try {
        val uris = files.map { uri(ctx, it) }
        val types = files.map { mime(it.extension) ?: "application/octet-stream" }.distinct()
        val type = types.singleOrNull() ?: types.map { it.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" } ?: "*/*"
        val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]) else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        i.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        ctx.startActivity(Intent.createChooser(i, null))
    } catch (e: IllegalArgumentException) {
        say(ctx, "Those files can't be shared from here")
    } catch (e: RuntimeException) { // thousands of files don't fit in one request
        say(ctx, "That's too many files to share at once. Zip them first")
    }
}
