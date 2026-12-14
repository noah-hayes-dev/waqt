package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
* The whole journey with no key and no network: a notice is parsed, a decision is made,
* the reminder fires once, and the day boundary holds. Nothing here touches Bridge.
*/
class NoKeyTest {
private val noKey = ""
private fun n(title: String, parsed: String?) = Decider.Notice("whatsapp", title, "text", parsed, 0L)

@Test fun parsesATimeWithNoKey() {
assertEquals("بكرة 07:00", Rules.describe("فاتورة النت بكرة ٧:٠٠"))
}

@Test fun decidesFromTheRulesWithNoKey() {
assertFalse(Model.usable(noKey))
val say = Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, emptySet())
assertTrue(say != null)
assertTrue(say!!.text.contains("السواق"))
}

@Test fun theReminderFiresOnceWithNoKey() {
val first = Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, emptySet())
assertTrue(first != null)
assertNull(Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, setOf(first!!.key)))
}

@Test fun midnightRolloverHoldsWithNoKey() {
assertEquals(421, Speak.minutesUntil("بكرة 07:00", 23 * 60 + 59))
}

@Test fun staysQuietAtMidnightWithNoKey() {
assertTrue(Decider.quiet(23 * 60 + 59))
assertNull(Decider.pick(listOf(n("السواق", "07:00")), 23 * 60 + 59, emptySet()))
}
}
