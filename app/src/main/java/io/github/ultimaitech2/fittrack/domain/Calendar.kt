package io.github.ultimaitech2.fittrack.domain

// Proleptic Gregorian calendar arithmetic on day numbers (days since
// 1970-01-01), so the app needs neither java.time (API 26+) nor time zones:
// weeks and body weight entries belong to calendar days, not instants.

data class CivilDate(val year: Int, val month: Int, val day: Int)

/** Days since 1970-01-01 (Howard Hinnant's days_from_civil). */
fun epochDay(year: Int, month: Int, day: Int): Long {
    val y = (if (month <= 2) year - 1 else year).toLong()
    val era = Math.floorDiv(y, 400L)
    val yoe = y - era * 400
    val mp = (month + 9) % 12
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097 + doe - 719468
}

fun civilFromEpochDay(epochDay: Long): CivilDate {
    val z = epochDay + 719468
    val era = Math.floorDiv(z, 146097L)
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = (doy - (153 * mp + 2) / 5 + 1).toInt()
    val month = (if (mp < 10) mp + 3 else mp - 9).toInt()
    val year = (yoe + era * 400 + if (month <= 2) 1 else 0).toInt()
    return CivilDate(year, month, day)
}

/** ISO day of the week, Monday = 1 … Sunday = 7. */
fun isoDayOfWeek(epochDay: Long): Int = (Math.floorMod(epochDay + 3, 7L) + 1).toInt()

/** Today's calendar day on this device. */
fun todayEpochDay(): Long {
    val c = java.util.Calendar.getInstance()
    return epochDay(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH))
}

private val MONTHS = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sept", "Oct", "Nov", "Dec")

/** British English short month names, as the web version showed them ("Sept"). */
fun shortMonth(month: Int): String = MONTHS[month - 1]

/** "23 Nov" */
fun dayMonth(d: CivilDate) = "${d.day} ${shortMonth(d.month)}"

/** "23 Nov 2026" */
fun dayMonthYear(d: CivilDate) = "${d.day} ${shortMonth(d.month)} ${d.year}"

private fun pad2(n: Int) = n.toString().padStart(2, '0')

/** "2026-11-30T10:00:00.000Z", like JavaScript's toISOString(). */
fun isoTimestamp(epochMillis: Long): String {
    val day = Math.floorDiv(epochMillis, 86_400_000L)
    val ms = Math.floorMod(epochMillis, 86_400_000L)
    val d = civilFromEpochDay(day)
    val year = if (d.year in 0..9999) d.year.toString().padStart(4, '0') else d.year.toString()
    return "$year-${pad2(d.month)}-${pad2(d.day)}T${pad2((ms / 3_600_000).toInt())}:" +
        "${pad2((ms / 60_000 % 60).toInt())}:${pad2((ms / 1000 % 60).toInt())}.${(ms % 1000).toString().padStart(3, '0')}Z"
}

private val ISO = Regex("""^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}):(\d{2})(?::(\d{2})(?:\.(\d{1,9}))?)?(Z|[+-]\d{2}:\d{2})?)?$""")

/** Milliseconds of an ISO timestamp, or null when it cannot be read. */
fun parseIsoTimestamp(text: String): Long? {
    val m = ISO.matchEntire(text) ?: return null
    val g = m.groupValues
    val (y, mo, d) = Triple(g[1].toInt(), g[2].toInt(), g[3].toInt())
    if (mo !in 1..12 || d !in 1..31) return null
    val h = g[4].ifEmpty { "0" }.toInt()
    val mi = g[5].ifEmpty { "0" }.toInt()
    val s = g[6].ifEmpty { "0" }.toInt()
    val frac = g[7].padEnd(3, '0').take(3).toInt()
    var millis = epochDay(y, mo, d) * 86_400_000L + h * 3_600_000L + mi * 60_000L + s * 1000L + frac
    val zone = g[8]
    if (zone.isNotEmpty() && zone != "Z") {
        val sign = if (zone[0] == '-') -1 else 1
        millis -= sign * (zone.substring(1, 3).toLong() * 3_600_000L + zone.substring(4, 6).toLong() * 60_000L)
    } else if (zone.isEmpty() && g[4].isNotEmpty()) {
        // A date-time without a zone is local time in JavaScript.
        millis -= java.util.TimeZone.getDefault().getOffset(millis)
    }
    return millis
}
