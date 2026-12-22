package dev.noah.waqt

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
* The five times, computed on the device with the NOAA solar equations and the
* Egyptian authority's angles. No network, no key, no excuse for a wrong time.
* Pure, so a JVM test can hold it to the published values.
*/
object Prayers {
data class Times(val fajr: Int, val dhuhr: Int, val asr: Int, val maghrib: Int, val isha: Int)

private const val FAJR_ANGLE = 19.5
private const val ISHA_ANGLE = 17.5
private const val SUNRISE_ANGLE = 0.833

private fun rad(d: Double) = d * Math.PI / 180.0
private fun deg(r: Double) = r * 180.0 / Math.PI

private fun dayOfYear(y: Int, m: Int, d: Int): Int {
val cal = Calendar.getInstance()
cal.set(y, m - 1, d)
return cal.get(Calendar.DAY_OF_YEAR)
}

/** NOAA: equation of time in minutes, and solar declination in radians */
private fun solar(doy: Int): Pair<Double, Double> {
val g = 2.0 * Math.PI / 365.0 * (doy - 1)
val eq = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g)
- 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
val dec = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g)
- 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g)
- 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
return Pair(eq, dec)
}

/** minutes from solar noon to the moment the sun is at this altitude */
private fun offset(altitudeDeg: Double, lat: Double, dec: Double): Double? {
val c = (sin(rad(altitudeDeg)) - sin(rad(lat)) * sin(dec)) / (cos(rad(lat)) * cos(dec))
if (c > 1 || c < -1) return null
return 4.0 * deg(acos(c))
}

fun times(y: Int, m: Int, d: Int, lat: Double, lon: Double, tzOffsetMinutes: Int, fajrAngle: Double = FAJR_ANGLE, ishaAngle: Double = ISHA_ANGLE): Times? {
val doy = dayOfYear(y, m, d)
val (eq, dec) = solar(doy)
val noon = 720.0 - 4.0 * lon - eq + tzOffsetMinutes
val fajr = offset(-fajrAngle, lat, dec) ?: return null
val isha = offset(-ishaAngle, lat, dec) ?: return null
val rise = offset(-SUNRISE_ANGLE, lat, dec) ?: return null
val asrAlt = deg(kotlin.math.atan(1.0 / (1.0 + tan(abs(rad(lat) - dec)))))
val asr = offset(asrAlt, lat, dec) ?: return null
fun round(x: Double): Int = ((Math.round(x).toInt() % 1440) + 1440) % 1440
return Times(
fajr = round(noon - fajr),
dhuhr = round(noon),
asr = round(noon + asr),
maghrib = round(noon + rise),
isha = round(noon + isha),
)
}

fun offsetMinutes(now: Calendar): Int = now.timeZone.getOffset(now.timeInMillis) / 60000

fun forCalendar(now: Calendar, lat: Double, lon: Double): Times? = times(
now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH),
lat, lon, offsetMinutes(now)
)
}
