package dev.noah.waqt

/**
* Whether to speak, and what to say. Pure: given what was noticed and the time
* now, either a sentence worth reading or nothing. It never speaks between
* 23:00 and 06:00, never twice about the same thing, and never about a time
* that has already gone or is more than two hours away.
*/
object Decider {
data class Notice(val app: String, val title: String, val text: String, val parsed: String?, val at: Long)
data class Say(val key: String, val text: String)

const val QUIET_FROM = 23 * 60
const val QUIET_TO = 6 * 60
const val HORIZON_MINUTES = 120

fun quiet(minuteOfDay: Int): Boolean = minuteOfDay >= QUIET_FROM || minuteOfDay < QUIET_TO

private fun minutesOf(parsed: String): Int? {
val m = Regex("(\\d{2}):(\\d{2})").find(parsed) ?: return null
return m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
}

fun pick(notices: List<Notice>, nowMinuteOfDay: Int, alreadySaid: Set<String>): Say? {
if (quiet(nowMinuteOfDay)) return null
for (n in notices) {
val parsed = n.parsed ?: continue
val delta = Speak.minutesUntil(parsed, nowMinuteOfDay) ?: continue
if (delta < 0 || delta > HORIZON_MINUTES) continue
val key = n.app + "|" + n.title + "|" + parsed
if (alreadySaid.contains(key)) continue
return Say(key, n.title + " " + Speak.span(delta) + " · " + n.text.take(80))
}
return null
}
}
