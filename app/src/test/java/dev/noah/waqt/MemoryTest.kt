package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Test

class MemoryTest {
@Test fun keepsTheNewestFirst() {
val list = Memory.add(Memory.add(emptyList(), Memory.Item("الشغل بيبدأ ٨", 1, "told")), Memory.Item("فاتورة النت", 2, "told"))
assertEquals("فاتورة النت", list[0].text)
}

@Test fun doesNotKeepTheSameThingTwice() {
val once = Memory.add(emptyList(), Memory.Item("الشغل بيبدأ ٨", 1, "told"))
assertEquals(1, Memory.add(once, Memory.Item("الشغل بيبدأ ٨", 5, "told")).size)
}

@Test fun findsWhatHeToldItByWord() {
val list = Memory.add(emptyList(), Memory.Item("الجامع بيأذن قبل الحساب بثلاث دقايق", 1, "told"))
assertEquals(1, Memory.search(list, "الجامع").size)
assertEquals(0, Memory.search(list, "السواق").size)
}

@Test fun keepsItsBoundedSize() {
var list = emptyList<Memory.Item>()
for (i in 0 until 250) list = Memory.add(list, Memory.Item("item $i", i.toLong(), "notice"))
assertEquals(200, list.size)
}
}
