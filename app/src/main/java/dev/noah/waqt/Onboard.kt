package dev.noah.waqt

/**
* The first two minutes. Three steps, in the order that makes them possible: the
* notification access, then exact alarms if Android will allow it, then one alarm set.
* Pure, so the order and the wording can be tested without a phone.
*/
object Onboard {
const val NOTIFY = "notify"
const val EXACT = "exact"
const val ALARM = "alarm"

data class Step(val key: String, val title: String, val done: Boolean, val required: Boolean)

fun steps(notif: Boolean, exact: Boolean, alarm: Boolean) = listOf(
Step(NOTIFY, "افتح إذن قراءة الإشعارات", notif, true),
Step(EXACT, "اسمح بالمنبه المضبوط", exact, false),
Step(ALARM, "ظبّط أول منبه", alarm, true)
)

/** Exact alarms are best effort; notification access and one alarm are the deal. */
fun ready(notif: Boolean, alarm: Boolean): Boolean = notif && alarm

fun line(notif: Boolean, alarm: Boolean): String {
if (ready(notif, alarm)) return "خلصت، وقت شغال"
val missing = when {
!notif && !alarm -> "إذن الإشعارات ومنبه واحد"
!notif -> "إذن الإشعارات"
else -> "منبه واحد"
}
return "فاضل: " + missing
}
}
