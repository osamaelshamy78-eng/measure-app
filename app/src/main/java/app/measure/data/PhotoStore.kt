package app.measure.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Photos with the sizes drawn on them, kept in the app's private storage. */
class PhotoStore(context: Context) {
    private val dir = File(context.filesDir, "photos")

    fun file(name: String) = File(dir, name)

    /** Null when the phone has no room for it; the measurement is still worth saving. */
    suspend fun save(photo: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            dir.mkdirs()
            val name = "${UUID.randomUUID()}.jpg"
            file(name).outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            name
        }.getOrNull()
    }

    suspend fun load(name: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { BitmapFactory.decodeFile(file(name).path) }.getOrNull()
    }

    suspend fun delete(name: String) = withContext(Dispatchers.IO) { file(name).delete() }
}
