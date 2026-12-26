package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The number and the profile, and the promise that neither is needed to read.
 */
class ProfileTest {

    private val repo: File = run {
        var d: File? = File(System.getProperty("user.dir")).absoluteFile
        var found = File(".").absoluteFile
        while (d != null) {
            if (File(d, "app/src/main/AndroidManifest.xml").isFile) { found = d; break }
            d = d.parentFile
        }
        found
    }

    @Test fun theNumberKeepsItsZeros() {
        assertEquals("No. 000001", Numbers.display(1))
        assertEquals("No. 000042", Numbers.display(42))
        assertEquals("No. 001000", Numbers.display(1000))
        assertEquals("No. 1234567", Numbers.display(1234567))
    }

    @Test fun thereIsNoNumberZero() {
        assertEquals("", Numbers.display(0))
        assertEquals("", Numbers.display(-5))
        assertFalse(Numbers.valid(0))
        assertTrue(Numbers.valid(Numbers.FIRST))
    }

    @Test fun aProfileNeedsANumberAndAName() {
        val good = Profile.fromValues(42, "Nour", "google")
        assertTrue(good != null)
        assertEquals(42, good!!.number)
        assertEquals("Nour", good.displayName)
        assertEquals("No. 000042", good.label)
        assertNull(Profile.fromValues(0, "Nour", "google"))
        assertNull(Profile.fromValues(7, "  ", "google"))
        assertNull(Profile.from("not json"))
    }

    @Test fun theEmailNeverBecomesPartOfTheProfile() {
        val p = Profile.fromValues(9, "Nour", "google")
        assertTrue(p != null)
        assertFalse(p.toString().contains("someone@example.com"))
        assertFalse(p.toString().contains("email"))
    }

    @Test fun noScreenAsksForAnAccount() {
        val dir = File(repo, "app/src/main/java/dev/noah/waqt")
        val screens = listOf("MainActivity.kt", "BookActivity.kt", "ReaderActivity.kt",
            "PlayerActivity.kt", "FilmActivity.kt")
        val asking = screens.filter { name ->
            val f = File(dir, name)
            f.isFile && f.readText().contains("Account.")
        }
        assertTrue("a screen now requires an account: $asking", asking.isEmpty())
    }
}
