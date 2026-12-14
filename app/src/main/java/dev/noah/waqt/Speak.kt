package dev.noah.waqt

/**
* How it talks. Egyptian Arabic as people speak it in Alexandria, short, and
* times the way he says them: ٧ ونص, ٥ وربع, العصر. Nothing here is translated
* from English; the English is the second language, not the source.
*/
object Speak {
private const val AR = "٠١٢٣٤٥٦٧٨٩"

fun digits(n: Int): String = n.toString().map { AR[it - '0'] }.joinToString("")

/** 420 -> «٧», 450 -> «٧ ونص», 435 -> «٧ وربع», 465 -> «٧ إلا ربع» */
fun clock(minuteOfDay: Int): String {
val h24 = (minuteOfDay / 60) % 24
val m = minuteOfDay % 60
val base = if (h24 % 12 == 0) 12 else h24 % 12
val suffix = if (h24 < 12) " ص" else " م"

val part = when (m) {
0 -> ""
15 -> " وربع"
20 -> " وتلت"
30 -> " ونص"
40 -> " إلا تلت"
45 -> " إلا ربع"
5 -> " وخمسة"
10 -> " وعشرة"
else -> " و" + digits(m)
}
val hour = if (m == 40 || m == 45) (base % 12) + 1 else base; return digits(hour) + part + suffix
}

/** 25 -> «٢٥ دقيقة», 75 -> «ساعة وربع», 130 -> «ساعتين و١٠» */
fun span(minutes: Int): String {
if (minutes <= 0) return "دلوقتي"
if (minutes < 60) return digits(minutes) + " دقيقة"
val h = minutes / 60
val m = minutes % 60
val hours = when (h) {
1 -> "ساعة"
2 -> "ساعتين"
else -> digits(h) + " ساعات"
}
if (m == 0) return hours
val tail = when (m) {
15 -> "وربع"
20 -> "وتلت"
30 -> "ونص"
45 -> "إلا ربع"
else -> "و" + digits(m) + " دقيقة"
}
return hours + " " + tail
}

fun prayer(key: String): String = when (key) {
"fajr" -> "الفجر"
"dhuhr" -> "الظهر"
"asr" -> "العصر"
"maghrib" -> "المغرب"
"isha" -> "العشاء"
else -> key
}

/** the quiet line for when there is nothing worth saying */
const val NOTHING = "مفيش حاجة تستاهل دلوقتي"

fun nextPrayer(key: String, minutes: Int): String =
"فاضل " + span(minutes) + " على " + prayer(key)

/** minutes from now to the time in a parsed notice, honouring the day word */
fun minutesUntil(parsed: String, nowMinuteOfDay: Int): Int? {
val m = Regex("(\\d{1,2}):(\\d{2})").find(parsed) ?: return null
val at = m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
val tomorrow = parsed.contains("بكرة")
val today = parsed.contains("النهاردة")
return when {
tomorrow -> at + 1440 - nowMinuteOfDay
today -> at - nowMinuteOfDay
else -> {
val plain = at - nowMinuteOfDay
if (plain < 0) at + 1440 - nowMinuteOfDay else plain
}
}
}
}
