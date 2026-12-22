package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardTest {
@Test fun theThreeStepsComeInOrder() {
val s = Onboard.steps(false, false, false)
assertEquals(3, s.size)
assertEquals(Onboard.NOTIFY, s[0].key)
assertEquals(Onboard.EXACT, s[1].key)
assertEquals(Onboard.ALARM, s[2].key)
}

@Test fun exactAlarmsAreNotRequired() {
val s = Onboard.steps(true, false, true)
assertEquals(1, s.count { !it.done })
assertFalse(s[1].required)
}

@Test fun notificationAndOneAlarmAreTheDeal() {
assertFalse(Onboard.ready(false, true))
assertFalse(Onboard.ready(true, false))
assertTrue(Onboard.ready(true, true))
}

@Test fun theLineSaysWhatIsMissing() {
assertEquals("فاضل: إذن الإشعارات", Onboard.line(false, true))
assertEquals("فاضل: منبه واحد", Onboard.line(true, false))
assertEquals("فاضل: إذن الإشعارات ومنبه واحد", Onboard.line(false, false))
assertEquals("خلصت، وقت شغال", Onboard.line(true, true))
}
}
