package dev.noah.waqt

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** A reboot wipes every pending alarm. If his alarm was on, it comes back. */
class BootReceiver : BroadcastReceiver() {
override fun onReceive(c: Context, intent: Intent?) {
if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
try { AlarmScheduler.restore(c) } catch (_: Throwable) {}
try { Watcher.start(c) } catch (_: Throwable) {}
}
}
