package dev.noah.waqt

/**
* A real alarm, and the arithmetic behind it, kept pure so it can be tested with no
* phone, no key and no network: when the next ring is, what a snooze does, and what to
* say when Android refuses exact alarms.
*/
object Alarm {
const val SNOOZE_MINUTES = 9
const val EXACT = "exact"
const val INEXACT = "inexact"
const val REFUSED = "أندرويد مش سامح بالمنبه المضبوط، فهيرن في أقرب وقت ممكن وممكن يتأخر دقيقة"

/** Next occurrence of hour:minute in local wall-clock millis; tomorrow if it has gone. */
fun nextLocal(nowLocalMillis: Long, hour: Int, minute: Int): Long {
val dayMs = 86400000L
val dayStart = Math.floorDiv(nowLocalMillis, dayMs) * dayMs
val at = dayStart + (hour * 60L + minute) * 60000L
return if (at > nowLocalMillis) at else at + dayMs
}

/** The same answer, given real epoch millis and the zone offset in minutes. */
fun nextTrigger(nowMillis: Long, offsetMinutes: Int, hour: Int, minute: Int): Long {
val off = offsetMinutes * 60000L
return nextLocal(nowMillis + off, hour, minute) - off
}

fun snoozeAt(nowMillis: Long): Long = nowMillis + SNOOZE_MINUTES * 60000L

/** How the time reads on the alarm row: ٧ ص, ٥ وربع م. */
fun label(hour: Int, minute: Int): String = Speak.clock(hour * 60 + minute)

fun mode(exactAllowed: Boolean): String = if (exactAllowed) EXACT else INEXACT

/** What the screen must say when exact alarms were refused. Null when all is well. */
fun refusedLine(exactAllowed: Boolean): String? = if (exactAllowed) null else REFUSED

/** A reboot forgets the schedule; only an alarm that was on should come back. */
fun shouldRestore(on: Boolean): Boolean = on
}
