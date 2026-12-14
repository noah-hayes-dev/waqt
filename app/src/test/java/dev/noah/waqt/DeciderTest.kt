package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeciderTest {
private fun n(title: String, parsed: String?) = Decider.Notice("uber", title, "text", parsed, 0L)

@Test fun speaksAboutSomethingTwoHoursOut() {
assertEquals(true, Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, emptySet()) != null)
}

@Test fun saysNothingAboutATimeThatHasGone() {
assertNull(Decider.pick(listOf(n("السواق", "09:00")), 13 * 60, emptySet()))
}

@Test fun saysNothingAboutTomorrowAfternoon() {
assertNull(Decider.pick(listOf(n("السواق", "18:00")), 9 * 60, emptySet()))
}

@Test fun neverSpeaksInTheQuietHours() {
assertNull(Decider.pick(listOf(n("السواق", "02:30")), 1 * 60, emptySet()))
assertNull(Decider.pick(listOf(n("السواق", "07:00")), 23 * 60 + 30, emptySet()))
}

@Test fun saysItOnce() {
val first = Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, emptySet())
assertEquals(true, first != null)
assertNull(Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, setOf(first!!.key)))
}

@Test fun tomorrowMorningIsNotTonight() {
assertNull(Decider.pick(listOf(n("الفاتورة", "بكرة 07:00")), 23 * 60 - 1, emptySet()))
}
}
