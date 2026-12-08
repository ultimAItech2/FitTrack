package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.BodyWeightEntry

// Body weight entries belong to a calendar day ("2026-11-30"), not to an instant.

private val DATE_KEY = Regex("""^\d{4}-\d{2}-\d{2}$""")

private fun pad(n: Int) = n.toString().padStart(2, '0')

fun dateKeyOfDay(epochDay: Long): String {
    val d = civilFromEpochDay(epochDay)
    return "${d.year.toString().padStart(4, '0')}-${pad(d.month)}-${pad(d.day)}"
}

fun todayDateKey(): String = dateKeyOfDay(todayEpochDay())

/** A running day number, so that days can be subtracted from each other. */
fun dayIndex(key: String): Long =
    epochDay(key.substring(0, 4).toInt(), key.substring(5, 7).toInt(), key.substring(8, 10).toInt())

fun dateKeyFromIndex(index: Long): String = dateKeyOfDay(index)

/** True for a real calendar day written as "2026-11-30". */
fun isDateKey(value: String?): Boolean {
    if (value == null || !DATE_KEY.matches(value)) return false
    val y = value.substring(0, 4).toInt()
    val m = value.substring(5, 7).toInt()
    val d = value.substring(8, 10).toInt()
    return y >= 1900 && m in 1..12 && d >= 1 && dateKeyFromIndex(dayIndex(value)) == value
}

fun weekKeyOfDate(key: String): String = weekKeyOfDay(dayIndex(key))

/** "30 Nov" */
fun shortDay(key: String): String = dayMonth(civilFromEpochDay(dayIndex(key)))

/** "30 Nov 2026" */
fun longDay(key: String): String = dayMonthYear(civilFromEpochDay(dayIndex(key)))

/** "Today", "Yesterday" or the date. */
fun relativeDay(key: String, todayKey: String): String = when (dayIndex(todayKey) - dayIndex(key)) {
    0L -> "Today"
    1L -> "Yesterday"
    else -> longDay(key)
}

/**
 * The body weight that applies to a training week: the latest entry up to the
 * end of that week. Weeks before the first entry use the first entry, so that
 * starting to log body weight does not make earlier weeks look lighter.
 * Returns 0 when nothing has been logged.
 */
fun bodyWeightByWeek(entries: List<BodyWeightEntry>): (String) -> Double {
    if (entries.isEmpty()) return { 0.0 }
    val sorted = entries.map { dayIndex(it.date) to it.kg }.sortedBy { it.first }
    val cache = HashMap<String, Double>()
    return { weekKey ->
        cache.getOrPut(weekKey) {
            val sunday = weekStartDay(weekKey) + 6
            var kg = sorted[0].second
            for ((index, value) in sorted) {
                if (index > sunday) break
                kg = value
            }
            kg
        }
    }
}

data class BodyWeightChange(
    val latest: BodyWeightEntry,
    val base: BodyWeightEntry,
    /** Signed difference in kilograms. */
    val deltaKg: Double,
    val days: Int,
)

private const val CHANGE_DAYS = 28

/** Latest entry against the most recent one at least four weeks older (or the first one). */
fun bodyWeightChange(entries: List<BodyWeightEntry>): BodyWeightChange? {
    if (entries.size < 2) return null
    val sorted = entries.sortedBy { it.date }
    val latest = sorted.last()
    val at = dayIndex(latest.date)
    var base = sorted[0]
    for (i in sorted.size - 2 downTo 0) {
        if (at - dayIndex(sorted[i].date) >= CHANGE_DAYS) {
            base = sorted[i]
            break
        }
    }
    return BodyWeightChange(latest, base, latest.kg - base.kg, (at - dayIndex(base.date)).toInt())
}
