package dev.noah.waqt

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

/**
* The ringing screen. It comes up over the lock screen, turns the screen on, sounds the
* alarm and vibrates, and it is the only place the alarm can be stopped from.
*/
class RingActivity : Activity() {
private var tone: Ringtone? = null
private var vib: Vibrator? = null

override fun onCreate(savedInstanceState: Bundle?) {
super.onCreate(savedInstanceState)
if (Build.VERSION.SDK_INT >= 27) {
setShowWhenLocked(true)
setTurnScreenOn(true)
} else {
window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
}
window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)

val hour = Store.alarmHour(this)
val minute = Store.alarmMinute(this)

val root = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
gravity = Gravity.CENTER
setPadding(48, 96, 48, 96)
setBackgroundColor(0xFF06231E.toInt())
}
root.addView(TextView(this).apply {
text = "وقت"
textSize = 22f
setTextColor(0xFF8FD8C6.toInt())
gravity = Gravity.CENTER
})
root.addView(TextView(this).apply {
text = Alarm.label(hour, minute)
textSize = 64f
setTextColor(0xFFFFFFFF.toInt())
gravity = Gravity.CENTER
setPadding(0, 24, 0, 24)
})
root.addView(TextView(this).apply {
text = "المنبه بيرن"
textSize = 18f
setTextColor(0xFF8FD8C6.toInt())
gravity = Gravity.CENTER
setPadding(0, 0, 0, 64)
})
root.addView(Button(this).apply {
text = "قفل"
textSize = 20f
setOnClickListener { stop() }
}, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

root.addView(Button(this).apply {
text = "غفوة " + Speak.digits(Alarm.SNOOZE_MINUTES) + " دقايق"
textSize = 20f
setOnClickListener { snooze() }
}, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

setContentView(root)
startSound()
}

private fun startSound() {
try {
val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
tone = RingtoneManager.getRingtone(this, uri)
tone?.audioAttributes = AudioAttributes.Builder()
.setUsage(AudioAttributes.USAGE_ALARM)
.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
.build()
tone?.play()
} catch (_: Throwable) {}
try {
vib = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
val pattern = longArrayOf(0, 600, 600)
if (Build.VERSION.SDK_INT >= 26) vib?.vibrate(VibrationEffect.createWaveform(pattern, 0))
else vib?.vibrate(pattern, 0)
} catch (_: Throwable) {}
}

private fun quiet() {
try { tone?.stop() } catch (_: Throwable) {}
try { vib?.cancel() } catch (_: Throwable) {}
tone = null
}

private fun stop() {
quiet()
Store.setDecision(this, "رن المنبه وقفلته")
AlarmScheduler.cancel(this)
finish()
}

private fun snooze() {
quiet()
val at = Alarm.snoozeAt(System.currentTimeMillis())
val now = Calendar.getInstance()
Store.setAlarm(this, Store.alarmHour(this), Store.alarmMinute(this), at, AlarmScheduler.canBeExact(this))
Store.setDecision(this, "غفوة لحد " + Speak.clock(minuteOfDay(at, now)))
val am = getSystemService(android.app.AlarmManager::class.java)
am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, AlarmScheduler.ringIntent(this))
finish()
}

private fun minuteOfDay(atMillis: Long, now: Calendar): Int {
val c = now.clone() as Calendar
c.timeInMillis = atMillis
return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
}

override fun onDestroy() {
quiet()
super.onDestroy()
}
}
