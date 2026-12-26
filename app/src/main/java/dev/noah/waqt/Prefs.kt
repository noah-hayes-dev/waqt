package dev.noah.waqt

import android.content.Context
import android.content.res.Configuration

/**
 * What the reader remembers: how big the type is, which way the page is lit, and
 * exactly where he stopped in each book.
 */
object Prefs {

    private const val FILE = "reader"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun fontSp(c: Context): Float = sp(c).getFloat("font", 19f)

    fun setFontSp(c: Context, v: Float) {
        sp(c).edit().putFloat("font", v.coerceIn(15f, 27f)).apply()
    }

    /** null means: follow the system. */
    fun darkOverride(c: Context): Boolean? {
        val s = sp(c)
        return if (s.contains("dark")) s.getBoolean("dark", false) else null
    }

    fun setDarkOverride(c: Context, dark: Boolean?) {
        val e = sp(c).edit()
        if (dark == null) e.remove("dark") else e.putBoolean("dark", dark)
        e.apply()
    }

    fun isDark(c: Context): Boolean {
        val o = darkOverride(c)
        if (o != null) return o
        val mode = c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    fun position(c: Context, slug: String): Pair<Int, Int>? {
        val raw = sp(c).getString("at:" + slug, null) ?: return null
        val parts = raw.split(":")
        if (parts.size != 2) return null
        val ch = parts[0].toIntOrNull() ?: return null
        val off = parts[1].toIntOrNull() ?: return null
        return Pair(ch, off)
    }

    fun audio(c: Context, slug: String): Long = sp(c).getLong("audio:" + slug, 0L)

    fun saveAudio(c: Context, slug: String, ms: Int) {
        sp(c).edit().putLong("audio:" + slug, ms.toLong()).apply()
    }

    fun savePosition(c: Context, slug: String, chapter: Int, offset: Int) {
        sp(c).edit().putString("at:" + slug, "$chapter:$offset").apply()
    }
}
