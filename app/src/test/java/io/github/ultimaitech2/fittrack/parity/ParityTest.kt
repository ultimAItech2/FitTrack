package io.github.ultimaitech2.fittrack.parity

import io.github.ultimaitech2.fittrack.domain.*
import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.Day
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.SetEntry
import io.github.ultimaitech2.fittrack.model.Settings
import io.github.ultimaitech2.fittrack.model.Theme
import io.github.ultimaitech2.fittrack.model.WeightUnit
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/**
 * The Kotlin logic against results recorded from the TypeScript version of
 * the app (fixtures in resources/parity, made before the web code was
 * removed). Every number, text and list must match.
 */
class ParityTest {

    private fun fixture(name: String): JsonElement =
        Json.parseToJsonElement(javaClass.getResource("/parity/$name")!!.readText())

    // ---------- comparison ----------

    private fun same(expected: JsonElement, actual: JsonElement, path: String, errors: MutableList<String>) {
        if (errors.size > 20) return
        when {
            expected is JsonObject && actual is JsonObject -> {
                if (expected.keys != actual.keys) errors += "$path: keys ${expected.keys} != ${actual.keys}"
                for (k in expected.keys intersect actual.keys) same(expected[k]!!, actual[k]!!, "$path.$k", errors)
            }
            expected is JsonArray && actual is JsonArray -> {
                if (expected.size != actual.size) errors += "$path: size ${expected.size} != ${actual.size}"
                for (i in 0 until minOf(expected.size, actual.size)) same(expected[i], actual[i], "$path[$i]", errors)
            }
            expected is JsonPrimitive && actual is JsonPrimitive && !expected.isString && !actual.isString &&
                expected.doubleOrNull != null && actual.doubleOrNull != null -> {
                val e = expected.double
                val a = actual.double
                if (Math.abs(e - a) > 1e-9 * maxOf(1.0, Math.abs(e))) errors += "$path: $e != $a"
            }
            else -> if (expected != actual) errors += "$path: $expected != $actual"
        }
    }

    private fun check(expected: JsonElement?, actual: JsonElement, what: String) {
        val errors = mutableListOf<String>()
        same(expected ?: JsonNull, actual, what, errors)
        if (errors.isNotEmpty()) fail(errors.joinToString("\n"))
    }

    // ---------- Kotlin results in the shape the TS code produced ----------

    private fun n(v: Double?) = if (v == null) JsonNull else JsonPrimitive(v)
    private fun n(v: Int?) = if (v == null) JsonNull else JsonPrimitive(v)
    private fun s(v: String?) = if (v == null) JsonNull else JsonPrimitive(v)
    private fun arr(items: List<JsonElement>) = JsonArray(items)
    private fun obj(vararg pairs: Pair<String, JsonElement?>) = JsonObject(pairs.filter { it.second != null }.associate { it.first to it.second!! })

    private fun set(c: CompleteSet) = obj("weight" to n(c.weight), "reps" to n(c.reps))
    private fun exercise(e: Exercise) = obj(
        "id" to s(e.id), "name" to s(e.name), "targetSets" to n(e.targetSets), "targetReps" to s(e.targetReps), "note" to s(e.note),
        "restSeconds" to e.restSeconds?.let { n(it) }, "bodyweight" to if (e.bodyweight) JsonPrimitive(true) else null,
        "replaces" to e.replaces?.let { s(it) },
    )
    private fun week(w: WeekStat) = obj(
        "weekKey" to s(w.weekKey), "index" to n(w.index), "sets" to arr(w.sets.map(::set)), "bestE1rm" to n(w.bestE1rm),
        "bestSet" to set(w.bestSet), "topWeight" to n(w.topWeight), "topWeightReps" to n(w.topWeightReps),
        "maxReps" to n(w.maxReps), "volume" to n(w.volume), "totalReps" to n(w.totalReps),
    )
    private fun setAt(r: SetAt?) = r?.let { obj("weight" to n(it.weight), "reps" to n(it.reps), "weekKey" to s(it.weekKey)) } ?: JsonNull
    private fun progress(p: ExerciseProgress): JsonObject {
        val t = trendOf(p)
        val r = recordsOf(p)
        return obj(
            "key" to s(p.key), "name" to s(p.name), "ids" to arr(p.ids.map(::s)), "archived" to JsonPrimitive(p.archived),
            "bodyweight" to JsonPrimitive(p.bodyweight), "bodyLoad" to JsonPrimitive(p.bodyLoad), "weeks" to arr(p.weeks.map(::week)),
            "trend" to obj("dir" to s(t.dir.name.lowercase()), "pct" to n(t.pct), "span" to n(t.span)),
            "weeksSinceBest" to n(weeksSinceBest(p)),
            "records" to obj(
                "heaviest" to setAt(r.heaviest),
                "bestE1rm" to (r.bestE1rm?.let { obj("value" to n(it.value), "weight" to n(it.weight), "reps" to n(it.reps), "weekKey" to s(it.weekKey)) } ?: JsonNull),
                "mostReps" to setAt(r.mostReps),
                "bestVolume" to (r.bestVolume?.let { obj("volume" to n(it.volume), "weekKey" to s(it.weekKey)) } ?: JsonNull),
                "repsByWeight" to arr(r.repsByWeight.map(::setAt)),
            ),
            "weekOverWeek" to arr(weekOverWeek(p).map {
                obj("weekKey" to s(it.weekKey), "index" to n(it.index), "value" to n(it.value), "reps" to n(it.reps),
                    "change" to n(it.change), "changePct" to n(it.changePct), "gap" to n(it.gap))
            }),
        )
    }
    private fun event(e: RecordEvent) = obj(
        "key" to s(e.key), "name" to s(e.name), "weekKey" to s(e.weekKey), "index" to n(e.index),
        "kind" to s(e.kind.name.lowercase()), "set" to set(e.set), "value" to n(e.value),
    )
    private fun summary(x: Summary) = obj(
        "currentWeek" to s(x.currentWeek), "daysPlanned" to n(x.daysPlanned), "daysDone" to n(x.daysDone),
        "volumeThisWeek" to n(x.volumeThisWeek), "volumeLastWeek" to n(x.volumeLastWeek), "likeForLikePct" to n(x.likeForLikePct),
        "streak" to n(x.streak), "totalSessions" to n(x.totalSessions),
        "weeklyVolume" to arr(x.weeklyVolume.map { obj("weekKey" to s(it.weekKey), "index" to n(it.index), "volume" to n(it.volume), "sessions" to n(it.sessions)) }),
    )
    private fun insight(i: Insight) = obj("kind" to s(i.kind.name.lowercase()), "text" to s(i.text), "exerciseKey" to i.exerciseKey?.let(::s))
    private fun workout(w: WorkoutVolume?) = w?.let {
        obj(
            "dayId" to s(it.dayId), "dayName" to s(it.dayName), "weekKey" to s(it.weekKey), "volume" to n(it.volume),
            "previous" to (it.previous?.let { p -> obj("weekKey" to s(p.weekKey), "volume" to n(p.volume)) } ?: JsonNull),
            "changePct" to n(it.changePct),
        )
    } ?: JsonNull
    private fun template(t: Template) = obj(
        "name" to s(t.name), "planned" to JsonPrimitive(t.planned), "targetSets" to t.targetSets?.let { n(it) },
        "targetReps" to t.targetReps?.let(::s), "restSeconds" to t.restSeconds?.let { n(it) },
        "bodyweight" to if (t.bodyweight) JsonPrimitive(true) else null,
    )

    private fun stateCase(name: String) {
        val f = fixture("state-$name.json").jsonObject
        val out = f["out"]!!.jsonObject
        val state = parseBackup(f["input"]!!.jsonPrimitive.content)
        val now = f["now"]!!.jsonPrimitive.content
        val unit = state.settings.unit
        val weeks = listOf(-1, 0, 1, 2, 3, 6, 10, 13, 20).map { addWeeks(now, -it) }
        val progress = buildProgress(state)

        assertEquals("serialize(parse(serialized)) is unchanged", out["serialized"]!!.jsonPrimitive.content, serialize(state))
        check(out["progress"], arr(progress.map(::progress)), "$name.progress")
        check(out["recordEvents"], arr(recordEvents(progress).map(::event)), "$name.recordEvents")
        check(out["summaries"], arr(weeks.map { summary(summarize(state, it)) }), "$name.summaries")
        check(out["insights"], arr(weeks.map { w ->
            arr(buildInsights(progress, summarize(state, w)) { kg -> "${formatWeight(kg, unit)} ${unit.key}" }.map(::insight))
        }), "$name.insights")
        check(out["lastWorkout"], workout(lastWorkout(state)), "$name.lastWorkout")
        check(out["workoutsInWeek"], arr(weeks.map { w -> arr(workoutsInWeek(state, w).map(::workout)) }), "$name.workoutsInWeek")
        check(out["dayStatus"], arr(weeks.map { w ->
            arr(state.plan.days.map { d ->
                val st = dayStatus(state, w, d)
                obj("status" to s(st.status.name.lowercase()), "done" to n(st.done), "total" to n(st.total), "volume" to n(st.volume))
            })
        }), "$name.dayStatus")
        check(out["sessionSlots"], arr(state.sessions.values.map { session ->
            val day = state.plan.days.first { it.id == session.dayId }
            arr(sessionSlots(day, session).map {
                obj("exercise" to exercise(it.exercise), "replaces" to it.replaces?.let(::exercise), "extra" to JsonPrimitive(it.extra))
            })
        }), "$name.sessionSlots")
        val ids = state.plan.days.flatMap { d -> d.exercises.map { it.id } } + state.archived.map { it.id } + listOf("chin-1", "fly-5", "missing")
        check(out["lastPerformance"], arr(weeks.map { w ->
            arr(ids.map { id -> lastPerformance(state, id, w)?.let { obj("weekKey" to s(it.weekKey), "sets" to arr(it.sets.map(::set))) } ?: JsonNull })
        }), "$name.lastPerformance")
        check(out["templates"], arr(exerciseTemplates(state).map(::template)), "$name.templates")
        check(out["sessionTrained"], arr(state.sessions.values.map { JsonPrimitive(sessionTrained(it)) }), "$name.sessionTrained")
        check(out["sessionVolume"], arr(state.sessions.values.map { n(sessionVolume(it, loadsOf(state))) }), "$name.sessionVolume")
        check(out["bodyWeightChange"], bodyWeightChange(state.bodyWeights)?.let {
            obj("latest" to obj("date" to s(it.latest.date), "kg" to n(it.latest.kg)), "base" to obj("date" to s(it.base.date), "kg" to n(it.base.kg)),
                "deltaKg" to n(it.deltaKg), "days" to n(it.days))
        } ?: JsonNull, "$name.bodyWeightChange")
        val byWeek = bodyWeightByWeek(state.bodyWeights)
        check(out["bodyWeightByWeek"], arr((weeks + "2026-W30").map { n(byWeek(it)) }), "$name.bodyWeightByWeek")
    }

    @Test fun `kg state`() = stateCase("kg")
    @Test fun `lb state`() = stateCase("lb")
    @Test fun `sparse state`() = stateCase("sparse")

    @Test fun suggestions() {
        val f = fixture("suggest.json").jsonObject
        for (c in f["cases"]!!.jsonArray.map { it.jsonObject }) {
            val unit = if (c["unit"]!!.jsonPrimitive.content == "kg") WeightUnit.KG else WeightUnit.LB
            val prev = c["previous"]!!.jsonArray.map { CompleteSet(it.jsonObject["weight"]!!.jsonPrimitive.double, it.jsonObject["reps"]!!.jsonPrimitive.double) }
            val step = nextStep(c["targetSets"]!!.jsonPrimitive.int, c["targetReps"]!!.jsonPrimitive.content, prev, unit)
            check(c["result"], step?.let { obj("kind" to s(it.kind.name.lowercase()), "text" to s(it.text), "weight" to it.weight?.let { w -> n(w) }) } ?: JsonNull, "suggest $c")
        }
        for (c in f["parseTarget"]!!.jsonArray.map { it.jsonObject }) {
            val t = parseTarget(c["text"]!!.jsonPrimitive.content)
            check(c["result"], t?.let { obj("min" to n(it.min), "max" to n(it.max)) } ?: JsonNull, "parseTarget $c")
        }
        for (c in f["nextWeight"]!!.jsonArray.map { it.jsonObject }) {
            val unit = if (c["unit"]!!.jsonPrimitive.content == "kg") WeightUnit.KG else WeightUnit.LB
            check(c["result"], n(nextWeight(c["kg"]!!.jsonPrimitive.double, unit)), "nextWeight $c")
        }
    }

    @Test fun formatting() {
        val f = fixture("format.json").jsonObject
        for (c in f["numbers"]!!.jsonArray.map { it.jsonObject }) {
            val x = c["n"]!!.jsonPrimitive.double
            val actual = obj(
                "n" to n(x),
                "weightKg" to s(formatWeight(x, WeightUnit.KG)), "weightLb" to s(formatWeight(x, WeightUnit.LB)),
                "weightKg1" to s(formatWeight(x, WeightUnit.KG, 1)), "weightLb1" to s(formatWeight(x, WeightUnit.LB, 1)),
                "signedKg" to s(formatSignedWeight(x, WeightUnit.KG)), "signedLb" to s(formatSignedWeight(x, WeightUnit.LB)),
                "int" to s(formatInt(x)), "compact" to s(formatCompact(x)), "pct" to s(formatPct(x)),
                "toLb" to n(toDisplay(x, WeightUnit.LB)), "fromLb" to n(fromDisplay(x, WeightUnit.LB)),
            )
            check(c, actual, "format $x")
        }
        for (c in f["parse"]!!.jsonArray.map { it.jsonObject }) {
            check(c["result"], n(parseNumber(c["text"]!!.jsonPrimitive.content)), "parseNumber $c")
        }
        for (c in f["ticks"]!!.jsonArray.map { it.jsonObject }) {
            val t = niceTicks(c["min"]!!.jsonPrimitive.double, c["max"]!!.jsonPrimitive.double, c["count"]!!.jsonPrimitive.int)
            check(c["result"], arr(t.map { n(it) }), "niceTicks $c")
        }
    }

    @Test fun `weeks and days`() {
        val f = fixture("weeks.json").jsonObject
        for (c in f["isWeekKey"]!!.jsonArray.map { it.jsonObject }) {
            check(c["result"], JsonPrimitive(isWeekKey(c["key"]!!.jsonPrimitive.content)), "isWeekKey $c")
        }
        for (c in f["weeks"]!!.jsonArray.map { it.jsonObject }) {
            val k = c["key"]!!.jsonPrimitive.content
            check(c, obj(
                "key" to s(k), "start" to s(dateKeyFromIndex(weekStartDay(k))), "index" to n(weekIndex(k)),
                "fromIndex" to s(weekKeyFromIndex(weekIndex(k))), "plus1" to s(addWeeks(k, 1)), "minus60" to s(addWeeks(k, -60)),
                "number" to n(weekNumber(k)), "short" to s(weekShortDate(k)), "long" to s(weekLongDate(k)), "range" to s(weekRange(k)),
                "relative" to arr(listOf(-3, -1, 0, 1, 2, 7).map { s(relativeWeek(addWeeks(k, it), k)) }),
            ), "week $k")
        }
        for (c in f["dates"]!!.jsonArray.map { it.jsonObject }) {
            val d = c["date"]!!.jsonPrimitive.content
            check(c, obj(
                "date" to s(d), "week" to s(weekKeyOfDay(dayIndex(d))), "weekOfDate" to s(weekKeyOfDate(d)), "dayIndex" to n(dayIndex(d).toInt()),
                "back" to s(dateKeyFromIndex(dayIndex(d))), "short" to s(shortDay(d)), "long" to s(longDay(d)),
                "relative" to arr(listOf(0, 1, 2, 40).map { s(relativeDay(d, dateKeyFromIndex(dayIndex(d) + it))) }),
            ), "date $d")
        }
        for (c in f["isDateKey"]!!.jsonArray.map { it.jsonObject }) {
            check(c["result"], JsonPrimitive(isDateKey(c["date"]!!.jsonPrimitive.content)), "isDateKey $c")
        }
    }

    @Test fun backups() {
        for (c in fixture("backup.json").jsonArray.map { it.jsonObject }) {
            val json = c["json"]!!.jsonPrimitive.content
            val ok = c["ok"]?.jsonPrimitive?.content
            if (ok != null) assertEquals(json, ok, serialize(parseBackup(json)))
            else {
                val message = try {
                    parseBackup(json)
                    "no error"
                } catch (e: BackupException) {
                    e.message
                }
                assertEquals(json, c["error"]!!.jsonPrimitive.content, message)
            }
        }
    }

    /** The scripted action sequence from the fixture, step by step. */
    @Test fun reducer() {
        var counter = 0
        val template = templateDays(FIVE_DAY_SPLIT) { "t${counter++}" }
        fun ex(id: String, name: String) = Exercise(id, name, 3, "8", "")
        fun sets(vararg s: Pair<Double?, Double?>) = s.map { SetEntry(it.first, it.second) }
        val actions = buildList {
            add(Action.AddDay("d1", "One"))
            add(Action.AddDay("d2", "Two"))
            add(Action.AddExercise("d1", ex("a", "A")))
            add(Action.AddExercise("d1", ex("b", "B").copy(bodyweight = true, restSeconds = 30)))
            add(Action.AddExercise("d2", ex("c", "C")))
            add(Action.MoveExercise("d1", "b", -1))
            add(Action.MoveExercise("d1", "b", -1))
            add(Action.MoveDay("d2", -1))
            add(Action.RenameDay("d2", "Second"))
            add(Action.SetSets("2026-W47", "d1", "a", sets(50.0 to 5.0), "2026-11-20T10:00:00.000Z"))
            add(Action.SetSets("2026-W48", "d1", "b", sets(null to 8.0), "2026-11-27T10:00:00.000Z"))
            add(Action.SetSets("2026-W48", "d1", "a", sets(52.5 to null), "2026-11-27T10:01:00.000Z"))
            add(Action.AddExtra("2026-W48", "d2", ex("x1", "X").copy(replaces = "c"), "2026-11-27T11:00:00.000Z"))
            add(Action.AddExtra("2026-W48", "d2", ex("x2", "Y").copy(replaces = "c"), "2026-11-27T11:00:00.000Z"))
            add(Action.AddExtra("2026-W48", "d2", ex("x3", "Z"), "2026-11-27T11:00:00.000Z"))
            add(Action.SetSets("2026-W48", "d2", "x3", sets(10.0 to 10.0), "2026-11-27T11:05:00.000Z"))
            add(Action.RemoveExtra("2026-W48", "d2", "x1", "2026-11-27T11:06:00.000Z"))
            add(Action.SetSets("2026-W48", "d1", "a", sets(null to null), "2026-11-27T11:07:00.000Z"))
            add(Action.UpdateExercise("d1", ex("a", "A2").copy(note = "n")))
            add(Action.SetBodyWeight("2026-11-20", 80.0))
            add(Action.SetBodyWeight("2026-11-10", 81.0))
            add(Action.SetBodyWeight("2026-11-20", 79.0))
            add(Action.DeleteBodyWeight("2026-11-10"))
            add(Action.SetSettings { it.copy(unit = WeightUnit.LB, restSound = false) })
            add(Action.DeleteExercise("d1", "b", false))
            add(Action.DeleteDay("d1", false))
            add(Action.DeleteDay("d2", true))
            add(Action.AddDay("d3", "Three"))
            add(Action.AddExercise("d3", ex("e", "E")))
            add(Action.SetSets("2026-W48", "d3", "e", sets(1.0 to 1.0), "2026-11-28T10:00:00.000Z"))
            add(Action.LoadPlan(template))
            add(Action.DeleteHistory(listOf("a", "e")))
            for (i in 0 until 8) add(Action.AddDay("m$i", "M$i"))
            add(Action.Reset)
        }
        val steps = fixture("reducer.json").jsonArray
        assertEquals(steps.size, actions.size)
        var state = AppState()
        actions.forEachIndexed { i, action ->
            state = reduce(state, action)
            // Key order inside objects may differ from the JS objects; compare as JSON values.
            check(Json.parseToJsonElement(steps[i].jsonObject["state"]!!.jsonPrimitive.content), Json.parseToJsonElement(serialize(state)), "step $i $action")
        }
    }

    @Test fun template() {
        var counter = 0
        val days: List<Day> = templateDays(FIVE_DAY_SPLIT) { "t${counter++}" }
        check(fixture("templates.json"), arr(days.map { d -> obj("id" to s(d.id), "name" to s(d.name), "exercises" to arr(d.exercises.map(::exercise))) }), "templates")
    }

    @Suppress("unused")
    private val unusedImports = listOf(Settings(), Theme.SYSTEM)
}
