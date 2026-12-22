package app.larder.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import app.larder.data.Item
import app.larder.data.Kind

/** Opens a file in whichever app handles it. */
fun openFile(ctx: Context, item: Item) {
    fun say(text: String) = Toast.makeText(ctx, text, Toast.LENGTH_LONG).show()
    // Android refuses installs started by an app without the install permission, and Play Protect blocks us if we have it.
    if (item.kind == Kind.Apk) return say("Larder can't install apps. Open this one from your browser's downloads.")
    if (!item.file.exists()) return say("That file has gone")
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(item.ext) ?: "*/*"
    try {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", item.file)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
    } catch (e: ActivityNotFoundException) {
        say("No app on this phone opens .${item.ext} files")
    } catch (e: IllegalArgumentException) {
        say("That file can't be opened from here")
    }
}
