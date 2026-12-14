package dev.noah.waqt

/**
* The model is optional. Everything Waqt does that matters happens on the phone with
* no network: the prayer times are computed here, the notices are parsed here, the
* decision comes from the rules, and the reminder is the loop. This object answers one
* question only - is the optional extra available? - and it never throws, so a phone
* with no key is a phone with no key, not a broken app.
*/
object Model {
const val OFF = "الموديل مش مستخدم، وكل حاجة شغالة على الجهاز"
const val ON = "الموديل متاح لو حبيت تسأله"

/** A key shorter than this is not a key; it is an empty box. */
private const val MIN = 12

fun usable(key: String): Boolean = key.trim().length >= MIN

fun status(key: String): String = if (usable(key)) ON else OFF

/** What to say when the model was asked and did not answer. Never a crash. */
fun failed(e: Throwable): String {
val why = (e.message ?: e.javaClass.simpleName).trim().take(80)
return "الموديل مش راضي يرد: " + why + " - باقي التطبيق شغال"
}
}
