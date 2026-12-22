package dev.noah.waqt

/**
* The same 48 cities the page carries, so the phone and the page agree. The zone comes
* with the city: a picker must not need a location permission, and the offset is worked
* out for the day in question so summer time is right.
*/
object Cities {
data class City(val id: String, val ar: String, val lat: Double, val lon: Double, val zone: String, val method: String)

val DEFAULT = "alexandria"

val ALL = listOf(
City("alexandria", "الإسكندرية", 31.2001, 29.9187, "Africa/Cairo", "egyptian"),
City("cairo", "القاهرة", 30.0444, 31.2357, "Africa/Cairo", "egyptian"),
City("giza", "الجيزة", 30.0131, 31.2089, "Africa/Cairo", "egyptian"),
City("portsaid", "بورسعيد", 31.2653, 32.3019, "Africa/Cairo", "egyptian"),
City("suez", "السويس", 29.9668, 32.5498, "Africa/Cairo", "egyptian"),
City("mansoura", "المنصورة", 31.0409, 31.3785, "Africa/Cairo", "egyptian"),
City("tanta", "طنطا", 30.7865, 31.0004, "Africa/Cairo", "egyptian"),
City("ismailia", "الإسماعيلية", 30.6043, 32.2723, "Africa/Cairo", "egyptian"),
City("damanhur", "دمنهور", 31.0341, 30.4682, "Africa/Cairo", "egyptian"),
City("kafrelsheikh", "كفر الشيخ", 31.1117, 30.9398, "Africa/Cairo", "egyptian"),
City("damietta", "دمياط", 31.4165, 31.8133, "Africa/Cairo", "egyptian"),
City("zagazig", "الزقازيق", 30.5877, 31.5020, "Africa/Cairo", "egyptian"),
City("banha", "بنها", 30.4660, 31.1837, "Africa/Cairo", "egyptian"),
City("fayoum", "الفيوم", 29.3084, 30.8428, "Africa/Cairo", "egyptian"),
City("benisuef", "بني سويف", 29.0661, 31.0994, "Africa/Cairo", "egyptian"),
City("minya", "المنيا", 28.0871, 30.7618, "Africa/Cairo", "egyptian"),
City("asyut", "أسيوط", 27.1783, 31.1859, "Africa/Cairo", "egyptian"),
City("sohag", "سوهاج", 26.5591, 31.6957, "Africa/Cairo", "egyptian"),
City("qena", "قنا", 26.1551, 32.7160, "Africa/Cairo", "egyptian"),
City("luxor", "الأقصر", 25.6872, 32.6396, "Africa/Cairo", "egyptian"),
City("aswan", "أسوان", 24.0889, 32.8998, "Africa/Cairo", "egyptian"),
City("hurghada", "الغردقة", 27.2579, 33.8116, "Africa/Cairo", "egyptian"),
City("sharm", "شرم الشيخ", 27.9158, 34.3300, "Africa/Cairo", "egyptian"),
City("matruh", "مرسى مطروح", 31.3543, 27.2373, "Africa/Cairo", "egyptian"),
City("arish", "العريش", 31.1316, 33.7984, "Africa/Cairo", "egyptian"),
City("makkah", "مكة المكرمة", 21.4225, 39.8262, "Asia/Riyadh", "umm_al_qura"),
City("madinah", "المدينة المنورة", 24.4672, 39.6111, "Asia/Riyadh", "umm_al_qura"),
City("riyadh", "الرياض", 24.7136, 46.6753, "Asia/Riyadh", "umm_al_qura"),
City("jeddah", "جدة", 21.4858, 39.1925, "Asia/Riyadh", "umm_al_qura"),
City("dubai", "دبي", 25.2048, 55.2708, "Asia/Dubai", "umm_al_qura"),
City("abudhabi", "أبوظبي", 24.4539, 54.3773, "Asia/Dubai", "umm_al_qura"),
City("doha", "الدوحة", 25.2854, 51.5310, "Asia/Qatar", "umm_al_qura"),
City("kuwait", "الكويت", 29.3759, 47.9774, "Asia/Kuwait", "umm_al_qura"),
City("manama", "المنامة", 26.2285, 50.5860, "Asia/Bahrain", "umm_al_qura"),
City("muscat", "مسقط", 23.5880, 58.3829, "Asia/Muscat", "umm_al_qura"),
City("amman", "عمّان", 31.9539, 35.9106, "Asia/Amman", "mwl"),
City("beirut", "بيروت", 33.8938, 35.5018, "Asia/Beirut", "mwl"),
City("baghdad", "بغداد", 33.3152, 44.3661, "Asia/Baghdad", "mwl"),
City("khartoum", "الخرطوم", 15.5007, 32.5599, "Africa/Khartoum", "egyptian"),
City("tunis", "تونس", 36.8065, 10.1815, "Africa/Tunis", "mwl"),
City("algiers", "الجزائر", 36.7538, 3.0588, "Africa/Algiers", "mwl"),
City("casablanca", "الدار البيضاء", 33.5731, -7.5898, "Africa/Casablanca", "mwl"),
City("istanbul", "إسطنبول", 41.0082, 28.9784, "Europe/Istanbul", "diyanet"),
City("london", "لندن", 51.5074, -0.1278, "Europe/London", "mwl"),
City("paris", "باريس", 48.8566, 2.3522, "Europe/Paris", "mwl"),
City("berlin", "برلين", 52.5200, 13.4050, "Europe/Berlin", "mwl"),
City("newyork", "نيويورك", 40.7128, -74.0060, "America/New_York", "mwl"),
City("toronto", "تورونتو", 43.6532, -79.3832, "America/Toronto", "mwl")
)

fun byId(id: String): City = ALL.firstOrNull { it.id == id } ?: ALL[0]

fun offsetMinutes(c: City, atMillis: Long): Int =
java.util.TimeZone.getTimeZone(c.zone).getOffset(atMillis) / 60000

/** The angles this city's authority uses. Egypt is the reason the app exists. */
fun fajrAngle(c: City): Double = when (c.method) {
"umm_al_qura" -> 18.5
"diyanet" -> 18.0
"mwl" -> 18.0
else -> 19.5
}

fun ishaAngle(c: City): Double = when (c.method) {
"umm_al_qura" -> 17.5
"diyanet" -> 17.0
"mwl" -> 17.0
else -> 17.5
}

/** The five times for this city on this day, using the city's own convention. */
fun times(now: java.util.Calendar, c: City): Prayers.Times? = Prayers.times(
now.get(java.util.Calendar.YEAR),
now.get(java.util.Calendar.MONTH) + 1,
now.get(java.util.Calendar.DAY_OF_MONTH),
c.lat, c.lon, offsetMinutes(c, now.timeInMillis), fajrAngle(c), ishaAngle(c)
)
}
