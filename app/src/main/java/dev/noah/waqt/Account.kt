package dev.noah.waqt

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

/**
 * The account, as far as the app is concerned.
 *
 * Nothing here is required to read, listen or watch: the whole app works signed
 * out, and every screen is reachable without an account. What an account adds is
 * the number and the profile, and it can only add them once a backend exists to
 * mint the number. Until then [signedIn] is always null and no screen asks.
 *
 * The provider (Google, Discord, X, Facebook) is deliberately absent from this
 * file: it belongs to the backend handshake, and the app only ever receives the
 * profile the backend minted.
 */
object Account {

    /** Empty until the backend exists. Nothing calls it while it is empty. */
    private const val BACKEND = ""

    private const val FILE = "account"

    fun signedIn(context: Context): Profile? {
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString("profile", null) ?: return null
        return Profile.from(raw)
    }

    fun store(context: Context, profile: Profile) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("profile", "{\"number\":${profile.number}," +
                "\"displayName\":\"${profile.displayName.replace("\"", "")}\"," +
                "\"provider\":\"${profile.provider}\"}")
            .apply()
    }

    fun forget(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().remove("profile").apply()
    }

    /**
     * Ask the backend who this token belongs to. Returns null while no backend is
     * configured, which is the honest answer: there is nobody to ask yet.
     */
    fun fetch(token: String): Profile? {
        if (BACKEND.isEmpty() || token.isEmpty()) return null
        return try {
            val conn = URL(BACKEND + "/me").openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 12000
            conn.setRequestProperty("Authorization", "Bearer " + token)
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            Profile.from(body)
        } catch (e: Exception) {
            null
        }
    }
}
