package dev.noah.waqt

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
* Puts the real alarm on AlarmManager and keeps the phone's copy of it honest.
* Exact when Android allows it, the closest thing that still rings when it does not.
*/
object AlarmScheduler {
private const val RING = 42
private const val SHOW = 43

private fun flags() = if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE else PendingIntent.FLAG_UPDATE_CURRENT

fun ringIntent(c: Context): PendingIntent {
val i = Intent(c, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
return PendingIntent.getActivity(c, RING, i, flags())
}

fun canBeExact(c: Context): Boolean =
if (Build.VERSION.SDK_INT >= 31) c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() else true

/** Sets the alarm for the next time this hour:minute comes round. Returns the millis. */
fun set(c: Context, hour: Int, minute: Int): Long {
val am = c.getSystemService(AlarmManager::class.java)
val now = Calendar.getInstance()
val at = Alarm.nextTrigger(now.timeInMillis, Prayers.offsetMinutes(now), hour, minute)
val pi = ringIntent(c)
val exact = canBeExact(c)
if (exact) {
val show = Intent(c, MainActivity::class.java)
val showPi = PendingIntent.getActivity(c, SHOW, show, flags())
am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPi), pi)
} else {
am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
}
Store.setAlarm(c, hour, minute, at, exact)
return at
}

fun cancel(c: Context) {
val am = c.getSystemService(AlarmManager::class.java)
am.cancel(ringIntent(c))
Store.clearAlarm(c)
}

/** Called after a reboot: an alarm that was on comes back, one that was off stays off. */
fun restore(c: Context) {
if (!Alarm.shouldRestore(Store.alarmOn(c))) return
set(c, Store.alarmHour(c), Store.alarmMinute(c))
}
}
