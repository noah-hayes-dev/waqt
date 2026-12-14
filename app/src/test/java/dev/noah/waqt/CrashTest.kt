package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashTest {
@Test fun aCrashLineNamesTheFailure() {
val line = Crash.line(IllegalStateException("boom"))
assertTrue(line.startsWith("CRASH "))
assertTrue(line.contains("IllegalStateException"))
assertTrue(line.contains("boom"))
}

@Test fun aCrashWithNoMessageStillSaysWhatItWas() {
assertEquals("CRASH IllegalStateException", Crash.line(IllegalStateException()))
}

@Test fun aLongMessageIsCut() {
val line = Crash.line(RuntimeException("x".repeat(500)))
assertTrue(line.length <= "CRASH RuntimeException: ".length + 200)
}

@Test fun onlyACrashLineCountsAsOne() {
assertTrue(Crash.isCrash(Crash.line(RuntimeException("boom"))))
assertFalse(Crash.isCrash("فاضل ٤٠ دقيقة على المغرب"))
}
}
