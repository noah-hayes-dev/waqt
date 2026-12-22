package dev.noah.waqt

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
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
* One screen, in the order his day happens: the alarm first, then his day, then what it
* noticed and decided. The prayer clock is the backdrop, not the whole screen.
* First run is three steps, in the order that makes them possible.
*/
class MainActivity : Activity() {
private lateinit var list: LinearLayout
private lateinit var status: TextView
private lateinit var alarmLine: TextView
private lateinit var alarmSub: TextView
private lateinit var dayBox: LinearLayout
private lateinit var backdrop: TextView
private var onboarding = false

override fun onCreate(savedInstanceState: Bundle?) {
super.onCreate(savedInstanceState)
Thread.setDefaultUncaughtExceptionHandler { _, e ->
Store.setDecision(this, Crash.line(e))
android.os.Process.killProcess(android.os.Process.myPid())
}
if (Prefs.onboarded(this)) showMain() else showOnboarding()
if (intent?.getBooleanExtra("autostart", false) == true) {
try { Watcher.start(this) } catch (_: Throwable) {}
}
}

private fun column() = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
setPadding(36, 48, 36, 24)
setBackgroundColor(0xFFF6F7F9.toInt())
}

private fun label(s: String, size: Float, color: Int) = TextView(this).apply {
text = s
textSize = size
setTextColor(color)
}

private fun button(label: String, onTap: () -> Unit) = Button(this).apply {
text = label
textSize = 15f
setOnClickListener { onTap() }
}

private fun hasNotifAccess(): Boolean =
Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true

// ---------------------------------------------------------------- first run

private fun showOnboarding() {
onboarding = true
val root = column()
root.addView(label("وقت", 26f, 0xFF0B6B58.toInt()))
root.addView(label("تلات خطوات، وبعدها التطبيق يعرف يشتغل لوحده من غير ما تفتحه.", 15f, 0xFF444444.toInt()).apply { setPadding(0, 10, 0, 22) })

val notif = hasNotifAccess()
val exact = AlarmScheduler.canBeExact(this)
val alarm = Store.alarmOn(this)
val steps = Onboard.steps(notif, exact, alarm)

for (s in steps) {
val mark = if (s.done) "✓  " else "•  "
val required = if (s.required) "" else "  (اختياري)"
root.addView(button(mark + s.title + required) {
when (s.key) {
Onboard.NOTIFY -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
Onboard.EXACT -> openExactSettings()
else -> pickAlarmTime()
}
})
}

root.addView(label(Onboard.line(notif, alarm), 15f, 0xFF33404A.toInt()).apply { setPadding(0, 20, 0, 12) })

if (Onboard.ready(notif, alarm)) {
root.addView(button("ابدأ") {
Prefs.setOnboarded(this, true)
showMain()
})
} else {
root.addView(label("لما الخطوتين المطلوبين يخلصوا، الزرار هنا يفتح التطبيق.", 13f, 0xFF777777.toInt()))
}
setContentView(root)
}

private fun openExactSettings() {
if (Build.VERSION.SDK_INT >= 31) {
try {
startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + packageName)))
} catch (_: Throwable) {}
}
}

// ---------------------------------------------------------------- the app

private fun showMain() {
onboarding = false
val root = column()
root.addView(label("وقت", 20f, 0xFF0B6B58.toInt()))

val alarmCard = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
setPadding(0, 14, 0, 14)
}
alarmLine = label("", 44f, 0xFF0B2E27.toInt())
alarmCard.addView(alarmLine)
alarmSub = label("", 13f, 0xFF66707A.toInt())
alarmSub.setPadding(0, 4, 0, 10)
alarmCard.addView(alarmSub)
alarmCard.addView(button("تشغيل / إطفاء المنبه") {
if (Store.alarmOn(this)) AlarmScheduler.cancel(this) else AlarmScheduler.set(this, Store.alarmHour(this), Store.alarmMinute(this))
refresh()
})
alarmCard.addView(button("غيّر ميعاد المنبه") { pickAlarmTime() })
root.addView(alarmCard)

root.addView(button("المدينة: " + Cities.byId(Prefs.cityId(this)).ar) { pickCity() })

root.addView(label("يومك", 15f, 0xFF0B6B58.toInt()).apply { setPadding(0, 10, 0, 6) })
dayBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
root.addView(dayBox)

status = label("", 14f, 0xFF444444.toInt())
status.setPadding(0, 14, 0, 10)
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

backdrop = label("", 13f, 0xFF9AA3AB.toInt())
backdrop.gravity = Gravity.CENTER
backdrop.setPadding(0, 10, 0, 0)
root.addView(backdrop)

setContentView(root)
refresh()
}

private fun pickCity() {
val names = Array(Cities.ALL.size) { i -> Cities.ALL[i].ar }
AlertDialog.Builder(this)
.setTitle("المدينة")
.setItems(names) { _, which ->
Prefs.setCityId(this, Cities.ALL[which].id)
showMain()
if (Store.alarmOn(this)) AlarmScheduler.set(this, Store.alarmHour(this), Store.alarmMinute(this))
}
.show()
}

private fun pickAlarmTime() {
TimePickerDialog(this, { _, h, m ->
AlarmScheduler.set(this, h, m)
if (onboarding) showOnboarding() else refresh()
}, Store.alarmHour(this), Store.alarmMinute(this), true).show()
}

private fun refresh() {
val hour = Store.alarmHour(this)
val minute = Store.alarmMinute(this)
val on = Store.alarmOn(this)
alarmLine.text = Alarm.label(hour, minute) + if (on) "" else " · مطفي"
val refused = Alarm.refusedLine(AlarmScheduler.canBeExact(this))
alarmSub.text = refused ?: if (on) "المنبه شغال" else "المنبه مطفي"
if (refused != null) alarmSub.setOnClickListener { openExactSettings() }

dayBox.removeAllViews()
val now = Calendar.getInstance()
val city = Cities.byId(Prefs.cityId(this))
val times = Cities.times(now, city)
val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
if (times == null) {
dayBox.addView(label("مش قادر أحسب مواعيد النهاردة في " + city.ar, 14f, 0xFF777777.toInt()))
} else {
for (line in Day.lines(times)) {
dayBox.addView(label(line, 15f, 0xFF33404A.toInt()).apply { setPadding(0, 4, 0, 4) })
}
val next = Day.next(times, minuteOfDay)
backdrop.text = if (next == null) "خلص النهاردة على العشاء"
else "فاضل " + Speak.span(next.second - minuteOfDay) + " على " + Speak.prayer(next.first)
}

status.text = buildString {
append(if (hasNotifAccess()) "بيقرا إشعاراتك." else "مش مقروش لسه: افتح الإذن من الزرار.")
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
list.addView(label("لسه مافيش إشعارات. أول ما واحد يوصل، هتلاقيه هنا.", 13f, 0xFF777777.toInt()).apply { setPadding(0, 10, 0, 0) })
}
for (n in items.take(20)) {
val parsed = n.optString("parsed", "")
list.addView(label((if (parsed.isBlank()) "" else "⏱ " + parsed + "\n") + n.optString("title") + " — " + n.optString("text"), 13f, 0xFF33404A.toInt()).apply { setPadding(0, 10, 0, 10) })
}
}

override fun onResume() {
super.onResume()
if (onboarding) showOnboarding()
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
