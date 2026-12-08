package io.github.ultimaitech2.fittrack.domain

// Weeks are ISO weeks (Monday to Sunday), identified as "2026-W48".

private val WEEK_KEY = Regex("""^\d{4}-W\d{2}$""")

private fun keyOfDay(epochDay: Long): String {
    // The Thursday of the week decides the ISO year.
    val thursday = epochDay + 4 - isoDayOfWeek(epochDay)
    val year = civilFromEpochDay(thursday).year
    val week = ((thursday - epochDay(year, 1, 1)) / 7 + 1).toInt()
    return "$year-W${week.toString().padStart(2, '0')}"
}

/** The week of a calendar day. */
fun weekKeyOfDay(epochDay: Long): String = keyOfDay(epochDay)

fun currentWeekKey(): String = keyOfDay(todayEpochDay())

fun isWeekKey(value: String?): Boolean {
    if (value == null || !WEEK_KEY.matches(value)) return false
    val week = value.substring(6).toInt()
    return week in 1..53 && keyOfDay(weekStartDay(value)) == value
}

/** Monday of the week, as a day number. */
fun weekStartDay(key: String): Long {
    val year = key.substring(0, 4).toInt()
    val week = key.substring(6).toInt()
    val jan4 = epochDay(year, 1, 4)
    return jan4 + (1 - isoDayOfWeek(jan4) + (week - 1) * 7)
}

/** A running week number, so that weeks can be subtracted from each other. */
fun weekIndex(key: String): Int = Math.floorDiv(weekStartDay(key), 7L).toInt()

fun weekKeyFromIndex(index: Int): String = keyOfDay(index * 7L + 4)

fun addWeeks(key: String, n: Int): String = weekKeyFromIndex(weekIndex(key) + n)

fun weekNumber(key: String): Int = key.substring(6).toInt()

/** "23 Nov" – the Monday of the week. */
fun weekShortDate(key: String): String = dayMonth(civilFromEpochDay(weekStartDay(key)))

fun weekLongDate(key: String): String = dayMonthYear(civilFromEpochDay(weekStartDay(key)))

/** "23–29 Nov" or "30 Nov – 6 Dec". */
fun weekRange(key: String): String {
    val start = civilFromEpochDay(weekStartDay(key))
    val end = civilFromEpochDay(weekStartDay(key) + 6)
    if (start.month == end.month) return "${start.day}–${dayMonth(end)}"
    return "${dayMonth(start)} – ${dayMonth(end)}"
}

/** "This week", "Last week" or "3 weeks ago". */
fun relativeWeek(key: String, currentKey: String): String {
    val diff = weekIndex(currentKey) - weekIndex(key)
    return when {
        diff == 0 -> "This week"
        diff == 1 -> "Last week"
        diff > 1 -> "$diff weeks ago"
        diff == -1 -> "Next week"
        else -> "In ${-diff} weeks"
    }
}
