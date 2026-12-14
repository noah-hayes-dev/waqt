set -e
mkdir -p app/src/main/java/dev/noah/waqt
cat > settings.gradle.kts <<'EOF'
pluginManagement {
repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
repositories { google(); mavenCentral() }
}
rootProject.name = "waqt"
include(":app")
EOF
cat > build.gradle.kts <<'EOF'
plugins {
id("com.android.application") version "8.5.2" apply false
kotlin("android") version "1.9.24" apply false
}
EOF
cat > gradle.properties <<'EOF'
org.gradle.jvmargs=-Xmx2g
android.useAndroidX=true
# Maven Central drops connections on these runners; retry instead of failing the build
systemProp.org.gradle.internal.repository.max.tentatives=6
systemProp.org.gradle.internal.repository.initial.backoff=500
EOF
cat > app/build.gradle.kts <<'EOF'
plugins {
id("com.android.application")
kotlin("android")
}
android {
namespace = "dev.noah.waqt"
compileSdk = 34
defaultConfig {
applicationId = "dev.noah.waqt"
minSdk = 26
targetSdk = 34
versionCode = 1
versionName = "0.5.0"
}
compileOptions {
sourceCompatibility = JavaVersion.VERSION_17
targetCompatibility = JavaVersion.VERSION_17
}
kotlinOptions { jvmTarget = "17" }
testOptions { unitTests.isReturnDefaultValues = true }
}
dependencies {
testImplementation("junit:junit:4.13.2")
}
EOFcp .github/AndroidManifest.xml app/src/main/AndroidManifest.xml && cat > /dev/null <<'EOF'






















EOF
cat > app/src/main/java/dev/noah/waqt/Store.kt <<'EOF'
package dev.noah.waqt

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Everything the daemon knows, on the device. The Gemini key lives here too. */
object Store {
private const val FILE = "waqt"
private fun p(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

fun key(c: Context): String = p(c).getString("key", "") ?: ""
fun setKey(c: Context, v: String) = p(c).edit().putString("key", v.trim()).apply()

fun notices(c: Context): List {
val raw = p(c).getString("notices", "[]") ?: "[]"
val arr = JSONArray(raw)
return (0 until arr.length()).map { arr.getJSONObject(it) }
}

fun addNotice(c: Context, pkg: String, title: String, text: String) {
val list = notices(c).toMutableList()
if (list.any { it.optString("text") == text && it.optString("title") == title }) return
list.add(0, JSONObject().apply {
put("pkg", pkg); put("title", title); put("text", text); put("at", System.currentTimeMillis())
put("parsed", Rules.describe(title + " " + text))
})
val keep = list.take(40)
val arr = JSONArray(); keep.forEach { arr.put(it) }
p(c).edit().putString("notices", arr.toString()).apply()
}

fun decision(c: Context): String = p(c).getString("decision", "") ?: ""
fun setDecision(c: Context, v: String) = p(c).edit().putString("decision", v).apply()
}
EOF
cat > app/src/main/java/dev/noah/waqt/Rules.kt <<'EOF'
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
EOF
cat > app/src/main/java/dev/noah/waqt/Prayers.kt <<'EOF'
package dev.noah.waqt

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
* The five times, computed on the device with the NOAA solar equations and the
* Egyptian authority's angles. No network, no key, no excuse for a wrong time.
* Pure, so a JVM test can hold it to the published values.
*/
object Prayers {
data class Times(val fajr: Int, val dhuhr: Int, val asr: Int, val maghrib: Int, val isha: Int)

private const val FAJR_ANGLE = 19.5
private const val ISHA_ANGLE = 17.5
private const val SUNRISE_ANGLE = 0.833

private fun rad(d: Double) = d * Math.PI / 180.0
private fun deg(r: Double) = r * 180.0 / Math.PI

private fun dayOfYear(y: Int, m: Int, d: Int): Int {
val cal = Calendar.getInstance()
cal.set(y, m - 1, d)
return cal.get(Calendar.DAY_OF_YEAR)
}

/** NOAA: equation of time in minutes, and solar declination in radians */
private fun solar(doy: Int): Pair<Double, Double> {
val g = 2.0 * Math.PI / 365.0 * (doy - 1)
val eq = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g)
- 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
val dec = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g)
- 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g)
- 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
return Pair(eq, dec)
}

/** minutes from solar noon to the moment the sun is at this altitude */
private fun offset(altitudeDeg: Double, lat: Double, dec: Double): Double? {
val c = (sin(rad(altitudeDeg)) - sin(rad(lat)) * sin(dec)) / (cos(rad(lat)) * cos(dec))
if (c > 1 || c < -1) return null
return 4.0 * deg(acos(c))
}

fun times(y: Int, m: Int, d: Int, lat: Double, lon: Double, tzOffsetMinutes: Int): Times? {
val doy = dayOfYear(y, m, d)
val (eq, dec) = solar(doy)
val noon = 720.0 - 4.0 * lon - eq + tzOffsetMinutes
val fajr = offset(-FAJR_ANGLE, lat, dec) ?: return null
val isha = offset(-ISHA_ANGLE, lat, dec) ?: return null
val rise = offset(-SUNRISE_ANGLE, lat, dec) ?: return null
val asrAlt = deg(kotlin.math.atan(1.0 / (1.0 + tan(abs(rad(lat) - dec)))))
val asr = offset(asrAlt, lat, dec) ?: return null
fun round(x: Double): Int = ((Math.round(x).toInt() % 1440) + 1440) % 1440
return Times(
fajr = round(noon - fajr),
dhuhr = round(noon),
asr = round(noon + asr),
maghrib = round(noon + rise),
isha = round(noon + isha),
)
}

fun offsetMinutes(now: Calendar): Int = now.timeZone.getOffset(now.timeInMillis) / 60000

fun forCalendar(now: Calendar, lat: Double, lon: Double): Times? = times(
now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH),
lat, lon, offsetMinutes(now)
)
}
EOF
cat > app/src/main/java/dev/noah/waqt/Speak.kt <<'EOF'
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
EOF
cat > app/src/main/java/dev/noah/waqt/Decider.kt <<'EOF'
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

fun pick(notices: List, nowMinuteOfDay: Int, alreadySaid: Set): Say? {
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
EOF
cat > app/src/main/java/dev/noah/waqt/Memory.kt <<'EOF'
package dev.noah.waqt

/**
* What it keeps, on the device: the things he told it and the things it noticed,
* in one list, newest first. Search is plain word overlap so it works with no
* network and no model; the model is an upgrade, not a requirement.
*/
object Memory {
data class Item(val text: String, val at: Long, val kind: String)

fun add(list: List, item: Item, keep: Int = 200): List {
val without = list.filterNot { it.text == item.text && it.kind == item.kind }
return (listOf(item) + without).take(keep)
}

fun search(list: List, query: String, limit: Int = 5): List {
val words = query.split(Regex("\\s+")).map { it.trim() }.filter { it.length > 2 }
if (words.isEmpty()) return emptyList()
return list.map { it to words.count { w -> it.text.contains(w, ignoreCase = true) } }
.filter { it.second > 0 }
.sortedByDescending { it.second }
.take(limit)
.map { it.first }
}
}
EOF
mkdir -p app/src/test/java/dev/noah/waqt
cat > app/src/test/java/dev/noah/waqt/PrayersTest.kt <<'EOF'
package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PrayersTest {
private val lat = 31.2001
private val lon = 29.9187

private fun check(y: Int, m: Int, d: Int, tz: Int, fajr: Int, dhuhr: Int, asr: Int, maghrib: Int, isha: Int, tol: Int = 3) {
val t = Prayers.times(y, m, d, lat, lon, tz)
assertNotNull("no times for $y-$m-$d", t)
val g = t!!
assertEquals("fajr", fajr.toDouble(), g.fajr.toDouble(), tol.toDouble())
assertEquals("dhuhr", dhuhr.toDouble(), g.dhuhr.toDouble(), tol.toDouble())
assertEquals("asr", asr.toDouble(), g.asr.toDouble(), tol.toDouble())
assertEquals("maghrib", maghrib.toDouble(), g.maghrib.toDouble(), tol.toDouble())
assertEquals("isha", isha.toDouble(), g.isha.toDouble(), tol.toDouble())
}

@Test fun winterDayInAlexandria() = check(2026, 12, 14, 120, 317, 715, 881, 1020, 1104)
@Test fun summerDayInAlexandria() = check(2027, 7, 15, 180, 262, 787, 1006, 1206, 1299)
@Test fun theDayTheClockGoesForward() = check(2027, 4, 30, 180, 282, 778, 997, 1179, 1264)
@Test fun theDayTheClockGoesBack() = check(2027, 10, 29, 120, 285, 705, 892, 1036, 1115)

@Test fun timesAreInOrderEveryDayOfAYear() {
val day = java.util.Calendar.getInstance()
day.set(2027, 0, 1, 12, 0, 0)
var checked = 0
for (i in 0 until 365) {
val t = Prayers.times(day.get(java.util.Calendar.YEAR), day.get(java.util.Calendar.MONTH) + 1,
day.get(java.util.Calendar.DAY_OF_MONTH), lat, lon, 120)
assertNotNull("missing times", t)
val g = t!!
assertEquals(true, g.fajr < g.dhuhr)
assertEquals(true, g.dhuhr < g.asr)
assertEquals(true, g.asr < g.maghrib)
assertEquals(true, g.maghrib < g.isha)
day.add(java.util.Calendar.DAY_OF_MONTH, 1)
checked++
}
assertEquals(365, checked)
}
}
EOF
cat > app/src/test/java/dev/noah/waqt/DeciderTest.kt <<'EOF'
package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeciderTest {
private fun n(title: String, parsed: String?) = Decider.Notice("uber", title, "text", parsed, 0L)

@Test fun speaksAboutSomethingTwoHoursOut() {
assertEquals(true, Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, emptySet()) != null)
}

@Test fun saysNothingAboutATimeThatHasGone() {
assertNull(Decider.pick(listOf(n("السواق", "09:00")), 13 * 60, emptySet()))
}

@Test fun saysNothingAboutTomorrowAfternoon() {
assertNull(Decider.pick(listOf(n("السواق", "18:00")), 9 * 60, emptySet()))
}

@Test fun neverSpeaksInTheQuietHours() {
assertNull(Decider.pick(listOf(n("السواق", "02:30")), 1 * 60, emptySet()))
assertNull(Decider.pick(listOf(n("السواق", "07:00")), 23 * 60 + 30, emptySet()))
}

@Test fun saysItOnce() {
val first = Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, emptySet())
assertEquals(true, first != null)
assertNull(Decider.pick(listOf(n("السواق", "14:30")), 13 * 60, setOf(first!!.key)))
}

@Test fun tomorrowMorningIsNotTonight() {
assertNull(Decider.pick(listOf(n("الفاتورة", "بكرة 07:00")), 23 * 60 - 1, emptySet()))
}
}
EOF
cat > app/src/test/java/dev/noah/waqt/MemoryTest.kt <<'EOF'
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
EOF
cat > app/src/test/java/dev/noah/waqt/SpeakTest.kt <<'EOF'
package dev.noah.waqt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeakTest {
@Test fun halfPastIsWenoss() = assertEquals("٧ ونص م", Speak.clock(19 * 60 + 30))
@Test fun quarterPastIsWenRub() = assertEquals("٥ وربع م", Speak.clock(17 * 60 + 15))
@Test fun quarterToIsEllaRub() = assertEquals("٧ إلا ربع ص", Speak.clock(6 * 60 + 45))
@Test fun plainHourHasNoMinutes() = assertEquals("٧ ص", Speak.clock(7 * 60))
@Test fun oddMinutesStayNumeric() = assertEquals("٧ و٢٣ م", Speak.clock(19 * 60 + 23))
@Test fun spanTalksLikeAPerson() {
assertEquals("دلوقتي", Speak.span(0))
assertEquals("٢٥ دقيقة", Speak.span(25))
assertEquals("ساعة", Speak.span(60))
assertEquals("ساعة ونص", Speak.span(90))
assertEquals("ساعتين", Speak.span(120))
}
@Test fun prayerNamesAreEgyptian() = assertEquals("المغرب", Speak.prayer("maghrib"))
@Test fun theSentenceAboutTheNextPrayer() =
assertEquals("فاضل ٤٠ دقيقة على المغرب", Speak.nextPrayer("maghrib", 40))

@Test fun oneMinuteBeforeMidnightTomorrowIsTomorrow() {
assertEquals(421, Speak.minutesUntil("بكرة 07:00", 23 * 60 + 59))
}
@Test fun oneMinuteAfterMidnightTodayIsToday() {
assertEquals(415, Speak.minutesUntil("النهاردة 07:00", 5))
}
@Test fun tomorrowJustAfterMidnightIsNearlyADayAway() {
assertEquals(1855, Speak.minutesUntil("بكرة 07:00", 5))
}
@Test fun twentyToIsEllaTalt() = assertEquals("٧ إلا تلت ص", Speak.clock(6 * 60 + 40))
@Test fun aBareTimeAlreadyGoneRollsToTomorrow() {
assertEquals(660, Speak.minutesUntil("07:00", 20 * 60))
}
@Test fun nothingToSayHasItsOwnQuietLine() = assertEquals("مفيش حاجة تستاهل دلوقتي", Speak.NOTHING)
@Test fun noTimeInTheNoticeMeansNoNumber() = assertNull(Speak.minutesUntil("الفاتورة وصلت", 600))
}
EOF
cat > app/src/main/java/dev/noah/waqt/NotifyListener.kt <<'EOF'
package dev.noah.waqt

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
* Reads what other apps put on his screen. NotificationListenerService, not
* AccessibilityService: this is the permission that exists for exactly this,
* it is revocable in one toggle, and it does not need to see his screen.
*/
class NotifyListener : NotificationListenerService() {
override fun onNotificationPosted(sbn: StatusBarNotification) {
val n = sbn.notification ?: return
if (sbn.packageName == packageName) return
if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
val ex = n.extras
val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()
?: ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
if (title.isBlank() && text.isBlank()) return
if (text.length < 3) return
Store.addNotice(this, sbn.packageName, title.take(120), text.take(400))
Watcher.poke(this)
}
}
EOF
cat > app/src/main/java/dev/noah/waqt/Bridge.kt <<'EOF'
package dev.noah.waqt

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
* The one place the phone talks to the thinking. The key is the user's own,
* pasted once and kept on the device; it is never in this file, the APK or
* the repo. Plain HttpURLConnection so the app carries no dependencies.
*/
object Bridge {
private const val MODEL = "gemini-3.8-flash"

fun ask(key: String, system: String, question: String): String {
val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent")
val conn = url.openConnection() as HttpURLConnection
conn.requestMethod = "POST"
conn.connectTimeout = 15000
conn.readTimeout = 30000
conn.doOutput = true
conn.setRequestProperty("content-type", "application/json")
conn.setRequestProperty("x-goog-api-key", key)
val body = JSONObject().apply {
put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
put("contents", JSONArray().put(JSONObject().apply {
put("role", "user")
put("parts", JSONArray().put(JSONObject().put("text", question)))
}))
put("generationConfig", JSONObject().put("temperature", 0.6).put("maxOutputTokens", 300))
}
conn.outputStream.use { it.write(body.toString().toByteArray()) }
val code = conn.responseCode
val stream = if (code in 200..299) conn.inputStream else conn.errorStream
val raw = stream?.bufferedReader()?.readText() ?: ""
if (code !in 200..299) throw IllegalStateException("HTTP $code ${raw.take(160)}")
val parts = JSONObject(raw).getJSONArray("candidates").getJSONObject(0)
.getJSONObject("content").getJSONArray("parts")
val sb = StringBuilder()
for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
return sb.toString().trim()
}
}
EOF
cat > app/src/main/java/dev/noah/waqt/Watcher.kt <<'EOF'
package dev.noah.waqt

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import java.util.Calendar

/**
* The loop. A foreground service with a visible, low-priority notification is
* the only way Android lets an app keep watching; there is no silent daemon.
* Every minute it looks at what came in, decides whether anything is worth
* interrupting him for, and says so once.
*/
class Watcher : Service() {
private val handler = Handler(Looper.getMainLooper())
private var seen = HashSet ()

override fun onBind(intent: Intent?): IBinder? = null

override fun onCreate() {
super.onCreate()
val nm = getSystemService(NotificationManager::class.java)
if (Build.VERSION.SDK_INT >= 26) {
nm.createNotificationChannel(NotificationChannel(CH_ID, "وقت شغال", NotificationManager.IMPORTANCE_LOW))
nm.createNotificationChannel(NotificationChannel(ALERT_ID, "وقت بيقولك", NotificationManager.IMPORTANCE_HIGH))
}
startForeground(1, base("بيقرا إشعاراتك ويستنى حاجة تستاهل"))
handler.postDelayed(::tick, 5000)
}

override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

private fun tick() {
try { decide() } catch (_: Throwable) {}
handler.postDelayed(::tick, 60000)
}

private fun decide() {
val now = Calendar.getInstance()
val notices = Store.notices(this).map {
Decider.Notice(
app = it.optString("pkg").substringAfterLast('.'),
title = it.optString("title"),
text = it.optString("text"),
parsed = it.optString("parsed").ifBlank { null },
at = it.optLong("at"),
)
}
val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
val say = Decider.pick(notices, minute, seen) ?: return
seen.add(say.key)
Store.setDecision(this, say.text)
alert(say.text)
}

private fun base(text: String): Notification =
Notification.Builder(this, CH_ID)
.setContentTitle("وقت")
.setContentText(text)
.setSmallIcon(android.R.drawable.ic_menu_recent_history)
.setOngoing(true)
.build()

private fun alert(text: String) {
val nm = getSystemService(NotificationManager::class.java)
nm.notify(2, Notification.Builder(this, ALERT_ID)
.setContentTitle("وقت شاف حاجة")
.setContentText(text)
.setStyle(Notification.BigTextStyle().bigText(text))
.setSmallIcon(android.R.drawable.ic_dialog_info)
.setAutoCancel(true)
.build())
}

companion object {
const val CH_ID = "waqt-run"
const val ALERT_ID = "waqt-alert"

fun start(c: Context) {
val i = Intent(c, Watcher::class.java)
if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
}

/** called from the listener: nothing to do yet, the loop picks it up */
fun poke(c: Context) {}
}
}
EOF
cat > app/src/main/java/dev/noah/waqt/MainActivity.kt <<'EOF'
package dev.noah.waqt

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.concurrent.thread

/**
* One screen: what it noticed, what it decided, and why. Everything it shows
* is read from what actually happened on the phone; nothing is a promise.
*/
class MainActivity : Activity() {
private lateinit var list: LinearLayout
private lateinit var status: TextView

override fun onCreate(savedInstanceState: Bundle?) {
super.onCreate(savedInstanceState)
Thread.setDefaultUncaughtExceptionHandler { _, e ->
Store.setDecision(this, "CRASH " + (e.message ?: e.toString()))
android.os.Process.killProcess(android.os.Process.myPid())
}
val root = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
setPadding(36, 48, 36, 36)
setBackgroundColor(0xFFF6F7F9.toInt())
}
root.addView(TextView(this).apply {
text = "وقت"
textSize = 26f
setTextColor(0xFF0B6B58.toInt())
})
status = TextView(this).apply {
textSize = 15f
setTextColor(0xFF444444.toInt())
setPadding(0, 12, 0, 18)
}
root.addView(status)

root.addView(button("افتح إذن قراءة الإشعارات") {
startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
})
root.addView(button("شغّل المراقبة") {
Watcher.start(this)
refresh()
})
root.addView(button("خلّي وقت يفكر في آخر حاجة") { think() })

val keyBox = EditText(this).apply {
hint = "مفتاح Gemini (مرة واحدة)"
inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
setText(Store.key(this@MainActivity))
textSize = 14f
}
root.addView(keyBox)
root.addView(button("احفظ المفتاح") {
Store.setKey(this, keyBox.text.toString())
refresh()
})

list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
val scroll = ScrollView(this).apply { addView(list) }
root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

setContentView(root)
refresh()
if (intent?.getBooleanExtra("autostart", false) == true) {
Watcher.start(this)
thread { Thread.sleep(1500); runOnUiThread { refresh() } }
}
}

private fun button(label: String, onTap: () -> Unit) = Button(this).apply {
text = label
textSize = 15f
setOnClickListener { onTap() }
}

private fun refresh() {
val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
status.text = buildString {
append(if (enabled) "بيقرا إشعاراتك." else "مش مقروش لسه: افتح الإذن من الزرار فوق.")
append("\n")
append(if (Store.key(this@MainActivity).isBlank()) "مفيش مفتاح، فالردود من القواعد بس." else "المفتاح متسجل على الجهاز.")
val d = Store.decision(this@MainActivity)
if (d.startsWith("CRASH")) append("\nاتقفل قبل كده: " + d)
else if (d.isNotBlank()) append("\nقرر: " + d)
}
status.setTextColor(if (Store.decision(this).startsWith("CRASH")) 0xFF8C1D18.toInt() else 0xFF444444.toInt())
list.removeAllViews()
val items = Store.notices(this)
if (items.isEmpty()) {
list.addView(TextView(this).apply {
text = "لسه مافيش إشعارات. أول ما واحد يوصل، هتلاقيه هنا."
textSize = 14f
setTextColor(0xFF777777.toInt())
setPadding(0, 12, 0, 0)
})
}
for (n in items.take(20)) {
list.addView(TextView(this).apply {
val parsed = n.optString("parsed", "")
text = (if (parsed.isBlank()) "" else "⏱ $parsed\n") +
n.optString("title") + " — " + n.optString("text") +
"\n" + n.optString("pkg").substringAfterLast('.')
textSize = 14f
setPadding(0, 14, 0, 14)
})
}
}

private fun think() {
val key = Store.key(this)
if (key.isBlank()) { status.text = "محتاج المفتاح الأول."; return }
val items = Store.notices(this).take(6).joinToString("\n") {
"- " + it.optString("title") + ": " + it.optString("text")
}
if (items.isBlank()) { status.text = "مفيش حاجة أفكر فيها."; return }
status.text = "بيفكر…"
thread {
val system = "You are Waqt, a companion on this person's phone. You are given the notifications it noticed. " +
"Say in two short sentences, in Egyptian Arabic, what matters and what he should do, using only what is in the list. " +
"No headings, no lists, no invention."
try {
val answer = Bridge.ask(key, system, items)
runOnUiThread {
Store.setDecision(this, answer.take(300))
refresh()
}
} catch (e: Throwable) {
runOnUiThread { status.text = "مش قادر أوصل: " + (e.message ?: "خطأ").take(120) }
}
}
}
}
EOF
ls -R app/src/main/java/dev/noah/waqt | head
