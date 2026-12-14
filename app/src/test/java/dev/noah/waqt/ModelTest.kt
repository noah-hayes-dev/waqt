package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
@Test fun noKeyMeansOffAndSaysSo() {
assertFalse(Model.usable(""))
assertEquals(Model.OFF, Model.status(""))
}

@Test fun anEmptyLookingKeyIsStillNoKey() {
assertFalse(Model.usable("   "))
assertFalse(Model.usable("short"))
}

@Test fun aRealKeyTurnsItOn() {
val key = "AIzaSyD-1234567890abcdef"
assertTrue(Model.usable(key))
assertEquals(Model.ON, Model.status(key))
}

@Test fun aModelThatDoesNotAnswerIsAModelProblemNotACrash() {
val line = Model.failed(RuntimeException("timeout"))
assertTrue(line.startsWith("الموديل مش راضي يرد"))
assertTrue(line.contains("timeout"))
assertTrue(line.contains("باقي التطبيق شغال"))
}
}
