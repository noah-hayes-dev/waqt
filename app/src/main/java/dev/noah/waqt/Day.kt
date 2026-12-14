package dev.noah.waqt

/** His day, in the order it happens, in the words he uses. Pure. */
object Day {
val ORDER = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

fun lines(t: Prayers.Times): List<String> = listOf(
Speak.prayer("fajr") + " " + Speak.clock(t.fajr),
Speak.prayer("dhuhr") + " " + Speak.clock(t.dhuhr),
Speak.prayer("asr") + " " + Speak.clock(t.asr),
Speak.prayer("maghrib") + " " + Speak.clock(t.maghrib),
Speak.prayer("isha") + " " + Speak.clock(t.isha),
)

/** The prayer still ahead at this minute of the day, or null after isha. */
fun next(t: Prayers.Times, nowMinuteOfDay: Int): Pair<String, Int>? {
val all = listOf("fajr" to t.fajr, "dhuhr" to t.dhuhr, "asr" to t.asr, "maghrib" to t.maghrib, "isha" to t.isha)
return all.firstOrNull { it.second > nowMinuteOfDay }
}
}
