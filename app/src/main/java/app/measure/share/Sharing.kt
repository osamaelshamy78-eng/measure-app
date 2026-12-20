package app.measure.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Opens Android's share sheet (WhatsApp, e-mail, print...). Nothing is uploaded by the app itself. */
object Sharing {
    /** A place for a file that is about to be shared; older ones are removed. */
    fun newFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val dayAgo = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        dir.listFiles()?.filter { it.lastModified() < dayAgo }?.forEach { it.delete() }
        return File(dir, name)
    }

    fun send(context: Context, file: File, mime: String, text: String? = null) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        text?.let { intent.putExtra(Intent.EXTRA_TEXT, it) }
        intent.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(intent, null))
    }

    fun sendText(context: Context, text: String) {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
    }

    /** Keeps letters of any language and digits, so the file name survives every app. */
    fun fileName(title: String, ext: String): String =
        title.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("").trim('_').take(40).ifEmpty { "measure" } + "." + ext
}
