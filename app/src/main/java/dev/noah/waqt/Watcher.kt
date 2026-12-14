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
private var seen = HashSet<String>()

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
