package app.measure.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReleaseParserTest {
    private val release = """
        {"tag_name": "v105", "name": "0.1.105", "body": "Fixes",
         "assets": [
           {"name": "notes.txt", "browser_download_url": "https://github.com/o/r/releases/download/v105/notes.txt"},
           {"name": "measure-105.apk", "browser_download_url": "https://github.com/o/r/releases/download/v105/measure-105.apk"}
         ]}
    """.trimIndent()

    @Test fun readsVersionAndApkUrl() {
        val info = parseLatestRelease(release)!!
        assertEquals(105, info.versionCode)
        assertEquals("0.1.105", info.versionName)
        assertEquals("https://github.com/o/r/releases/download/v105/measure-105.apk", info.apkUrl)
    }

    @Test fun releaseWithoutApkIsIgnored() =
        assertNull(parseLatestRelease("""{"tag_name": "v9", "assets": []}"""))

    @Test fun tagThatIsNotAVersionIsIgnored() =
        assertNull(parseLatestRelease("""{"tag_name": "latest", "assets": [{"name": "a.apk", "browser_download_url": "https://x/a.apk"}]}"""))

    @Test fun apkMustComeFromGithubOverHttps() =
        assertNull(parseLatestRelease("""{"tag_name": "v9", "assets": [{"name": "a.apk", "browser_download_url": "http://evil.example/a.apk"}]}"""))

    @Test fun brokenJsonIsIgnored() = assertNull(parseLatestRelease("not json"))

    @Test fun onlyAHigherVersionIsAnUpdate() {
        val info = parseLatestRelease(release)!!
        assertTrue(info.isNewerThan(104))
        assertFalse(info.isNewerThan(105))
        assertFalse(info.isNewerThan(200))
    }
}
