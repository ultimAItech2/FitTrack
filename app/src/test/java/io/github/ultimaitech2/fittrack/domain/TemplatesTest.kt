package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.ArchivedExercise
import io.github.ultimaitech2.fittrack.model.Day
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.SetEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Port of src/lib/templates.test.ts. */
class TemplatesTest {
    private var n = 0
    private val makeId = { "id${++n}" }

    @Test
    fun `has five named days with six exercises, all 3 sets of 8-12`() {
        val days = templateDays(FIVE_DAY_SPLIT, makeId)
        assertEquals(
            listOf("Chest & Triceps", "Back & Biceps", "Legs & Shoulders", "Upper Body", "Lower Body"),
            days.map { it.name },
        )
        for (day in days) {
            assertEquals(6, day.exercises.size)
            for (e in day.exercises) {
                assertEquals(3, e.targetSets)
                assertEquals("8-12", e.targetReps)
            }
        }
        val ids = days.flatMap { d -> listOf(d.id) + d.exercises.map { it.id } }
        assertEquals(ids.size, ids.toSet().size)
        val flagged = days.flatMap { it.exercises }.filter { it.bodyweight }.map { it.name }
        assertEquals(listOf("Dips", "Pull-up"), flagged)
    }

    @Test
    fun `fills an empty plan`() {
        val s = reduce(AppState(), Action.LoadPlan(templateDays(FIVE_DAY_SPLIT, makeId)))
        assertEquals(5, s.plan.days.size)
        assertEquals(emptyList<ArchivedExercise>(), s.archived)
    }

    @Test
    fun `replaces a plan but keeps logged history`() {
        var s = reduce(AppState(), Action.AddDay("d1", "Push"))
        s = reduce(s, Action.AddExercise("d1", Exercise("e1", "Bench", 3, "8", "")))
        s = reduce(s, Action.AddExercise("d1", Exercise("e2", "Fly", 3, "12", "")))
        s = reduce(s, Action.SetSets("2026-W48", "d1", "e1", listOf(SetEntry(80.0, 8.0)), "2026-11-25T10:00:00.000Z"))
        val sessions = s.sessions
        s = reduce(s, Action.LoadPlan(templateDays(FIVE_DAY_SPLIT, makeId)))
        assertEquals("Chest & Triceps", s.plan.days.map { it.name }[0])
        assertSame(sessions, s.sessions)
        assertEquals(listOf(ArchivedExercise("e1", "Bench", "Push")), s.archived)
    }

    @Test
    fun `refuses an empty or oversized plan`() {
        val s = AppState()
        assertSame(s, reduce(s, Action.LoadPlan(emptyList())))
        val eight = List(8) { i -> Day("x$i", "D$i", emptyList()) }
        assertSame(s, reduce(s, Action.LoadPlan(eight)))
    }
}
