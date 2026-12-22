package dev.noah.waqt

import android.content.Context

/** The two settings that are not the alarm: which city, and whether first run is done. */
object Prefs {
private fun p(c: Context) = c.getSharedPreferences("waqt", Context.MODE_PRIVATE)

fun cityId(c: Context): String = p(c).getString("city", Cities.DEFAULT) ?: Cities.DEFAULT
fun setCityId(c: Context, v: String) = p(c).edit().putString("city", v).apply()

fun onboarded(c: Context): Boolean = p(c).getBoolean("onboarded", false)
fun setOnboarded(c: Context, v: Boolean) = p(c).edit().putBoolean("onboarded", v).apply()
}
