package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The chapter titles the source texts carry are raw data. These are the ones
 * that were actually on the book screen, and what they should read as.
 */
class TitlesTest {

    @Test
    fun aShoutingChapterNumberAndTitleLosesTheNumber() {
        assertEquals("The Mail", Titles.clean("CHAPTER II. The Mail", 2))
        assertEquals("Down the Rabbit-Hole", Titles.clean("CHAPTER I. Down the Rabbit-Hole", 1))
        assertEquals("The Night Shadows", Titles.clean("CHAPTER III. The Night Shadows", 3))
    }

    @Test
    fun aDoubleHyphenBecomesAColon() {
        assertEquals("Book the First: Recalled to Life",
            Titles.clean("Book the First--Recalled to Life", 1))
    }

    @Test
    fun aTitleWithNoWordsLeftFallsBackToItsNumber() {
        assertEquals("Chapter 2", Titles.clean("Chapter II.", 2))
        assertEquals("Chapter 7", Titles.clean("", 7))
        assertEquals("Chapter 4", Titles.clean("CHAPTER IV", 4))
    }

    @Test
    fun aTitleThatIsAlreadyCleanIsLeftAlone() {
        assertEquals("The Preparation", Titles.clean("The Preparation", 4))
        assertEquals("Loomings", Titles.clean("Loomings", 1))
    }
}
