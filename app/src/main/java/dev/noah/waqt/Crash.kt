package dev.noah.waqt

/**
* The one line the app leaves behind when it dies. It is written to the same place
* the decisions go, so the next start can show it and he can read it to us.
* Pure on purpose: this is the only part of the crash path a JVM test can hold.
*/
object Crash {
const val MARK = "CRASH"
const val MAX = 200

fun line(e: Throwable): String {
val head = e.javaClass.simpleName
val msg = (e.message ?: "").trim()
val body = if (msg.isEmpty()) head else head + ": " + msg
return MARK + " " + body.take(MAX)
}

fun isCrash(decision: String): Boolean = decision.startsWith(MARK + " ")
}
