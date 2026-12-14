package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeakTest {
@Test fun halfPastIsWenoss() = assertEquals("٧ ونص م", Speak.clock(19 * 60 + 30))
@Test fun quarterPastIsWenRub() = assertEquals("٥ وربع م", Speak.clock(17 * 60 + 15))
@Test fun quarterToIsEllaRub() = assertEquals("٧ إلا ربع ص", Speak.clock(6 * 60 + 45))
@Test fun plainHourHasNoMinutes() = assertEquals("٧ ص", Speak.clock(7 * 60))
@Test fun oddMinutesStayNumeric() = assertEquals("٧ و٢٣ م", Speak.clock(19 * 60 + 23))
@Test fun spanTalksLikeAPerson() {
assertEquals("دلوقتي", Speak.span(0))
assertEquals("٢٥ دقيقة", Speak.span(25))
assertEquals("ساعة", Speak.span(60))
assertEquals("ساعة ونص", Speak.span(90))
assertEquals("ساعتين", Speak.span(120))
}
@Test fun prayerNamesAreEgyptian() = assertEquals("المغرب", Speak.prayer("maghrib"))
@Test fun theSentenceAboutTheNextPrayer() =
assertEquals("فاضل ٤٠ دقيقة على المغرب", Speak.nextPrayer("maghrib", 40))

@Test fun oneMinuteBeforeMidnightTomorrowIsTomorrow() {
assertEquals(421, Speak.minutesUntil("بكرة 07:00", 23 * 60 + 59))
}
@Test fun oneMinuteAfterMidnightTodayIsToday() {
assertEquals(415, Speak.minutesUntil("النهاردة 07:00", 5))
}
@Test fun tomorrowJustAfterMidnightIsNearlyADayAway() {
assertEquals(1855, Speak.minutesUntil("بكرة 07:00", 5))
}
@Test fun twentyToIsEllaTalt() = assertEquals("٧ إلا تلت ص", Speak.clock(6 * 60 + 40))
@Test fun aBareTimeAlreadyGoneRollsToTomorrow() {
assertEquals(660, Speak.minutesUntil("07:00", 20 * 60))
}
@Test fun nothingToSayHasItsOwnQuietLine() = assertEquals("مفيش حاجة تستاهل دلوقتي", Speak.NOTHING)
@Test fun noTimeInTheNoticeMeansNoNumber() = assertNull(Speak.minutesUntil("الفاتورة وصلت", 600))
}
