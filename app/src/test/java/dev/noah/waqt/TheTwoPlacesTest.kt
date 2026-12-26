package dev.noah.waqt

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The app is native, and these read the tree so it stays that way: no web view,
 * two screens and one permission, a bundled manifest of the books, and no
 * signing key in the repository.
 */
class TheTwoPlacesTest {

    private val repo: File = run {
        var d: File? = File(System.getProperty("user.dir")).absoluteFile
        var found = File(".").absoluteFile
        while (d != null) {
            if (File(d, "app/src/main/AndroidManifest.xml").isFile) { found = d; break }
            d = d.parentFile
        }
        found
    }

    private fun read(path: String) = File(repo, path).readText()

    private fun sources(): List<File> =
        File(repo, "app/src/main/java/dev/noah/waqt").listFiles()!!.filter { it.name.endsWith(".kt") }

    @Test fun nothingRendersAWebPage() {
        val guilty = sources().filter {
            val t = it.readText()
            t.contains("WebView") || t.contains("loadUrl") || t.contains("WebViewClient")
        }.map { it.name }
        assertTrue("web rendering is back in: $guilty", guilty.isEmpty())
    }

    @Test fun twoScreensAndOnePermission() {
        val m = read("app/src/main/AndroidManifest.xml")
        assertTrue(m.contains(".MainActivity"))
        assertTrue(m.contains(".BookActivity"))
        assertTrue(m.contains(".ReaderActivity"))
        assertTrue(m.contains(".PlayerActivity"))
        assertTrue(m.contains(".PlayerService"))
        assertTrue(m.contains(".FilmActivity"))
        assertTrue(m.contains("mediaPlayback"))
        assertTrue(m.contains("android.permission.INTERNET"))
        for (gone in listOf("BootReceiver", "NotifyListener", "RingActivity", "Watcher", "ShelfActivity")) {
            assertFalse("$gone is back in the manifest", m.contains(gone))
        }
        assertFalse(m.contains("RECEIVE_BOOT_COMPLETED"))
        assertFalse(m.contains("BIND_NOTIFICATION_LISTENER_SERVICE"))
    }

    @Test fun theBooksShipWithTheApp() {
        val json = read("app/src/main/assets/books.json")
        val slugs = Regex("\"slug\":").findAll(json).count()
        assertTrue("bundled manifest holds $slugs books", slugs >= 53)
        assertTrue(json.contains("a-christmas-carol"))
    }

    @Test fun noKeystoreInTheTree() {
        val bad = mutableListOf<String>()
        repo.walkTopDown().onEnter { it.name != ".git" && it.name != "build" }.forEach {
            if (it.isFile && (it.name.endsWith(".p12") || it.name.endsWith(".jks") || it.name.endsWith(".keystore"))) {
                bad.add(it.relativeTo(repo).path)
            }
        }
        assertTrue("keystore files in the tree: $bad", bad.isEmpty())
    }
}
