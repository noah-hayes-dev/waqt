package dev.noah.waqt

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The app is two places and nothing else. These read the tree so what was taken out
 * stays out: no second activity, no prayer-time machinery, and no signing key in the
 * repository, because the keystore lives in an Actions secret.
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

    @Test fun oneActivityAndOnePermission() {
        val m = read("app/src/main/AndroidManifest.xml")
        assertTrue(m.contains(".MainActivity"))
        for (gone in listOf("BootReceiver", "NotifyListener", "RingActivity", "Watcher", "ShelfActivity")) {
            assertFalse("$gone is back in the manifest", m.contains(gone))
        }
        assertTrue(m.contains("android.permission.INTERNET"))
        assertFalse(m.contains("RECEIVE_BOOT_COMPLETED"))
        assertFalse(m.contains("BIND_NOTIFICATION_LISTENER_SERVICE"))
    }

    @Test fun theTwoPlacesAreTheSite() {
        val k = read("app/src/main/java/dev/noah/waqt/MainActivity.kt")
        assertTrue(k.contains("https://noah-hayes-dev.github.io/waqt/library/"))
        assertTrue(k.contains("https://noah-hayes-dev.github.io/waqt/films/"))
    }

    @Test fun nothingElseIsCompiledIn() {
        val src = File(repo, "app/src/main/java/dev/noah/waqt").listFiles()!!
            .map { it.name }.filter { it.endsWith(".kt") }.sorted()
        assertTrue("sources left: $src", src == listOf("MainActivity.kt"))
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
