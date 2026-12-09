package app.measure.update

import org.json.JSONException
import org.json.JSONObject

/** The newest published build: tag "v<versionCode>" with one .apk asset. */
data class UpdateInfo(val versionCode: Int, val versionName: String, val apkUrl: String) {
    fun isNewerThan(installed: Int): Boolean = versionCode > installed
}

/** Reads GitHub's "latest release" JSON; null if it is not a usable app release. */
fun parseLatestRelease(json: String): UpdateInfo? = try {
    val o = JSONObject(json)
    val code = o.optString("tag_name").removePrefix("v").toIntOrNull()
    val assets = o.optJSONArray("assets")
    val apk = (0 until (assets?.length() ?: 0))
        .map { assets!!.getJSONObject(it) }
        .firstOrNull { it.optString("name").endsWith(".apk") }
        ?.optString("browser_download_url")
        ?.takeIf { it.startsWith("https://github.com/") }
    if (code == null || apk == null) null else UpdateInfo(code, o.optString("name").ifBlank { "v$code" }, apk)
} catch (e: JSONException) {
    null
}
