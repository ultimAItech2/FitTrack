package io.github.ultimaitech2.fittrack.ui

import io.github.ultimaitech2.fittrack.domain.FIVE_DAY_SPLIT
import io.github.ultimaitech2.fittrack.domain.addWeeks
import io.github.ultimaitech2.fittrack.domain.currentWeekKey
import io.github.ultimaitech2.fittrack.domain.dateKeyFromIndex
import io.github.ultimaitech2.fittrack.domain.dayIndex
import io.github.ultimaitech2.fittrack.domain.fromDisplay
import io.github.ultimaitech2.fittrack.domain.toDisplay
import io.github.ultimaitech2.fittrack.domain.isoTimestamp
import io.github.ultimaitech2.fittrack.domain.templateDays
import io.github.ultimaitech2.fittrack.domain.todayDateKey
import io.github.ultimaitech2.fittrack.domain.weekStartDay
import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.BodyWeightEntry
import io.github.ultimaitech2.fittrack.model.Day
import io.github.ultimaitech2.fittrack.model.Plan
import io.github.ultimaitech2.fittrack.model.Session
import io.github.ultimaitech2.fittrack.model.SetEntry
import io.github.ultimaitech2.fittrack.model.Settings
import io.github.ultimaitech2.fittrack.model.Theme
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.model.sessionKey

/** Ten weeks of plausible training for the screenshots: the five-day split, this week two days in. */
object SampleData {
    private const val DAY_MS = 86_400_000L

    val week: String get() = currentWeekKey()

    fun plan(): List<Day> {
        var n = 0
        return templateDays(FIVE_DAY_SPLIT) { "id${++n}" }
    }

    fun dayId(i: Int) = plan()[i].id

    /** Working weight ten weeks ago, in kg. */
    private val START = mapOf(
        "Barbell bench press" to 60.0, "Incline dumbbell press" to 22.0, "Cable fly" to 12.5,
        "Overhead cable triceps extension" to 20.0, "Triceps pushdown" to 25.0,
        "Barbell row" to 55.0, "Lat pulldown" to 50.0, "Seated cable row" to 50.0,
        "Barbell curl" to 27.5, "Hammer curl" to 14.0,
        "Back squat" to 80.0, "Romanian deadlift" to 70.0, "Leg press" to 140.0,
        "Overhead press" to 40.0, "Lateral raise" to 8.0, "Rear delt fly" to 7.0,
        "Dumbbell bench press" to 26.0, "One-arm dumbbell row" to 28.0,
        "Seated dumbbell shoulder press" to 18.0, "Neutral-grip lat pulldown" to 50.0,
        "EZ-bar curl" to 25.0, "Skull crusher" to 22.5,
        "Deadlift" to 100.0, "Bulgarian split squat" to 16.0, "Hip thrust" to 80.0,
        "Lying leg curl" to 35.0, "Leg extension" to 45.0, "Standing calf raise" to 60.0,
    )

    /**
     * Each exercise adds weight every few weeks and holds it in
     * between; the blocks are staggered so the exercises set records in
     * different weeks. The last set loses a rep.
     */
    fun state(theme: Theme, unit: WeightUnit = WeightUnit.KG): AppState {
        val days = plan()
        val sessions = LinkedHashMap<String, Session>()
        val now = System.currentTimeMillis()
        for (back in 9 downTo 0) {
            val weekKey = addWeeks(week, -back)
            val trainedDays = when (back) {
                0 -> days.take(2)
                4 -> days.take(3)
                else -> days
            }
            for ((d, day) in trainedDays.withIndex()) {
                val entries = LinkedHashMap<String, List<SetEntry>>()
                for ((e, ex) in day.exercises.withIndex()) {
                    val step = (9 - back) + e * 2 + d + 4
                    // The day's main lift moves up every two weeks, the rest every six.
                    val weeks = if (e == 0) 2 else 6
                    val block = step / weeks
                    val reps = listOf(8.0, 7.0, 8.0, 8.0, 7.0, 8.0)[step % weeks]
                    val start = START[ex.name] ?: 20.0
                    val kg = start + block * when {
                        start < 15 -> 1.0
                        start < 30 -> 2.0
                        start >= 80 -> 5.0
                        else -> 2.5
                    }
                    // In pounds, as typed: the nearest 5 lb, stored in kg like the app does.
                    val stored = if (unit == WeightUnit.LB) fromDisplay(Math.round(toDisplay(kg, unit) / 5) * 5.0, unit) else kg
                    entries[ex.id] = List(ex.targetSets) { s ->
                        SetEntry(if (ex.bodyweight) null else stored, reps - if (s == ex.targetSets - 1) 1 else 0)
                    }
                }
                val at = minOf(now, (weekStartDay(weekKey) + d) * DAY_MS + 18 * 3_600_000L)
                sessions[sessionKey(weekKey, day.id)] = Session(weekKey, day.id, isoTimestamp(at), entries)
            }
        }
        val today = dayIndex(todayDateKey())
        val weights = (0 until 14)
            .map { i -> BodyWeightEntry(dateKeyFromIndex(today - 52 + i * 4L), 82.4 - i * 0.3 + if (i % 3 == 1) 0.4 else 0.0) }
            .filter { dayIndex(it.date) <= today }
        return AppState(
            plan = Plan(days),
            sessions = sessions,
            archived = emptyList(),
            bodyWeights = weights,
            settings = Settings(unit = unit, theme = theme),
        )
    }
}
