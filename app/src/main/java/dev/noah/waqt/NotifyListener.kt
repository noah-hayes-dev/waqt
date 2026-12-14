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
