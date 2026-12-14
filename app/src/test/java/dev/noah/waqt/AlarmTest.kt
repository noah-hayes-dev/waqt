package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmTest {
private val hour = 3600000L
private val minute = 60000L

@Test fun ringsTodayWhenTheTimeIsStillAhead() {
val now = 8 * hour
assertEquals(9 * hour, Alarm.nextLocal(now, 9, 0))
}

@Test fun rollsToTomorrowWhenTheTimeHasGone() {
val now = 10 * hour
assertEquals(24 * hour + 9 * hour, Alarm.nextLocal(now, 9, 0))
}

@Test fun rollsToTomorrowWhenItIsExactlyNow() {
val now = 9 * hour
assertEquals(24 * hour + 9 * hour, Alarm.nextLocal(now, 9, 0))
}

@Test fun snoozeIsNineMinutes() {
assertEquals(9 * minute, Alarm.snoozeAt(0L))
}

@Test fun theZoneOffsetIsHonoured() {
// 09:00 local in a +02:00 zone is 07:00 UTC.
val nowUtc = 5 * hour
val at = Alarm.nextTrigger(nowUtc, 120, 9, 0)
assertEquals(7 * hour, at)
}

@Test fun theLabelSpeaksEgyptian() {
assertEquals("٧ ص", Alarm.label(7, 0))
assertEquals("٥ وربع م", Alarm.label(17, 15))
}

@Test fun exactWhenAndroidAllowsIt() {
assertEquals(Alarm.EXACT, Alarm.mode(true))
assertNull(Alarm.refusedLine(true))
}

@Test fun inexactWhenAndroidRefuses() {
assertEquals(Alarm.INEXACT, Alarm.mode(false))
val line = Alarm.refusedLine(false)
assertTrue(line != null)
assertTrue(line!!.contains("أندرويد"))
}

@Test fun aRefusedAlarmStillRings() {
assertEquals(Alarm.INEXACT, Alarm.mode(false))
assertTrue(Alarm.nextLocal(0L, 7, 0) > 0L)
}

@Test fun aRebootRestoresOnlyWhatWasOn() {
assertTrue(Alarm.shouldRestore(true))
assertFalse(Alarm.shouldRestore(false))
}
}
