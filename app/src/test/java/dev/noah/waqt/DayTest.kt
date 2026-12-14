package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayTest {
private val times = Prayers.Times(fajr = 5 * 60, dhuhr = 12 * 60, asr = 15 * 60 + 20, maghrib = 17 * 60 + 45, isha = 19 * 60 + 10)

@Test fun theDayReadsInOrder() {
val lines = Day.lines(times)
assertEquals(5, lines.size)
assertEquals("الفجر ٥ ص", lines[0])
assertEquals("العصر ٣ وتلت م", lines[2])
}

@Test fun theNextPrayerIsTheOneStillAhead() {
val next = Day.next(times, 13 * 60)
assertEquals("asr", next!!.first)
assertEquals(15 * 60 + 20, next.second)
}

@Test fun nothingIsLeftAfterIsha() {
assertNull(Day.next(times, 20 * 60))
}
}
