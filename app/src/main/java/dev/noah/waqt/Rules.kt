package dev.noah.waqt

import java.util.Calendar
import java.util.Locale

/**
* The cheap half of the thinking: what a notification says about time, in
* Egyptian Arabic and English. No network, no model, runs on every notice.
*/
object Rules {
private val arDigits = mapOf('٠' to '0','١' to '1','٢' to '2','٣' to '3','٤' to '4','٥' to '5','٦' to '6','٧' to '7','٨' to '8','٩' to '9')

fun latin(s: String): String {
val sb = StringBuilder()
for (ch in s) sb.append(arDigits[ch] ?: ch)
return sb.toString()
}

private val tomorrow = Regex("بكرة|بكره|غدا|غداً|tomorrow", RegexOption.IGNORE_CASE)
private val today = Regex("النهاردة|النهارده|today", RegexOption.IGNORE_CASE)
private val clock = Regex("(?:الساعة|الساعه|at|@)\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(ص|م|am|pm)?", RegexOption.IGNORE_CASE)
private val bare = Regex("\\b(\\d{1,2}):(\\d{2})\\b")
private val pmWord = Regex("(بعد الظهر|بالليل|العصر|مساء|pm|evening)", RegexOption.IGNORE_CASE)

/** "بكرة الساعة ٧ ونص" -> a human line the screen can show, or null. */
fun describe(text: String): String? {
val t = latin(text)
val m = clock.find(t) ?: bare.find(t) ?: return null
val h = m.groupValues[1].toIntOrNull() ?: return null
if (h > 23) return null
val min = (m.groupValues.getOrNull(2) ?: "").toIntOrNull() ?: 0
val suffix = (m.groupValues.getOrNull(3) ?: "").lowercase(Locale.ROOT)
var hour = h
if (suffix == "م" || suffix == "pm") { if (hour < 12) hour += 12 }
else if (suffix == "ص" || suffix == "am") { if (hour == 12) hour = 0 }
else if (pmWord.containsMatchIn(t) && hour < 12) hour += 12
val day = when {
tomorrow.containsMatchIn(t) -> "بكرة"
today.containsMatchIn(t) -> "النهاردة"
else -> ""
}
val label = String.format(Locale.ROOT, "%02d:%02d", hour, min)
return (day + " " + label).trim()
}

/** A notice worth interrupting him for: it names a time inside the next two hours. */
fun urgent(parsed: String?, now: Calendar): Boolean {
if (parsed == null) return false
val m = Regex("(\\d{2}):(\\d{2})").find(parsed) ?: return false
val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
val then = (now.clone() as Calendar).apply {
set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, mi); set(Calendar.SECOND, 0)
if (parsed.contains("بكرة")) add(Calendar.DAY_OF_MONTH, 1)
}
val diff = then.timeInMillis - now.timeInMillis
return diff in 0..(2 * 60 * 60 * 1000)
}
}
