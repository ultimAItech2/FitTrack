package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.ArchivedExercise
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.SetEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val NOW = "2026-W48"

private fun set(weight: Double?, reps: Double?) = SetEntry(weight, reps)

/** Push day with bench and dips, legs day with squat. */
private fun plan(): AppState {
    var s = AppState()
    s = reduce(s, Action.AddDay("push", "Push"))
    s = reduce(s, Action.AddDay("legs", "Legs"))
    fun ex(id: String, name: String) = Exercise(id, name, 3, "8", "")
    s = reduce(s, Action.AddExercise("push", ex("bench", "Bench press")))
    s = reduce(s, Action.AddExercise("push", ex("dips", "Dips")))
    s = reduce(s, Action.AddExercise("legs", ex("squat", "Squat")))
    return s
}

private fun log(s: AppState, weeksAgo: Int, dayId: String, exerciseId: String, sets: List<SetEntry>): AppState =
    reduce(s, Action.SetSets(addWeeks(NOW, -weeksAgo), dayId, exerciseId, sets, "2026-11-29T10:00:00.000Z"))

private fun find(s: AppState, key: String) = buildProgress(s).first { it.key == key }

/**
 * Port of src/lib/analysis.test.ts. toBeCloseTo(x, 2) keeps its own tolerance
 * (0.005); higher precisions use 1e-6.
 */
class AnalysisTest {
    // ---- e1rm ----

    @Test
    fun `uses the Epley formula`() {
        assertEquals(100.0, e1rm(100.0, 1.0), 0.0)
        assertEquals(133.33, e1rm(100.0, 10.0), 0.005)
        assertEquals(96.0, e1rm(80.0, 6.0), 1e-6)
    }

    // ---- buildProgress ----

    @Test
    fun `ignores unfinished rows and reads an empty weight as bodyweight`() {
        var s = plan()
        s = log(s, 0, "push", "bench", listOf(set(80.0, 8.0), set(80.0, null), set(null, null)))
        s = log(s, 0, "push", "dips", listOf(set(null, 12.0), set(null, 10.0)))
        val bench = find(s, "bench press")
        assertEquals(1, bench.weeks.size)
        assertEquals(listOf(CompleteSet(80.0, 8.0)), bench.weeks[0].sets)
        assertEquals(640.0, bench.weeks[0].volume, 0.0)
        assertFalse(bench.bodyweight)
        val dips = find(s, "dips")
        assertTrue(dips.bodyweight)
        assertEquals(12.0, dips.weeks[0].maxReps, 0.0)
        assertEquals(22.0, dips.weeks[0].totalReps, 0.0)
    }

    @Test
    fun `computes the weekly figures`() {
        val s = log(plan(), 0, "push", "bench", listOf(set(80.0, 8.0), set(85.0, 5.0), set(85.0, 6.0), set(70.0, 12.0)))
        val w = find(s, "bench press").weeks[0]
        assertEquals(85.0, w.topWeight, 0.0)
        assertEquals(6.0, w.topWeightReps, 0.0)
        assertEquals(85 * 1.2, w.bestE1rm, 1e-6)
        assertEquals(CompleteSet(85.0, 6.0), w.bestSet)
        assertEquals((640 + 425 + 510 + 840).toDouble(), w.volume, 0.0)
    }

    @Test
    fun `merges exercises that share a name across days`() {
        var s = plan()
        s = reduce(s, Action.AddExercise("legs", Exercise("bench2", "  bench  PRESS ", 3, "", "")))
        s = log(s, 1, "push", "bench", listOf(set(80.0, 8.0)))
        s = log(s, 0, "legs", "bench2", listOf(set(82.5, 8.0)))
        val bench = find(s, "bench press")
        assertEquals(listOf("bench", "bench2"), bench.ids.sorted())
        assertEquals(listOf(80.0, 82.5), bench.weeks.map { it.topWeight })
    }

    @Test
    fun `keeps history of a deleted exercise as archived`() {
        var s = log(plan(), 1, "legs", "squat", listOf(set(100.0, 5.0)))
        s = reduce(s, Action.DeleteExercise("legs", "squat", false))
        assertEquals(0, s.plan.days[1].exercises.size)
        val squat = find(s, "squat")
        assertTrue(squat.archived)
        assertEquals(1, squat.weeks.size)
    }

    @Test
    fun `erases history when asked to`() {
        var s = log(plan(), 1, "legs", "squat", listOf(set(100.0, 5.0)))
        s = reduce(s, Action.DeleteExercise("legs", "squat", true))
        assertTrue(s.sessions.isEmpty())
        assertEquals(emptyList<ArchivedExercise>(), s.archived)
        assertFalse(buildProgress(s).any { it.key == "squat" })
    }

    // ---- trend ----

    @Test
    fun `compares with the result at least four weeks back`() {
        var s = plan()
        listOf(100.0, 100.0, 102.5, 105.0, 105.0, 110.0).forEachIndexed { i, kg ->
            s = log(s, 5 - i, "legs", "squat", listOf(set(kg, 5.0)))
        }
        val t = trendOf(find(s, "squat"))
        assertEquals(TrendDir.UP, t.dir)
        assertEquals(4, t.span)
        assertEquals(10.0, t.pct, 1e-6) // 110 against 100 four weeks earlier
    }

    @Test
    fun `falls back to the first result for short histories`() {
        var s = plan()
        s = log(s, 1, "legs", "squat", listOf(set(100.0, 5.0)))
        s = log(s, 0, "legs", "squat", listOf(set(95.0, 5.0)))
        val t = trendOf(find(s, "squat"))
        assertEquals(TrendDir.DOWN, t.dir)
        assertEquals(1, t.span)
        assertEquals(-5.0, t.pct, 1e-6)
    }

    @Test
    fun `is "new" with a single week and "flat" inside the band`() {
        var s = log(plan(), 1, "legs", "squat", listOf(set(100.0, 5.0)))
        assertEquals(TrendDir.NEW, trendOf(find(s, "squat")).dir)
        s = log(s, 0, "legs", "squat", listOf(set(100.5, 5.0)))
        assertEquals(TrendDir.FLAT, trendOf(find(s, "squat")).dir)
    }

    @Test
    fun `uses reps for bodyweight exercises`() {
        var s = plan()
        s = log(s, 2, "push", "dips", listOf(set(null, 10.0)))
        s = log(s, 0, "push", "dips", listOf(set(null, 12.0)))
        val t = trendOf(find(s, "dips"))
        assertEquals(TrendDir.UP, t.dir)
        assertEquals(20.0, t.pct, 1e-6)
    }

    @Test
    fun `counts logged weeks since the best result`() {
        var s = plan()
        listOf(100.0, 105.0, 105.0, 102.5, 105.0).forEachIndexed { i, kg ->
            s = log(s, 4 - i, "legs", "squat", listOf(set(kg, 5.0)))
        }
        assertEquals(3, weeksSinceBest(find(s, "squat")))
    }

    // ---- records ----

    @Test
    fun `finds the all-time bests and when they happened`() {
        var s = plan()
        s = log(s, 3, "push", "bench", listOf(set(80.0, 8.0), set(80.0, 7.0)))
        s = log(s, 2, "push", "bench", listOf(set(85.0, 5.0), set(80.0, 9.0)))
        s = log(s, 1, "push", "bench", listOf(set(85.0, 4.0), set(70.0, 15.0)))
        val r = recordsOf(find(s, "bench press"))
        assertEquals(SetAt(85.0, 5.0, addWeeks(NOW, -2)), r.heaviest)
        assertEquals(70.0, r.bestE1rm!!.weight, 0.0)
        assertEquals(105.0, r.bestE1rm!!.value, 1e-6)
        assertEquals(SetAt(70.0, 15.0, addWeeks(NOW, -1)), r.mostReps)
        assertEquals(VolumeRecord((85 * 4 + 70 * 15).toDouble(), addWeeks(NOW, -1)), r.bestVolume)
        assertEquals(
            listOf(85.0 to 5.0, 80.0 to 9.0, 70.0 to 15.0),
            r.repsByWeight.map { it.weight to it.reps },
        )
    }

    @Test
    fun `reports a record event only when earlier weeks are beaten`() {
        var s = plan()
        s = log(s, 3, "push", "bench", listOf(set(80.0, 8.0)))
        s = log(s, 2, "push", "bench", listOf(set(80.0, 8.0)))
        s = log(s, 1, "push", "bench", listOf(set(80.0, 9.0)))
        s = log(s, 0, "push", "bench", listOf(set(85.0, 8.0)))
        val events = recordEvents(buildProgress(s))
        assertEquals(
            listOf(NOW to RecordKind.WEIGHT, addWeeks(NOW, -1) to RecordKind.E1RM),
            events.map { it.weekKey to it.kind },
        )
        assertEquals(CompleteSet(85.0, 8.0), events[0].set)
    }

    // ---- summary ----

    @Test
    fun `counts trained days, volume and like-for-like change`() {
        var s = plan()
        s = log(s, 1, "push", "bench", listOf(set(80.0, 10.0))) // 800
        s = log(s, 1, "legs", "squat", listOf(set(100.0, 10.0))) // 1000
        s = log(s, 0, "push", "bench", listOf(set(88.0, 10.0))) // 880
        val sum = summarize(s, NOW)
        assertEquals(2, sum.daysPlanned)
        assertEquals(1, sum.daysDone)
        assertEquals(880.0, sum.volumeThisWeek, 0.0)
        assertEquals(1800.0, sum.volumeLastWeek, 0.0)
        assertEquals(10.0, sum.likeForLikePct!!, 1e-6) // push day only: 880 against 800
        assertEquals(3, sum.totalSessions)
        assertEquals(12, sum.weeklyVolume.size)
        val last = sum.weeklyVolume.last()
        assertEquals(NOW, last.weekKey)
        assertEquals(880.0, last.volume, 0.0)
        assertEquals(1, last.sessions)
        val before = sum.weeklyVolume[sum.weeklyVolume.size - 2]
        assertEquals(1800.0, before.volume, 0.0)
        assertEquals(2, before.sessions)
        assertEquals(0.0, sum.weeklyVolume[0].volume, 0.0)
    }

    @Test
    fun `keeps a streak alive while the current week is still empty`() {
        var s = plan()
        s = log(s, 3, "legs", "squat", listOf(set(100.0, 5.0)))
        s = log(s, 2, "legs", "squat", listOf(set(100.0, 5.0)))
        s = log(s, 1, "legs", "squat", listOf(set(100.0, 5.0)))
        assertEquals(3, summarize(s, NOW).streak)
        s = log(s, 0, "legs", "squat", listOf(set(100.0, 5.0)))
        assertEquals(4, summarize(s, NOW).streak)
    }

    @Test
    fun `breaks the streak after a missed week`() {
        var s = plan()
        s = log(s, 3, "legs", "squat", listOf(set(100.0, 5.0)))
        s = log(s, 2, "legs", "squat", listOf(set(100.0, 5.0)))
        assertEquals(0, summarize(s, NOW).streak)
        s = log(s, 0, "legs", "squat", listOf(set(100.0, 5.0)))
        assertEquals(1, summarize(s, NOW).streak)
    }

    @Test
    fun `reports day status`() {
        var s = plan()
        val push = s.plan.days[0]
        assertEquals(DayState.OPEN, dayStatus(s, NOW, push).status)
        s = log(s, 0, "push", "bench", listOf(set(80.0, 8.0)))
        val partial = dayStatus(s, NOW, push)
        assertEquals(DayState.PARTIAL, partial.status)
        assertEquals(1, partial.done)
        assertEquals(2, partial.total)
        assertEquals(640.0, partial.volume, 0.0)
        s = log(s, 0, "push", "dips", listOf(set(null, 12.0)))
        assertEquals(DayState.DONE, dayStatus(s, NOW, push).status)
    }

    // ---- lastPerformance ----

    @Test
    fun `returns the most recent earlier week, skipping empty ones`() {
        var s = plan()
        s = log(s, 4, "push", "bench", listOf(set(77.5, 8.0)))
        s = log(s, 2, "push", "bench", listOf(set(80.0, 8.0), set(80.0, 7.0)))
        s = log(s, 0, "push", "bench", listOf(set(82.5, 8.0)))
        assertEquals(
            LastPerformance(addWeeks(NOW, -2), listOf(CompleteSet(80.0, 8.0), CompleteSet(80.0, 7.0))),
            lastPerformance(s, "bench", NOW),
        )
        assertNull(lastPerformance(s, "bench", addWeeks(NOW, -4)))
        assertNull(lastPerformance(s, "squat", NOW))
    }

    // ---- insights ----

    private val load = { kg: Double -> "${jsNumber(kg)} kg" }

    @Test
    fun `reports records, trends, stalls and consistency`() {
        var s = plan()
        listOf(80.0, 80.0, 82.5, 82.5, 85.0).forEachIndexed { i, kg ->
            s = log(s, 4 - i, "push", "bench", listOf(set(kg, 8.0)))
        }
        listOf(100.0, 105.0, 105.0, 105.0, 102.5).forEachIndexed { i, kg ->
            s = log(s, 4 - i, "legs", "squat", listOf(set(kg, 5.0)))
        }
        listOf(12.0, 12.0, 11.0, 11.0, 10.0).forEachIndexed { i, reps ->
            s = log(s, 4 - i, "push", "dips", listOf(set(null, reps)))
        }
        val progress = buildProgress(s)
        val texts = buildInsights(progress, summarize(s, NOW), load).map { "${it.kind.name.lowercase()}: ${it.text}" }
        assertEquals(
            listOf(
                "record: New record: Bench press, 85 kg × 8",
                "up: Squat up 2.5% in 4 weeks",
                "down: Dips down 17% in 4 weeks",
                "info: All 2 planned days done this week",
            ),
            texts,
        )
    }

    @Test
    fun `flags a stall when nothing has moved`() {
        var s = plan()
        listOf(100.0, 100.0, 100.0, 100.0).forEachIndexed { i, kg ->
            s = log(s, 3 - i, "legs", "squat", listOf(set(kg, 5.0)))
        }
        val texts = buildInsights(buildProgress(s), summarize(s, NOW), load).map { it.text }
        assertTrue(texts.contains("Squat: no new best in the last 3 logged weeks"))
        assertTrue(texts.contains("4-week streak. 1 day left this week"))
    }

    @Test
    fun `says nothing without data`() {
        val s = plan()
        assertEquals(emptyList<Insight>(), buildInsights(buildProgress(s), summarize(s, NOW), load))
    }

    // ---- body weight as load ----
    // 2026-11-23 is the Monday of the current week (W48).

    private fun weigh(s: AppState, date: String, kg: Double) = reduce(s, Action.SetBodyWeight(date, kg))

    private val bodyweightDips = Exercise("dips", "Dips", 3, "8", "", bodyweight = true)

    @Test
    fun `counts body weight × reps for sets without a weight`() {
        var s = plan()
        s = log(s, 0, "push", "bench", listOf(set(100.0, 5.0)))
        s = log(s, 0, "push", "dips", listOf(set(null, 10.0), set(null, 8.0)))
        assertEquals(500.0, summarize(s, NOW).volumeThisWeek, 0.0)
        s = weigh(s, "2026-11-23", 80.0)
        assertEquals((500 + 80 * 18).toDouble(), summarize(s, NOW).volumeThisWeek, 0.0)
        assertEquals((500 + 80 * 18).toDouble(), dayStatus(s, NOW, s.plan.days[0]).volume, 0.0)
        val dips = find(s, "dips")
        assertTrue(dips.bodyweight)
        assertTrue(dips.bodyLoad)
        assertEquals((80 * 18).toDouble(), dips.weeks[0].volume, 0.0)
        assertFalse(find(s, "bench press").bodyLoad)
    }

    @Test
    fun `leaves added weight alone unless the exercise is a body weight exercise`() {
        var s = plan()
        s = log(s, 0, "push", "dips", listOf(set(10.0, 8.0)))
        s = weigh(s, "2026-11-23", 80.0)
        assertEquals(80.0, summarize(s, NOW).volumeThisWeek, 0.0)
        s = reduce(s, Action.UpdateExercise("push", bodyweightDips))
        assertEquals((90 * 8).toDouble(), summarize(s, NOW).volumeThisWeek, 0.0)
        assertEquals((90 * 8).toDouble(), find(s, "dips").weeks[0].volume, 0.0)
        // The strength measure stays the entered weight.
        assertEquals(10.0, find(s, "dips").weeks[0].topWeight, 0.0)
    }

    @Test
    fun `uses the weight of the time, and the first entry for weeks before it`() {
        var s = plan()
        s = log(s, 3, "push", "dips", listOf(set(null, 10.0)))
        s = log(s, 1, "push", "dips", listOf(set(null, 10.0)))
        s = log(s, 0, "push", "dips", listOf(set(null, 10.0)))
        s = weigh(s, "2026-11-16", 82.0) // last week
        s = weigh(s, "2026-11-25", 80.0) // this week
        assertEquals(listOf(820.0, 820.0, 800.0), find(s, "dips").weeks.map { it.volume })
    }

    @Test
    fun `keeps the setting when a body weight exercise is archived`() {
        var s = plan()
        s = reduce(s, Action.UpdateExercise("push", bodyweightDips))
        s = log(s, 0, "push", "dips", listOf(set(10.0, 8.0)))
        s = weigh(s, "2026-11-23", 80.0)
        s = reduce(s, Action.DeleteExercise("push", "dips", false))
        assertEquals(listOf(ArchivedExercise("dips", "Dips", "Push", true)), s.archived)
        assertEquals((90 * 8).toDouble(), find(s, "dips").weeks[0].volume, 0.0)
    }

    // ---- one-off exercises ----

    private fun extra(id: String, name: String, replaces: String? = null) = Exercise(id, name, 3, "8", "", replaces = replaces)

    private fun add(s: AppState, weeksAgo: Int, dayId: String, exercise: Exercise) =
        reduce(s, Action.AddExtra(addWeeks(NOW, -weeksAgo), dayId, exercise, "2026-11-29T10:00:00.000Z"))

    @Test
    fun `puts a stand-in where the planned exercise was and added ones last`() {
        var s = plan()
        s = add(s, 0, "push", extra("x-pull", "Face pulls"))
        s = add(s, 0, "push", extra("x-db", "Dumbbell press", "bench"))
        val slots = sessionSlots(s.plan.days[0], s.sessions["$NOW|push"])
        assertEquals(
            listOf(
                Triple("Dumbbell press", "Bench press", true),
                Triple("Dips", null, false),
                Triple("Face pulls", null, true),
            ),
            slots.map { Triple(it.exercise.name, it.replaces?.name, it.extra) },
        )
        assertEquals(listOf("bench", "dips"), sessionSlots(s.plan.days[0], null).map { it.exercise.id })
    }

    @Test
    fun `counts a stand-in towards the day, and an added exercise as a start`() {
        var s = plan()
        s = add(s, 0, "push", extra("x-db", "Dumbbell press", "bench"))
        var st = dayStatus(s, NOW, s.plan.days[0])
        assertEquals(Triple(DayState.OPEN, 0, 2), Triple(st.status, st.done, st.total))
        s = log(s, 0, "push", "x-db", listOf(set(30.0, 10.0)))
        st = dayStatus(s, NOW, s.plan.days[0])
        assertEquals(Triple(DayState.PARTIAL, 1, 2), Triple(st.status, st.done, st.total))
        assertEquals(300.0, st.volume, 0.0)
        s = log(s, 0, "push", "dips", listOf(set(null, 10.0)))
        st = dayStatus(s, NOW, s.plan.days[0])
        assertEquals(Triple(DayState.DONE, 2, 2), Triple(st.status, st.done, st.total))

        var t = plan()
        t = add(t, 0, "legs", extra("x-calf", "Calf raises"))
        t = log(t, 0, "legs", "x-calf", listOf(set(60.0, 12.0)))
        st = dayStatus(t, NOW, t.plan.days[1])
        assertEquals(Triple(DayState.PARTIAL, 0, 1), Triple(st.status, st.done, st.total))
        assertEquals(1, summarize(t, NOW).daysDone)
    }

    @Test
    fun `shares history with a planned exercise of the same name`() {
        var s = plan()
        s = log(s, 1, "legs", "squat", listOf(set(100.0, 5.0)))
        s = add(s, 0, "push", extra("x-squat", "squat"))
        assertEquals(
            LastPerformance(addWeeks(NOW, -1), listOf(CompleteSet(100.0, 5.0))),
            lastPerformance(s, "x-squat", NOW),
        )
        s = log(s, 0, "push", "x-squat", listOf(set(105.0, 5.0)))
        val squat = find(s, "squat")
        assertFalse(squat.archived)
        assertEquals(listOf(100.0, 105.0), squat.weeks.map { it.topWeight })
    }

    @Test
    fun `gets its own history when it is not in the plan, and remembers it next time`() {
        var s = plan()
        s = add(s, 1, "push", extra("x1", "Face pulls"))
        s = log(s, 1, "push", "x1", listOf(set(20.0, 15.0)))
        s = add(s, 0, "push", extra("x2", "Face pulls"))
        assertEquals(listOf(CompleteSet(20.0, 15.0)), lastPerformance(s, "x2", NOW)?.sets)
        val pulls = find(s, "face pulls")
        assertTrue(pulls.archived)
        assertEquals(listOf("x1", "x2"), pulls.ids)
        assertEquals(listOf("bench press", "dips", "squat", "face pulls"), buildProgress(s).map { it.key })
    }

    @Test
    fun `offers known names once each, plan first`() {
        var s = plan()
        s = add(s, 1, "push", extra("x1", "Face pulls"))
        s = add(s, 0, "push", extra("x2", "face pulls").copy(targetSets = 4))
        s = log(s, 0, "legs", "squat", listOf(set(100.0, 5.0)))
        s = reduce(s, Action.DeleteExercise("legs", "squat", false))
        assertEquals(
            listOf(
                Template("Bench press", planned = true, targetSets = 3, targetReps = "8"),
                Template("Dips", planned = true, targetSets = 3, targetReps = "8"),
                Template("face pulls", planned = false, targetSets = 4, targetReps = "8"),
                Template("Squat", planned = false),
            ),
            exerciseTemplates(s),
        )
    }

    // ---- weekOverWeek ----

    @Test
    fun `compares the heaviest set with the previous logged week`() {
        var s = plan()
        s = log(s, 3, "push", "bench", listOf(set(80.0, 8.0), set(80.0, 7.0)))
        s = log(s, 2, "push", "bench", listOf(set(82.5, 6.0), set(80.0, 8.0)))
        s = log(s, 0, "push", "bench", listOf(set(80.0, 10.0)))
        val rows = weekOverWeek(find(s, "bench press"))
        assertEquals(
            listOf(
                listOf(80.0, 8.0, null, null),
                listOf(82.5, 6.0, 2.5, 1),
                listOf(80.0, 10.0, -2.5, 2),
            ),
            rows.map { listOf(it.value, it.reps, it.change, it.gap) },
        )
        assertEquals(3.125, rows[1].changePct!!, 1e-6)
        assertEquals(-3.03, rows[2].changePct!!, 0.005)
    }

    @Test
    fun `uses the most reps for bodyweight exercises`() {
        var s = plan()
        s = log(s, 1, "push", "dips", listOf(set(null, 10.0), set(null, 8.0)))
        s = log(s, 0, "push", "dips", listOf(set(null, 12.0)))
        val rows = weekOverWeek(find(s, "dips"))
        assertEquals(listOf(10.0 to null, 12.0 to 2.0), rows.map { it.value to it.change })
        assertEquals(20.0, rows[1].changePct!!, 1e-6)
    }

    @Test
    fun `reports no change for an unchanged weight`() {
        var s = plan()
        s = log(s, 1, "legs", "squat", listOf(set(100.0, 5.0)))
        s = log(s, 0, "legs", "squat", listOf(set(100.0, 6.0)))
        val row = weekOverWeek(find(s, "squat"))[1]
        assertEquals(0.0, row.change!!, 0.0)
        assertEquals(0.0, row.changePct!!, 0.0)
        assertEquals(6.0, row.reps, 0.0)
    }

    // ---- workout volume per day ----

    private fun at(s: AppState, weeksAgo: Int, dayId: String, exerciseId: String, sets: List<SetEntry>, time: String) =
        reduce(s, Action.SetSets(addWeeks(NOW, -weeksAgo), dayId, exerciseId, sets, time))

    @Test
    fun `finds the most recent workout and compares it with the same day before`() {
        var s = plan()
        s = at(s, 2, "legs", "squat", listOf(set(100.0, 10.0)), "2026-11-12T10:00:00Z") // 1000
        s = at(s, 1, "push", "bench", listOf(set(80.0, 10.0)), "2026-11-20T10:00:00Z") // 800
        s = at(s, 0, "legs", "squat", listOf(set(110.0, 10.0)), "2026-11-26T10:00:00Z") // 1100
        s = at(s, 0, "push", "bench", listOf(set(85.0, 10.0)), "2026-11-24T10:00:00Z") // 850
        val last = lastWorkout(s)!!
        assertEquals("legs", last.dayId)
        assertEquals("Legs", last.dayName)
        assertEquals(NOW, last.weekKey)
        assertEquals(1100.0, last.volume, 0.0)
        assertEquals(PreviousWorkout(addWeeks(NOW, -2), 1000.0), last.previous)
        assertEquals(10.0, last.changePct!!, 1e-6)
    }

    @Test
    fun `does not treat a correction to an older week as the latest workout`() {
        var s = plan()
        s = at(s, 0, "push", "bench", listOf(set(85.0, 10.0)), "2026-11-24T10:00:00Z")
        s = at(s, 3, "legs", "squat", listOf(set(100.0, 5.0)), "2026-11-28T10:00:00Z")
        val last = lastWorkout(s)!!
        assertEquals("push", last.dayId)
        assertNull(last.previous)
        assertNull(last.changePct)
    }

    @Test
    fun `lists the days trained in a week in plan order`() {
        var s = plan()
        s = at(s, 1, "push", "bench", listOf(set(80.0, 10.0)), "2026-11-20T10:00:00Z")
        s = at(s, 0, "legs", "squat", listOf(set(100.0, 10.0)), "2026-11-24T10:00:00Z")
        s = at(s, 0, "push", "bench", listOf(set(88.0, 10.0)), "2026-11-26T10:00:00Z")
        val days = workoutsInWeek(s, NOW)
        assertEquals(
            listOf(Triple("Push", 880.0, 800.0), Triple("Legs", 1000.0, null)),
            days.map { Triple(it.dayName, it.volume, it.previous?.volume) },
        )
        assertEquals(10.0, days[0].changePct!!, 1e-6)
        assertEquals(emptyList<WorkoutVolume>(), workoutsInWeek(s, addWeeks(NOW, -5)))
        assertNull(lastWorkout(plan()))
    }
}
