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

fun notices(c: Context): List<JSONObject> {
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

fun alarmOn(c: Context): Boolean = p(c).getBoolean("alarm_on", false)
fun alarmHour(c: Context): Int = p(c).getInt("alarm_hour", 7)
fun alarmMinute(c: Context): Int = p(c).getInt("alarm_minute", 0)
fun alarmAt(c: Context): Long = p(c).getLong("alarm_at", 0L)
fun alarmExact(c: Context): Boolean = p(c).getBoolean("alarm_exact", false)

fun setAlarm(c: Context, hour: Int, minute: Int, at: Long, exact: Boolean) = p(c).edit()
.putBoolean("alarm_on", true)
.putInt("alarm_hour", hour)
.putInt("alarm_minute", minute)
.putLong("alarm_at", at)
.putBoolean("alarm_exact", exact)
.apply()

fun clearAlarm(c: Context) = p(c).edit().putBoolean("alarm_on", false).putLong("alarm_at", 0L).apply()
}
