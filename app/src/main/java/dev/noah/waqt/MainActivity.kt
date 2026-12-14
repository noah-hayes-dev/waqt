package dev.noah.waqt

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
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
import java.util.Calendar
import kotlin.concurrent.thread

/**
* One screen, in the order his day happens: the alarm first, then the day, then what it
* noticed and decided. The prayer clock is the backdrop, not the whole screen.
*/
class MainActivity : Activity() {
private lateinit var list: LinearLayout
private lateinit var status: TextView
private lateinit var alarmLine: TextView
private lateinit var dayBox: LinearLayout
private lateinit var backdrop: TextView

override fun onCreate(savedInstanceState: Bundle?) {
super.onCreate(savedInstanceState)
Thread.setDefaultUncaughtExceptionHandler { _, e ->
Store.setDecision(this, Crash.line(e))
android.os.Process.killProcess(android.os.Process.myPid())
}
val root = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
setPadding(36, 48, 36, 24)
setBackgroundColor(0xFFF6F7F9.toInt())
}

root.addView(TextView(this).apply {
text = "وقت"
textSize = 20f
setTextColor(0xFF0B6B58.toInt())
})

// ---- the alarm, first thing on the screen ----
val alarmCard = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
setPadding(0, 18, 0, 18)
}
alarmLine = TextView(this).apply {
textSize = 44f
setTextColor(0xFF0B2E27.toInt())
}
alarmCard.addView(alarmLine)
alarmCard.addView(TextView(this).apply {
textSize = 13f
setTextColor(0xFF66707A.toInt())
setPadding(0, 4, 0, 10)
id = android.R.id.text1
})
alarmCard.addView(button("تشغيل / إطفاء المنبه") {
if (Store.alarmOn(this)) {
AlarmScheduler.cancel(this)
} else {
AlarmScheduler.set(this, Store.alarmHour(this), Store.alarmMinute(this))
}
refresh()
})
alarmCard.addView(button("غيّر ميعاد المنبه") { pickAlarmTime() })
root.addView(alarmCard)

// ---- his day ----
root.addView(TextView(this).apply {
text = "يومك"
textSize = 15f
setTextColor(0xFF0B6B58.toInt())
setPadding(0, 6, 0, 6)
})
dayBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
root.addView(dayBox)

status = TextView(this).apply {
textSize = 14f
setTextColor(0xFF444444.toInt())
setPadding(0, 16, 0, 12)
}
root.addView(status)

root.addView(button("افتح إذن قراءة الإشعارات") {
startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
})
root.addView(button("شغّل المراقبة") {
Watcher.start(this)
refresh()
})
root.addView(button("اسأل وقت عن آخر حاجة") { think() })

val keyBox = EditText(this).apply {
hint = "مفتاح Gemini (اختياري)"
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

backdrop = TextView(this).apply {
textSize = 13f
setTextColor(0xFF9AA3AB.toInt())
gravity = Gravity.CENTER
setPadding(0, 10, 0, 0)
}
root.addView(backdrop)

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

private fun pickAlarmTime() {
// One tap through the usual mornings rather than a time picker.
val options = listOf(6 to 0, 6 to 30, 7 to 0, 7 to 30, 8 to 0, 8 to 30, 9 to 0)
val here = Store.alarmHour(this) to Store.alarmMinute(this)
val i = options.indexOf(here)
val next = options[(i + 1) % options.size]
AlarmScheduler.set(this, next.first, next.second)
refresh()
}

private fun refresh() {
val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
val hour = Store.alarmHour(this)
val minute = Store.alarmMinute(this)
val on = Store.alarmOn(this)
alarmLine.text = Alarm.label(hour, minute) + if (on) "" else " · مطفي"
val sub = (findViewById<TextView>(android.R.id.text1))
if (sub != null) {
val exact = AlarmScheduler.canBeExact(this)
val refused = Alarm.refusedLine(exact)
sub.text = if (refused != null) refused else if (on) "المنبه شغال" else "المنبه مطفي"
if (refused != null) {
sub.setOnClickListener {
if (Build.VERSION.SDK_INT >= 31) {
try {
startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + packageName)))
} catch (_: Throwable) {}
}
}
}
}

dayBox.removeAllViews()
val now = Calendar.getInstance()
val times = Prayers.forCalendar(now, 31.2001, 29.9187)
val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
if (times == null) {
dayBox.addView(TextView(this).apply {
text = "مش قادر أحسب مواعيد النهاردة."
textSize = 14f
setTextColor(0xFF777777.toInt())
})
} else {
for (line in Day.lines(times)) {
dayBox.addView(TextView(this).apply {
text = line
textSize = 15f
setTextColor(0xFF33404A.toInt())
setPadding(0, 4, 0, 4)
})
}
val next = Day.next(times, minuteOfDay)
backdrop.text = if (next == null) "خلص النهاردة على العشاء"
else "فاضل " + Speak.span(next.second - minuteOfDay) + " على " + Speak.prayer(next.first)
}

status.text = buildString {
append(if (enabled) "بيقرا إشعاراتك." else "مش مقروش لسه: افتح الإذن من الزرار.")
append("\n")
append(Model.status(Store.key(this@MainActivity)))
val d = Store.decision(this@MainActivity)
if (d.startsWith("CRASH")) append("\nاتقفل قبل كده: " + d)
else if (d.isNotBlank()) append("\nآخر حاجة: " + d)
}
status.setTextColor(if (Store.decision(this).startsWith("CRASH")) 0xFF8C1D18.toInt() else 0xFF444444.toInt())

list.removeAllViews()
val items = Store.notices(this)
if (items.isEmpty()) {
list.addView(TextView(this).apply {
text = "لسه مافيش إشعارات. أول ما واحد يوصل، هتلاقيه هنا."
textSize = 13f
setTextColor(0xFF777777.toInt())
setPadding(0, 10, 0, 0)
})
}
for (n in items.take(20)) {
list.addView(TextView(this).apply {
val parsed = n.optString("parsed", "")
text = (if (parsed.isBlank()) "" else "⏱ $parsed\n") +
n.optString("title") + " — " + n.optString("text")
textSize = 13f
setPadding(0, 10, 0, 10)
})
}
}

private fun think() {
val key = Store.key(this)
if (!Model.usable(key)) {
val now = Calendar.getInstance()
val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
val say = Decider.pick(Store.notices(this).map {
Decider.Notice(
app = it.optString("pkg").substringAfterLast('.'),
title = it.optString("title"),
text = it.optString("text"),
parsed = it.optString("parsed").ifBlank { null },
at = it.optLong("at"),
)
}, minute, emptySet())
status.text = Model.OFF + "\n" + (say?.text ?: Speak.NOTHING)
return
}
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
runOnUiThread { status.text = Model.failed(e) }
}
}
}
}
