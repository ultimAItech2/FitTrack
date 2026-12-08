package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.ArchivedExercise
import io.github.ultimaitech2.fittrack.model.BodyWeightEntry
import io.github.ultimaitech2.fittrack.model.Day
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.MAX_DAYS
import io.github.ultimaitech2.fittrack.model.MAX_EXTRAS
import io.github.ultimaitech2.fittrack.model.MAX_REST_SECONDS
import io.github.ultimaitech2.fittrack.model.Plan
import io.github.ultimaitech2.fittrack.model.STATE_VERSION
import io.github.ultimaitech2.fittrack.model.Session
import io.github.ultimaitech2.fittrack.model.SetEntry
import io.github.ultimaitech2.fittrack.model.Settings
import io.github.ultimaitech2.fittrack.model.Theme
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.model.sessionKey
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// The backup file, the app's own storage and the data of the earlier web
// version share one JSON format. Reading is lenient: broken records are
// dropped rather than failing the whole import.

class BackupException(message: String) : Exception(message)

private fun JsonElement?.obj(): JsonObject? = this as? JsonObject

private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonElement?.num(): Double? {
    val p = this as? JsonPrimitive ?: return null
    if (p.isString) return null
    return p.content.toDoubleOrNull()?.takeIf { it.isFinite() }
}

private fun JsonElement?.bool(): Boolean? {
    val p = this as? JsonPrimitive ?: return null
    if (p.isString) return null
    return when (p.content) {
        "true" -> true
        "false" -> false
        else -> null
    }
}

private fun text(v: JsonElement?, fallback: String = ""): String = v.str()?.let { if (it.length > 200) it.substring(0, 200) else it } ?: fallback

private fun numberOrNull(v: JsonElement?): Double? = v.num()?.takeIf { it >= 0 }

private fun readRest(v: JsonElement?): Int? = numberOrNull(v)?.let { minOf(MAX_REST_SECONDS.toDouble(), jsRound(it)).toInt() }

private fun readExercise(raw: JsonElement?): Exercise? {
    val o = raw.obj() ?: return null
    val id = o["id"].str()
    if (id.isNullOrEmpty()) return null
    val sets = o["targetSets"].num()?.let { jsRound(it) } ?: 3.0
    return Exercise(
        id = id,
        name = text(o["name"], "Exercise"),
        targetSets = minOf(12.0, maxOf(1.0, if (sets == 0.0) 3.0 else sets)).toInt(),
        targetReps = text(o["targetReps"]),
        note = text(o["note"]),
        restSeconds = readRest(o["restSeconds"]),
        bodyweight = o["bodyweight"].bool() == true,
    )
}

private fun readExtras(raw: JsonElement?): List<Exercise> {
    val list = raw as? JsonArray ?: return emptyList()
    val extras = mutableListOf<Exercise>()
    val seen = HashSet<String>()
    for (item in list) {
        val exercise = readExercise(item)
        if (exercise == null || exercise.id in seen || extras.size >= MAX_EXTRAS) continue
        seen += exercise.id
        val replaces = item.obj()?.get("replaces").str()?.takeIf { it.isNotEmpty() }
        extras += exercise.copy(replaces = replaces)
    }
    return extras
}

private fun readBodyWeights(raw: JsonElement?): List<BodyWeightEntry> {
    val list = raw as? JsonArray ?: return emptyList()
    val byDate = LinkedHashMap<String, Double>()
    for (item in list) {
        val o = item.obj() ?: continue
        val date = o["date"].str()
        if (!isDateKey(date)) continue
        val kg = numberOrNull(o["kg"])
        if (kg != null && kg > 0 && kg <= 1000) byDate[date!!] = kg
    }
    return byDate.map { (date, kg) -> BodyWeightEntry(date, kg) }.sortedBy { it.date }
}

private fun readDay(raw: JsonElement?): Day? {
    val o = raw.obj() ?: return null
    val id = o["id"].str()
    if (id.isNullOrEmpty()) return null
    val exercises = (o["exercises"] as? JsonArray)?.mapNotNull(::readExercise).orEmpty()
    return Day(id, text(o["name"], "Day"), exercises)
}

private fun readSets(raw: JsonElement?): List<SetEntry> {
    val list = raw as? JsonArray ?: return emptyList()
    return list.mapNotNull { it.obj() }.take(30).map { SetEntry(numberOrNull(it["weight"]), numberOrNull(it["reps"])) }
}

private const val EPOCH = "1970-01-01T00:00:00.000Z"

private fun readSession(raw: JsonElement?): Session? {
    val o = raw.obj() ?: return null
    val weekKey = o["weekKey"].str()
    val dayId = o["dayId"].str()
    if (!isWeekKey(weekKey) || dayId == null) return null
    val entries = LinkedHashMap<String, List<SetEntry>>()
    o["entries"].obj()?.forEach { (exerciseId, sets) ->
        val parsed = readSets(sets)
        if (parsed.isNotEmpty()) entries[exerciseId] = parsed
    }
    val extras = readExtras(o["extras"])
    if (entries.isEmpty() && extras.isEmpty()) return null
    return Session(weekKey!!, dayId, text(o["updatedAt"], EPOCH), entries, extras)
}

/**
 * Turns unknown data (a backup file or whatever is in storage) into a valid
 * state. Throws a BackupException when it is not FitTrack data at all.
 */
fun parseState(raw: JsonElement?): AppState {
    val o = raw.obj()
    val days = o?.get("plan").obj()?.get("days") as? JsonArray
    if (o == null || days == null) throw BackupException("This file is not a FitTrack backup.")
    val version = o["version"].num()
    if (version != null && version > STATE_VERSION) throw BackupException("This backup was made with a newer version of FitTrack.")

    val planDays = mutableListOf<Day>()
    val seenDays = HashSet<String>()
    for (rawDay in days.take(MAX_DAYS)) {
        val day = readDay(rawDay) ?: continue
        if (seenDays.add(day.id)) planDays += day
    }

    val sessions = LinkedHashMap<String, Session>()
    o["sessions"].obj()?.values?.forEach { rawSession ->
        readSession(rawSession)?.let { sessions[sessionKey(it.weekKey, it.dayId)] = it }
    }

    val archived = (o["archived"] as? JsonArray).orEmpty().mapNotNull { item ->
        val a = item.obj() ?: return@mapNotNull null
        val id = a["id"].str()
        if (id.isNullOrEmpty()) null
        else ArchivedExercise(id, text(a["name"], "Exercise"), text(a["dayName"]), a["bodyweight"].bool() == true)
    }

    var settings = Settings()
    o["settings"].obj()?.let { s ->
        WeightUnit.entries.find { it.key == s["unit"].str() }?.let { settings = settings.copy(unit = it) }
        Theme.entries.find { it.key == s["theme"].str() }?.let { settings = settings.copy(theme = it) }
        readRest(s["restSeconds"])?.let { settings = settings.copy(restSeconds = it) }
        s["restSound"].bool()?.let { settings = settings.copy(restSound = it) }
    }

    return AppState(Plan(planDays), sessions, archived, readBodyWeights(o["bodyWeights"]), settings)
}

fun parseBackup(json: String): AppState {
    val raw = try {
        Json.parseToJsonElement(json)
    } catch (e: Exception) {
        throw BackupException("This file could not be read. It is not valid JSON.")
    }
    return parseState(raw)
}

// ---------- Writing ----------

/** A JSON value to write; keeps key order, unlike a plain map. */
private sealed interface Out {
    data class Obj(val fields: List<Pair<String, Out>>) : Out
    data class Arr(val items: List<Out>) : Out
    data class Str(val value: String) : Out
    data class Num(val value: Double) : Out
    data class Bool(val value: Boolean) : Out
    data object Null : Out
}

private fun obj(vararg fields: Pair<String, Out>?) = Out.Obj(fields.filterNotNull())

private fun exerciseOut(e: Exercise) = obj(
    "id" to Out.Str(e.id),
    "name" to Out.Str(e.name),
    "targetSets" to Out.Num(e.targetSets.toDouble()),
    "targetReps" to Out.Str(e.targetReps),
    "note" to Out.Str(e.note),
    e.restSeconds?.let { "restSeconds" to Out.Num(it.toDouble()) },
    if (e.bodyweight) "bodyweight" to Out.Bool(true) else null,
    e.replaces?.let { "replaces" to Out.Str(it) },
)

private fun num(v: Double?) = if (v == null) Out.Null else Out.Num(v)

private fun stateOut(state: AppState) = obj(
    "version" to Out.Num(STATE_VERSION.toDouble()),
    "plan" to obj(
        "days" to Out.Arr(
            state.plan.days.map { d -> obj("id" to Out.Str(d.id), "name" to Out.Str(d.name), "exercises" to Out.Arr(d.exercises.map(::exerciseOut))) },
        ),
    ),
    "sessions" to Out.Obj(
        state.sessions.map { (key, s) ->
            key to obj(
                "weekKey" to Out.Str(s.weekKey),
                "dayId" to Out.Str(s.dayId),
                "updatedAt" to Out.Str(s.updatedAt),
                "entries" to Out.Obj(
                    s.entries.map { (id, sets) -> id to Out.Arr(sets.map { obj("weight" to num(it.weight), "reps" to num(it.reps)) }) },
                ),
                if (s.extras.isNotEmpty()) "extras" to Out.Arr(s.extras.map(::exerciseOut)) else null,
            )
        },
    ),
    "archived" to Out.Arr(
        state.archived.map { a ->
            obj(
                "id" to Out.Str(a.id),
                "name" to Out.Str(a.name),
                "dayName" to Out.Str(a.dayName),
                if (a.bodyweight) "bodyweight" to Out.Bool(true) else null,
            )
        },
    ),
    "bodyWeights" to Out.Arr(state.bodyWeights.map { obj("date" to Out.Str(it.date), "kg" to Out.Num(it.kg)) }),
    "settings" to obj(
        "unit" to Out.Str(state.settings.unit.key),
        "theme" to Out.Str(state.settings.theme.key),
        "restSeconds" to Out.Num(state.settings.restSeconds.toDouble()),
        "restSound" to Out.Bool(state.settings.restSound),
    ),
)

/** JSON.stringify's string escaping. */
private fun StringBuilder.quote(s: String) {
    append('"')
    var i = 0
    while (i < s.length) {
        val c = s[i]
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\b' -> append("\\b")
            c == '\u000C' -> append("\\f")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
            Character.isHighSurrogate(c) && i + 1 < s.length && Character.isLowSurrogate(s[i + 1]) -> {
                append(c).append(s[i + 1])
                i++
            }
            Character.isSurrogate(c) -> append("\\u").append(c.code.toString(16))
            else -> append(c)
        }
        i++
    }
    append('"')
}

private fun StringBuilder.write(v: Out, indent: String?, depth: Int) {
    fun newline(d: Int) {
        if (indent != null) append('\n').append(indent.repeat(d))
    }
    when (v) {
        is Out.Str -> quote(v.value)
        is Out.Num -> append(if (v.value.isFinite()) jsNumber(v.value) else "null")
        is Out.Bool -> append(v.value)
        Out.Null -> append("null")
        is Out.Arr -> {
            if (v.items.isEmpty()) return run { append("[]") }
            append('[')
            v.items.forEachIndexed { i, item ->
                if (i > 0) append(',')
                newline(depth + 1)
                write(item, indent, depth + 1)
            }
            newline(depth)
            append(']')
        }
        is Out.Obj -> {
            if (v.fields.isEmpty()) return run { append("{}") }
            append('{')
            v.fields.forEachIndexed { i, (key, value) ->
                if (i > 0) append(',')
                newline(depth + 1)
                quote(key)
                append(if (indent != null) ": " else ":")
                write(value, indent, depth + 1)
            }
            newline(depth)
            append('}')
        }
    }
}

/** The backup file: indented like JSON.stringify(state, null, 2). */
fun serialize(state: AppState): String = StringBuilder().apply { write(stateOut(state), "  ", 0) }.toString()

/** The same data without whitespace, for the app's own storage. */
fun serializeCompact(state: AppState): String = StringBuilder().apply { write(stateOut(state), null, 0) }.toString()
