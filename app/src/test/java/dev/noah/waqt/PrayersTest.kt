package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PrayersTest {
private val lat = 31.2001
private val lon = 29.9187

private fun check(y: Int, m: Int, d: Int, tz: Int, fajr: Int, dhuhr: Int, asr: Int, maghrib: Int, isha: Int, tol: Int = 3) {
val t = Prayers.times(y, m, d, lat, lon, tz)
assertNotNull("no times for $y-$m-$d", t)
val g = t!!
assertEquals("fajr", fajr.toDouble(), g.fajr.toDouble(), tol.toDouble())
assertEquals("dhuhr", dhuhr.toDouble(), g.dhuhr.toDouble(), tol.toDouble())
assertEquals("asr", asr.toDouble(), g.asr.toDouble(), tol.toDouble())
assertEquals("maghrib", maghrib.toDouble(), g.maghrib.toDouble(), tol.toDouble())
assertEquals("isha", isha.toDouble(), g.isha.toDouble(), tol.toDouble())
}

@Test fun winterDayInAlexandria() = check(2026, 12, 14, 120, 317, 715, 881, 1020, 1104)
@Test fun summerDayInAlexandria() = check(2027, 7, 15, 180, 262, 787, 1006, 1206, 1299)
@Test fun theDayTheClockGoesForward() = check(2027, 4, 30, 180, 282, 778, 997, 1179, 1264)
@Test fun theDayTheClockGoesBack() = check(2027, 10, 29, 120, 285, 705, 892, 1036, 1115)

@Test fun timesAreInOrderEveryDayOfAYear() {
val day = java.util.Calendar.getInstance()
day.set(2027, 0, 1, 12, 0, 0)
var checked = 0
for (i in 0 until 365) {
val t = Prayers.times(day.get(java.util.Calendar.YEAR), day.get(java.util.Calendar.MONTH) + 1,
day.get(java.util.Calendar.DAY_OF_MONTH), lat, lon, 120)
assertNotNull("missing times", t)
val g = t!!
assertEquals(true, g.fajr < g.dhuhr)
assertEquals(true, g.dhuhr < g.asr)
assertEquals(true, g.asr < g.maghrib)
assertEquals(true, g.maghrib < g.isha)
day.add(java.util.Calendar.DAY_OF_MONTH, 1)
checked++
}
assertEquals(365, checked)
}
}
