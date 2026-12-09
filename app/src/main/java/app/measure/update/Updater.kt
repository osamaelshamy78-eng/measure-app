package app.measure.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import app.measure.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks GitHub Releases for a newer build and installs it over the current one.
 * Android always asks the user to confirm the install; the new APK must be signed with
 * the same key, so a foreign APK cannot replace the app.
 */
class Updater(private val context: Context) {

    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(LATEST_RELEASE).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000
            c.readTimeout = 10_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            try {
                if (c.responseCode != 200) return@runCatching null
                parseLatestRelease(c.inputStream.bufferedReader().readText())
            } finally {
                c.disconnect()
            }
        }.getOrNull()?.takeIf { it.isNewerThan(BuildConfig.VERSION_CODE) }
    }

    /** Downloads the APK into the app's cache; null on failure. */
    suspend fun download(info: UpdateInfo): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "measure-${info.versionCode}.apk")
            val c = URL(info.apkUrl).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.instanceFollowRedirects = true
            try {
                if (c.responseCode != 200) return@runCatching null
                c.inputStream.use { input -> target.outputStream().use { input.copyTo(it) } }
            } finally {
                c.disconnect()
            }
            target
        }.getOrNull()
    }

    /** False until the user allows this app to install updates (Android 8+). */
    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private companion object {
        const val LATEST_RELEASE = "https://api.github.com/repos/osamaelshamy78-eng/measure-app/releases/latest"
    }
}
