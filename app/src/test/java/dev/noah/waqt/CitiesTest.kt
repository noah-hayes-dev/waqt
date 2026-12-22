package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class CitiesTest {
@Test fun theSameFortyEightAsThePage() {
assertEquals(48, Cities.ALL.size)
}

@Test fun everyCityIsSomewhereReal() {
for (c in Cities.ALL) {
assertTrue(c.ar.isNotEmpty())
assertTrue(c.lat in -90.0..90.0)
assertTrue(c.lon in -180.0..180.0)
assertTrue(TimeZone.getTimeZone(c.zone).id == c.zone)
}
}

@Test fun theDefaultIsAlexandria() {
assertEquals("alexandria", Cities.DEFAULT)
assertEquals("الإسكندرية", Cities.byId(Cities.DEFAULT).ar)
}

@Test fun anUnknownIdFallsBackRatherThanCrashing() {
assertEquals("alexandria", Cities.byId("nowhere").id)
}

@Test fun cairoIsTwoHoursAheadInWinterAndThreeInSummer() {
val c = Cities.byId("cairo")
val winter = 1766000000000L
val summer = 1784000000000L
assertEquals(120, Cities.offsetMinutes(c, winter))
assertEquals(180, Cities.offsetMinutes(c, summer))
}

@Test fun theAnglesFollowTheCity() {
assertEquals(19.5, Cities.fajrAngle(Cities.byId("alexandria")), 0.001)
assertEquals(18.5, Cities.fajrAngle(Cities.byId("makkah")), 0.001)
assertEquals(18.0, Cities.fajrAngle(Cities.byId("istanbul")), 0.001)
}
}
