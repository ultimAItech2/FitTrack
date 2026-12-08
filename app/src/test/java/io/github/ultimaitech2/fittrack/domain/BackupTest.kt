package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.ArchivedExercise
import io.github.ultimaitech2.fittrack.model.BodyWeightEntry
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.MAX_DAYS
import io.github.ultimaitech2.fittrack.model.SetEntry
import io.github.ultimaitech2.fittrack.model.Settings
import io.github.ultimaitech2.fittrack.model.Theme
import io.github.ultimaitech2.fittrack.model.WeightUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of src/lib/backup.test.ts. */
class BackupTest {
    private fun sample(): AppState {
        var s = AppState()
        s = reduce(s, Action.AddDay("d1", "Push"))
        s = reduce(s, Action.AddExercise("d1", Exercise("e1", "Bench press", 3, "8", "")))
        s = reduce(
            s,
            Action.SetSets(
                "2026-W48", "d1", "e1",
                listOf(SetEntry(80.0, 8.0), SetEntry(80.0, null)),
                "2026-11-29T10:00:00.000Z",
            ),
        )
        return reduce(s, Action.SetSettings { it.copy(unit = WeightUnit.LB, theme = Theme.DARK) })
    }

    // ---- Helpers standing in for JSON.parse / mutate / JSON.stringify ----

    private fun raw(s: AppState): JsonElement = Json.parseToJsonElement(serialize(s))

    /** Replaces the value at `path` with fn(old); a null result deletes the key. */
    private fun JsonElement.edit(vararg path: String, fn: (JsonElement?) -> JsonElement?): JsonElement =
        update(this, path.toList(), fn)!!

    private fun update(e: JsonElement?, path: List<String>, fn: (JsonElement?) -> JsonElement?): JsonElement? {
        if (path.isEmpty()) return fn(e)
        val o = e as JsonObject
        val m = LinkedHashMap<String, JsonElement>(o)
        val v = update(o[path[0]], path.drop(1), fn)
        if (v == null) m.remove(path[0]) else m[path[0]] = v
        return JsonObject(m)
    }

    private fun JsonElement?.push(vararg items: JsonElement): JsonElement = JsonArray((this as JsonArray) + items)

    private fun obj(vararg fields: Pair<String, Any?>): JsonObject = JsonObject(
        fields.associate { (k, v) ->
            k to when (v) {
                null -> JsonNull
                is JsonElement -> v
                is String -> JsonPrimitive(v)
                is Number -> JsonPrimitive(v)
                is Boolean -> JsonPrimitive(v)
                else -> error("unsupported $v")
            }
        },
    )

    // ---- backup ----

    @Test
    fun `round-trips a state unchanged`() {
        val s = sample()
        assertEquals(s, parseBackup(serialize(s)))
    }

    @Test
    fun `rejects files that are not backups`() {
        assertThrows(BackupException::class.java) { parseBackup("not json") }
        assertThrows(BackupException::class.java) { parseBackup("[]") }
        assertThrows(BackupException::class.java) { parseBackup("""{"hello":"world"}""") }
        val newer = raw(sample()).edit("version") { JsonPrimitive(2) }
        val e = assertThrows(BackupException::class.java) { parseBackup(newer.toString()) }
        assertTrue(e.message!!.contains("newer version"))
    }

    @Test
    fun `drops broken records instead of failing`() {
        val json = raw(sample())
            .edit("plan", "days") { it.push(buildJsonObject { put("name", "no id") }, JsonNull) }
            .edit("sessions", "bad") { obj("weekKey" to "nonsense", "dayId" to "d1", "entries" to obj()) }
            .edit("sessions", "2026-W48|d1", "entries", "e1") { it.push(obj("weight" to -5, "reps" to "x"), JsonPrimitive("junk")) }
            .edit("settings", "unit") { JsonPrimitive("stone") }
        val s = parseBackup(json.toString())
        assertEquals(1, s.plan.days.size)
        assertEquals(listOf("2026-W48|d1"), s.sessions.keys.toList())
        assertEquals(
            listOf(SetEntry(80.0, 8.0), SetEntry(80.0, null), SetEntry(null, null)),
            s.sessions["2026-W48|d1"]!!.entries["e1"],
        )
        assertEquals(WeightUnit.KG, s.settings.unit)
    }

    @Test
    fun `never loads more than seven days`() {
        val json = raw(sample()).edit("plan", "days") {
            JsonArray(List(10) { i -> obj("id" to "d$i", "name" to "Day $i", "exercises" to JsonArray(emptyList())) })
        }
        assertEquals(MAX_DAYS, parseBackup(json.toString()).plan.days.size)
    }

    // ---- plan rules ----

    @Test
    fun `allows between one and seven days`() {
        var s = AppState()
        for (i in 0 until 9) s = reduce(s, Action.AddDay("d$i", "Day ${i + 1}"))
        assertEquals(7, s.plan.days.size)
        for (i in 0 until 9) s = reduce(s, Action.DeleteDay("d$i", true))
        assertEquals(1, s.plan.days.size)
    }

    @Test
    fun `edits, reorders and removes exercises`() {
        var s = sample()
        s = reduce(s, Action.AddExercise("d1", Exercise("e2", "Fly", 2, "12", "")))
        s = reduce(s, Action.MoveExercise("d1", "e2", -1))
        assertEquals(listOf("e2", "e1"), s.plan.days[0].exercises.map { it.id })
        s = reduce(s, Action.UpdateExercise("d1", Exercise("e2", "Cable fly", 4, "15", "slow")))
        assertEquals("Cable fly", s.plan.days[0].exercises[0].name)
        assertEquals(4, s.plan.days[0].exercises[0].targetSets)
        s = reduce(s, Action.DeleteExercise("d1", "e2", false))
        assertEquals(listOf("e1"), s.plan.days[0].exercises.map { it.id })
        assertEquals(emptyList<ArchivedExercise>(), s.archived) // nothing was logged for it
    }

    @Test
    fun `removes a session once its last set is cleared`() {
        var s = sample()
        s = reduce(s, Action.SetSets("2026-W48", "d1", "e1", listOf(SetEntry(null, null)), "x"))
        assertTrue(s.sessions.isEmpty())
    }

    // ---- newer data ----

    private fun full(): AppState {
        var s = sample()
        s = reduce(s, Action.AddExercise("d1", Exercise("e2", "Dips", 3, "8-12", "", restSeconds = 120, bodyweight = true)))
        s = reduce(
            s,
            Action.AddExtra(
                "2026-W48", "d1",
                Exercise("x1", "Dumbbell press", 3, "10", "", replaces = "e1"),
                "2026-11-29T10:05:00.000Z",
            ),
        )
        s = reduce(s, Action.SetBodyWeight("2026-11-29", 80.4))
        s = reduce(s, Action.SetBodyWeight("2026-11-22", 81.0))
        return reduce(s, Action.SetSettings { it.copy(restSeconds = 150, restSound = false) })
    }

    @Test
    fun `round-trips rest times, body weight and one-off exercises`() {
        val s = full()
        assertEquals(listOf("2026-11-22", "2026-11-29"), s.bodyWeights.map { it.date })
        assertEquals(s, parseBackup(serialize(s)))
    }

    @Test
    fun `reads a backup from before these existed`() {
        val old = raw(sample())
            .edit("bodyWeights") { null }
            .edit("settings", "restSeconds") { null }
            .edit("settings", "restSound") { null }
        val s = parseBackup(old.toString())
        assertEquals(emptyList<BodyWeightEntry>(), s.bodyWeights)
        assertEquals(Settings(unit = WeightUnit.LB, theme = Theme.DARK, restSeconds = 90, restSound = true), s.settings)
    }

    @Test
    fun `drops broken body weights and keeps one per day`() {
        val json = raw(sample()).edit("bodyWeights") {
            JsonArray(
                listOf(
                    obj("date" to "2026-11-29", "kg" to 80),
                    obj("date" to "2026-11-29", "kg" to 81),
                    obj("date" to "2026-02-30", "kg" to 80),
                    obj("date" to "2026-11-28", "kg" to -3),
                    obj("date" to "2026-11-27", "kg" to "heavy"),
                    obj("date" to "2026-11-20", "kg" to 82),
                    JsonPrimitive("nonsense"),
                ),
            )
        }
        assertEquals(
            listOf(BodyWeightEntry("2026-11-20", 82.0), BodyWeightEntry("2026-11-29", 81.0)),
            parseBackup(json.toString()).bodyWeights,
        )
    }

    @Test
    fun `keeps a day that only has a one-off exercise and nothing logged yet`() {
        var s = AppState()
        s = reduce(s, Action.AddDay("d1", "Push"))
        s = reduce(s, Action.AddExtra("2026-W48", "d1", Exercise("x1", "Face pulls", 2, "", ""), "2026-11-29T10:05:00.000Z"))
        assertEquals(1, parseBackup(serialize(s)).sessions["2026-W48|d1"]!!.extras.size)
    }

    // ---- one-off exercises ----

    private val at = "2026-11-29T10:00:00.000Z"
    private val week = "2026-W48"
    private val dayId = "d1"
    private fun extra(id: String, name: String, replaces: String? = null) = Exercise(id, name, 3, "", "", replaces = replaces)

    @Test
    fun `adds and removes them together with their sets`() {
        var s = sample()
        s = reduce(s, Action.AddExtra(week, dayId, extra("x1", "Face pulls"), at))
        s = reduce(s, Action.SetSets(week, dayId, "x1", listOf(SetEntry(20.0, 15.0)), at))
        assertEquals(1, s.sessions["2026-W48|d1"]!!.extras.size)
        assertEquals(1, s.sessions["2026-W48|d1"]!!.entries["x1"]!!.size)
        s = reduce(s, Action.RemoveExtra(week, dayId, "x1", at))
        // TS: extras is undefined; Kotlin keeps an empty list.
        assertTrue(s.sessions["2026-W48|d1"]!!.extras.isEmpty())
        assertEquals(setOf("e1"), s.sessions["2026-W48|d1"]!!.entries.keys)
    }

    @Test
    fun `allows one stand-in per planned exercise`() {
        var s = sample()
        s = reduce(s, Action.AddExtra(week, dayId, extra("x1", "Dumbbell press", "e1"), at))
        s = reduce(s, Action.AddExtra(week, dayId, extra("x2", "Machine press", "e1"), at))
        assertEquals(listOf("x1"), s.sessions["2026-W48|d1"]!!.extras.map { it.id })
    }

    @Test
    fun `keeps them when logged sets are cleared, and drops the day once both are gone`() {
        var s = AppState()
        s = reduce(s, Action.AddDay("d1", "Push"))
        s = reduce(s, Action.AddExtra(week, dayId, extra("x1", "Face pulls"), at))
        s = reduce(s, Action.SetSets(week, dayId, "x1", listOf(SetEntry(20.0, 15.0)), at))
        s = reduce(s, Action.SetSets(week, dayId, "x1", listOf(SetEntry(null, null)), at))
        assertEquals(1, s.sessions["2026-W48|d1"]!!.extras.size)
        s = reduce(s, Action.RemoveExtra(week, dayId, "x1", at))
        assertTrue(s.sessions.isEmpty())
    }

    @Test
    fun `disappear when their history is deleted`() {
        var s = sample()
        s = reduce(s, Action.AddExtra(week, dayId, extra("x1", "Face pulls"), at))
        s = reduce(s, Action.SetSets(week, dayId, "x1", listOf(SetEntry(20.0, 15.0)), at))
        s = reduce(s, Action.DeleteHistory(listOf("x1")))
        // TS: extras is undefined; Kotlin keeps an empty list.
        assertTrue(s.sessions["2026-W48|d1"]!!.extras.isEmpty())
        assertEquals(listOf("e1"), s.sessions["2026-W48|d1"]!!.entries.keys.toList())
    }

    // ---- body weight entries ----

    @Test
    fun `keeps one per day, oldest first`() {
        var s = AppState()
        s = reduce(s, Action.SetBodyWeight("2026-11-29", 80.0))
        s = reduce(s, Action.SetBodyWeight("2026-11-20", 81.0))
        s = reduce(s, Action.SetBodyWeight("2026-11-29", 79.8))
        assertEquals(listOf(BodyWeightEntry("2026-11-20", 81.0), BodyWeightEntry("2026-11-29", 79.8)), s.bodyWeights)
        s = reduce(s, Action.DeleteBodyWeight("2026-11-20"))
        assertEquals(listOf(BodyWeightEntry("2026-11-29", 79.8)), s.bodyWeights)
    }

    @Test
    fun `are removed by "delete everything"`() {
        var s = reduce(AppState(), Action.SetBodyWeight("2026-11-29", 80.0))
        s = reduce(s, Action.Reset)
        assertEquals(emptyList<BodyWeightEntry>(), s.bodyWeights)
    }
}
