package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.Day
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.Session
import io.github.ultimaitech2.fittrack.model.SetEntry
import io.github.ultimaitech2.fittrack.model.sessionKey

// Everything the Progress pages and the log show is computed here from the
// stored sets. See README.md for the rules in plain words.

data class CompleteSet(
    /** Kilograms. 0 means bodyweight. */
    val weight: Double,
    val reps: Double,
)

/** A set counts once it has reps. An empty weight is read as bodyweight. */
fun completeSets(sets: List<SetEntry>?): List<CompleteSet> =
    sets.orEmpty().mapNotNull { s -> if (s.reps != null && s.reps > 0) CompleteSet(s.weight ?: 0.0, s.reps) else null }

/** Estimated one-rep max, Epley formula. A single rep is taken as lifted. */
fun e1rm(weight: Double, reps: Double): Double = if (reps <= 1) weight else weight * (1 + reps / 30)

private val SPACES = Regex("""\s+""")

/** Exercises with the same name share one progress history, whatever day they are on. */
fun nameKey(name: String): String = name.trim().lowercase().replace(SPACES, " ")

private data class Known(val id: String, val name: String, val planned: Boolean, val bodyweight: Boolean)

/** Every exercise that can have logged sets: the plan, archived ones and one-off exercises of single days. */
private fun knownExercises(state: AppState): List<Known> = buildList {
    for (day in state.plan.days) for (e in day.exercises) add(Known(e.id, e.name, true, e.bodyweight))
    for (a in state.archived) add(Known(a.id, a.name, false, a.bodyweight))
    for (session in state.sessions.values) for (e in session.extras) add(Known(e.id, e.name, false, e.bodyweight))
}

/** What is needed to turn a logged set into the weight that was actually moved. */
class Loads(
    /** Body weight in kilograms for a week, 0 when none is logged. */
    val bodyAt: (String) -> Double,
    /** Exercises whose entered weight comes on top of the body weight. */
    val onBody: Set<String>,
)

private val NO_BODY = Loads({ 0.0 }, emptySet())

fun loadsOf(state: AppState): Loads {
    if (state.bodyWeights.isEmpty()) return NO_BODY
    val onBody = knownExercises(state).filter { it.bodyweight }.map { it.id }.toSet()
    return Loads(bodyWeightByWeek(state.bodyWeights), onBody)
}

/** Body weight to count for a set: always for a set without weight, and for weighted sets of body weight exercises. */
private fun bodyShare(set: CompleteSet, body: Double, onBody: Boolean): Double =
    if (onBody || set.weight == 0.0) body else 0.0

data class WeekStat(
    val weekKey: String,
    val index: Int,
    val sets: List<CompleteSet>,
    val bestE1rm: Double,
    /** The set behind bestE1rm. */
    val bestSet: CompleteSet,
    val topWeight: Double,
    /** Most reps done at topWeight. */
    val topWeightReps: Double,
    val maxReps: Double,
    val volume: Double,
    val totalReps: Double,
)

/** `bodyVolume` is the part of the volume that comes from body weight, if any. */
fun weekStat(weekKey: String, sets: List<CompleteSet>, bodyVolume: Double = 0.0): WeekStat {
    var bestSet = sets[0]
    var bestE1rm = -1.0
    var topWeight = -1.0
    var topWeightReps = 0.0
    var maxReps = 0.0
    var volume = 0.0
    var totalReps = 0.0
    for (s in sets) {
        val est = e1rm(s.weight, s.reps)
        if (est > bestE1rm || (est == bestE1rm && s.reps > bestSet.reps)) {
            bestE1rm = est
            bestSet = s
        }
        if (s.weight > topWeight) {
            topWeight = s.weight
            topWeightReps = s.reps
        } else if (s.weight == topWeight && s.reps > topWeightReps) {
            topWeightReps = s.reps
        }
        if (s.reps > maxReps) maxReps = s.reps
        volume += s.weight * s.reps
        totalReps += s.reps
    }
    return WeekStat(weekKey, weekIndex(weekKey), sets, bestE1rm, bestSet, topWeight, topWeightReps, maxReps, volume + bodyVolume, totalReps)
}

data class ExerciseProgress(
    val key: String,
    val name: String,
    val ids: List<String>,
    /** No longer in the plan. */
    val archived: Boolean,
    /** Every logged set was without added weight, so reps are the measure. */
    val bodyweight: Boolean,
    /** The volume includes body weight. */
    val bodyLoad: Boolean,
    /** Weeks with at least one logged set, oldest first. */
    val weeks: List<WeekStat>,
)

/** The number that stands for "how strong" in a given week. */
fun metric(p: ExerciseProgress, w: WeekStat): Double = if (p.bodyweight) w.maxReps else w.bestE1rm

private class Group(val key: String, var name: String, var archived: Boolean) {
    val ids = LinkedHashSet<String>()
    val byWeek = LinkedHashMap<String, MutableList<CompleteSet>>()
    val bodyVolume = LinkedHashMap<String, Double>()
}

/** One progress history per exercise name, plan order first, then the ones outside the plan. */
fun buildProgress(state: AppState): List<ExerciseProgress> {
    val groups = LinkedHashMap<String, Group>()
    val byId = HashMap<String, Group>()
    val loads = loadsOf(state)

    for (e in knownExercises(state)) {
        val key = nameKey(e.name)
        val group = groups.getOrPut(key) { Group(key, e.name, !e.planned) }
        if (e.planned && group.archived) {
            group.archived = false
            group.name = e.name
        }
        group.ids.add(e.id)
        byId[e.id] = group
    }

    for (session in state.sessions.values) {
        val body = loads.bodyAt(session.weekKey)
        for ((exerciseId, sets) in session.entries) {
            val group = byId[exerciseId]
            val done = completeSets(sets)
            if (group == null || done.isEmpty()) continue
            group.byWeek.getOrPut(session.weekKey) { mutableListOf() }.addAll(done)
            val onBody = exerciseId in loads.onBody
            val extra = done.fold(0.0) { sum, s -> sum + bodyShare(s, body, onBody) * s.reps }
            if (extra > 0) group.bodyVolume[session.weekKey] = (group.bodyVolume[session.weekKey] ?: 0.0) + extra
        }
    }

    val all = groups.values.map { g ->
        val weeks = g.byWeek.entries
            .map { (weekKey, sets) -> weekStat(weekKey, sets, g.bodyVolume[weekKey] ?: 0.0) }
            .sortedBy { it.index }
        ExerciseProgress(
            key = g.key,
            name = g.name,
            ids = g.ids.toList(),
            archived = g.archived,
            bodyweight = weeks.isNotEmpty() && weeks.all { it.topWeight == 0.0 },
            bodyLoad = g.bodyVolume.isNotEmpty(),
            weeks = weeks,
        )
    }
    return all.filter { !it.archived } + all.filter { it.archived }
}

enum class TrendDir { UP, FLAT, DOWN, NEW }

data class Trend(
    val dir: TrendDir,
    /** Signed percentage change. */
    val pct: Double,
    /** Weeks between the two compared results. */
    val span: Int,
)

private const val FLAT_BAND_PCT = 1.0
private const val TREND_WEEKS = 4

/** Latest result against the most recent one at least four weeks older (or the first one). */
fun trendOf(p: ExerciseProgress): Trend {
    val ws = p.weeks
    if (ws.size < 2) return Trend(TrendDir.NEW, 0.0, 0)
    val last = ws.last()
    var base = ws[0]
    for (i in ws.size - 2 downTo 0) {
        if (last.index - ws[i].index >= TREND_WEEKS) {
            base = ws[i]
            break
        }
    }
    val from = metric(p, base)
    val to = metric(p, last)
    val span = last.index - base.index
    if (from <= 0) return Trend(if (to > 0) TrendDir.UP else TrendDir.FLAT, 0.0, span)
    val pct = (to - from) / from * 100
    val dir = if (pct > FLAT_BAND_PCT) TrendDir.UP else if (pct < -FLAT_BAND_PCT) TrendDir.DOWN else TrendDir.FLAT
    return Trend(dir, pct, span)
}

/** How many logged weeks have passed since the best result was first reached. */
fun weeksSinceBest(p: ExerciseProgress): Int {
    var best = Double.NEGATIVE_INFINITY
    var bestAt = 0
    p.weeks.forEachIndexed { i, w ->
        val m = metric(p, w)
        if (m > best) {
            best = m
            bestAt = i
        }
    }
    return if (p.weeks.isEmpty()) 0 else p.weeks.size - 1 - bestAt
}

data class SetAt(val weight: Double, val reps: Double, val weekKey: String)
data class E1rmRecord(val value: Double, val weight: Double, val reps: Double, val weekKey: String)
data class VolumeRecord(val volume: Double, val weekKey: String)

data class Records(
    val heaviest: SetAt?,
    val bestE1rm: E1rmRecord?,
    val mostReps: SetAt?,
    val bestVolume: VolumeRecord?,
    /** Best reps at each of the five heaviest weights used. */
    val repsByWeight: List<SetAt>,
)

fun recordsOf(p: ExerciseProgress): Records {
    var heaviest: SetAt? = null
    var bestE1rm: E1rmRecord? = null
    var mostReps: SetAt? = null
    var bestVolume: VolumeRecord? = null
    val byWeight = LinkedHashMap<Double, SetAt>()
    for (w in p.weeks) {
        for (s in w.sets) {
            val here = SetAt(s.weight, s.reps, w.weekKey)
            val h = heaviest
            if (h == null || s.weight > h.weight || (s.weight == h.weight && s.reps > h.reps)) heaviest = here
            val est = e1rm(s.weight, s.reps)
            if (bestE1rm == null || est > bestE1rm.value) bestE1rm = E1rmRecord(est, s.weight, s.reps, w.weekKey)
            if (mostReps == null || s.reps > mostReps.reps) mostReps = here
            val known = byWeight[s.weight]
            if (known == null || s.reps > known.reps) byWeight[s.weight] = here
        }
        if (bestVolume == null || w.volume > bestVolume.volume) bestVolume = VolumeRecord(w.volume, w.weekKey)
    }
    if (p.bodyweight) return Records(null, null, mostReps, null, emptyList())
    return Records(heaviest, bestE1rm, mostReps, bestVolume, byWeight.values.sortedByDescending { it.weight }.take(5))
}

enum class RecordKind { WEIGHT, E1RM, REPS }

data class RecordEvent(
    val key: String,
    val name: String,
    val weekKey: String,
    val index: Int,
    /** WEIGHT: heaviest load so far. E1RM: best estimated max. REPS: most reps (bodyweight). */
    val kind: RecordKind,
    val set: CompleteSet,
    val value: Double,
)

/** Every week in which an exercise beat all its earlier weeks. The first week never counts. */
fun recordEvents(progress: List<ExerciseProgress>): List<RecordEvent> {
    val events = mutableListOf<RecordEvent>()
    for (p in progress) {
        var bestMetric = Double.NEGATIVE_INFINITY
        var bestWeight = Double.NEGATIVE_INFINITY
        p.weeks.forEachIndexed { i, w ->
            val m = metric(p, w)
            if (i > 0 && m > bestMetric) {
                events += when {
                    p.bodyweight -> RecordEvent(p.key, p.name, w.weekKey, w.index, RecordKind.REPS, CompleteSet(0.0, w.maxReps), w.maxReps)
                    w.topWeight > bestWeight ->
                        RecordEvent(p.key, p.name, w.weekKey, w.index, RecordKind.WEIGHT, CompleteSet(w.topWeight, w.topWeightReps), w.topWeight)
                    else -> RecordEvent(p.key, p.name, w.weekKey, w.index, RecordKind.E1RM, w.bestSet, w.bestE1rm)
                }
            }
            bestMetric = maxOf(bestMetric, m)
            bestWeight = maxOf(bestWeight, w.topWeight)
        }
    }
    return events.sortedByDescending { it.index }
}

/** Weight × reps over every set of the session, body weight included where it applies. */
fun sessionVolume(session: Session, loads: Loads = NO_BODY): Double {
    val body = loads.bodyAt(session.weekKey)
    var total = 0.0
    for ((exerciseId, sets) in session.entries) {
        val onBody = exerciseId in loads.onBody
        for (s in completeSets(sets)) total += (s.weight + bodyShare(s, body, onBody)) * s.reps
    }
    return total
}

fun sessionTrained(session: Session?): Boolean = session != null && session.entries.values.any { completeSets(it).isNotEmpty() }

data class Slot(
    val exercise: Exercise,
    /** The planned exercise this one is done instead of. */
    val replaces: Exercise? = null,
    /** Belongs to this logged day only, not to the plan. */
    val extra: Boolean,
)

/** What a day consists of in one week: the planned exercises, each possibly swapped, then the ones added on the spot. */
fun sessionSlots(day: Day, session: Session?): List<Slot> {
    val extras = session?.extras.orEmpty()
    val used = HashSet<String>()
    val slots = day.exercises.map { planned ->
        val swap = extras.find { it.replaces == planned.id && it.id !in used }
        if (swap == null) Slot(planned, extra = false)
        else {
            used += swap.id
            Slot(swap, planned, extra = true)
        }
    }.toMutableList()
    for (x in extras) if (x.id !in used) slots += Slot(x, extra = true)
    return slots
}

enum class DayState { OPEN, PARTIAL, DONE }

data class DayStatus(
    val status: DayState,
    /** Planned exercises of the day (or their stand-ins) with at least one logged set. */
    val done: Int,
    val total: Int,
    val volume: Double,
)

fun dayStatus(state: AppState, weekKey: String, day: Day): DayStatus {
    val session = state.sessions[sessionKey(weekKey, day.id)]
    val logged = { slot: Slot -> completeSets(session?.entries?.get(slot.exercise.id)).isNotEmpty() }
    val slots = sessionSlots(day, session)
    val planned = slots.filter { !it.extra || it.replaces != null }
    val done = planned.count(logged)
    val total = planned.size
    val status = if (total > 0 && done >= total) DayState.DONE else if (slots.any(logged)) DayState.PARTIAL else DayState.OPEN
    return DayStatus(status, done, total, if (session != null) sessionVolume(session, loadsOf(state)) else 0.0)
}

data class WeekVolume(val weekKey: String, val index: Int, val volume: Double, val sessions: Int)

data class Summary(
    val currentWeek: String,
    val daysPlanned: Int,
    /** Planned days with at least one logged set this week. */
    val daysDone: Int,
    val volumeThisWeek: Double,
    val volumeLastWeek: Double,
    /** This week's volume against last week's, counting only the days already trained this week. */
    val likeForLikePct: Double?,
    /** Consecutive weeks with at least one workout. An empty current week does not break it. */
    val streak: Int,
    val totalSessions: Int,
    /** The last twelve weeks, oldest first, empty weeks included. */
    val weeklyVolume: List<WeekVolume>,
)

private const val CHART_WEEKS = 12

fun summarize(state: AppState, currentWeek: String): Summary {
    val current = weekIndex(currentWeek)
    val loads = loadsOf(state)
    val volumeByIndex = HashMap<Int, Double>()
    val sessionsByIndex = HashMap<Int, Int>()
    var totalSessions = 0
    for (session in state.sessions.values) {
        if (!sessionTrained(session)) continue
        totalSessions++
        val index = weekIndex(session.weekKey)
        volumeByIndex[index] = (volumeByIndex[index] ?: 0.0) + sessionVolume(session, loads)
        sessionsByIndex[index] = (sessionsByIndex[index] ?: 0) + 1
    }

    var daysDone = 0
    var sameDaysNow = 0.0
    var sameDaysBefore = 0.0
    val lastWeek = weekKeyFromIndex(current - 1)
    for (day in state.plan.days) {
        val now = state.sessions[sessionKey(currentWeek, day.id)]
        if (now == null || !sessionTrained(now)) continue
        daysDone++
        val before = state.sessions[sessionKey(lastWeek, day.id)]
        if (before != null && sessionTrained(before)) {
            sameDaysNow += sessionVolume(now, loads)
            sameDaysBefore += sessionVolume(before, loads)
        }
    }

    var streak = 0
    var cursor = if (current in volumeByIndex) current else current - 1
    while (cursor in volumeByIndex) {
        streak++
        cursor--
    }

    val weeklyVolume = (current - CHART_WEEKS + 1..current).map { i ->
        WeekVolume(weekKeyFromIndex(i), i, volumeByIndex[i] ?: 0.0, sessionsByIndex[i] ?: 0)
    }

    return Summary(
        currentWeek = currentWeek,
        daysPlanned = state.plan.days.size,
        daysDone = daysDone,
        volumeThisWeek = volumeByIndex[current] ?: 0.0,
        volumeLastWeek = volumeByIndex[current - 1] ?: 0.0,
        likeForLikePct = if (sameDaysBefore > 0) (sameDaysNow - sameDaysBefore) / sameDaysBefore * 100 else null,
        streak = streak,
        totalSessions = totalSessions,
        weeklyVolume = weeklyVolume,
    )
}

data class LastPerformance(val weekKey: String, val sets: List<CompleteSet>)

/** The most recent earlier week in which this exercise (or one with the same name) was logged. */
fun lastPerformance(state: AppState, exerciseId: String, beforeWeek: String): LastPerformance? {
    val known = knownExercises(state)
    val name = known.find { it.id == exerciseId }?.name ?: return null
    val key = nameKey(name)
    val ids = LinkedHashSet<String>().apply {
        add(exerciseId)
        for (e in known) if (nameKey(e.name) == key) add(e.id)
    }
    val before = weekIndex(beforeWeek)
    var bestIndex = 0
    var bestOwn = false
    var best: LastPerformance? = null
    for (session in state.sessions.values) {
        val index = weekIndex(session.weekKey)
        if (index >= before) continue
        for (id in ids) {
            val sets = completeSets(session.entries[id])
            if (sets.isEmpty()) continue
            val own = id == exerciseId
            if (best == null || index > bestIndex || (index == bestIndex && own && !bestOwn)) {
                best = LastPerformance(session.weekKey, sets)
                bestIndex = index
                bestOwn = own
            }
        }
    }
    return best
}

/** A starting point for an exercise picked by name. */
data class Template(
    val name: String,
    /** Part of the current plan. */
    val planned: Boolean,
    /** Null when only the name is known (archived exercises). */
    val targetSets: Int? = null,
    val targetReps: String? = null,
    val restSeconds: Int? = null,
    val bodyweight: Boolean = false,
)

/** Every exercise name the app has seen, once each, plan first. Used to suggest names while typing. */
fun exerciseTemplates(state: AppState): List<Template> {
    val byKey = LinkedHashMap<String, Template>()
    fun add(template: Template) {
        val key = nameKey(template.name)
        if (key.isEmpty() || key in byKey) return
        byKey[key] = template
    }
    for (day in state.plan.days) for (e in day.exercises) {
        add(Template(e.name, true, e.targetSets, e.targetReps, e.restSeconds, e.bodyweight))
    }
    val sessions = state.sessions.values.sortedByDescending { weekIndex(it.weekKey) }
    for (session in sessions) for (e in session.extras) {
        add(Template(e.name, false, e.targetSets, e.targetReps, e.restSeconds, e.bodyweight))
    }
    for (a in state.archived) add(Template(a.name, false, bodyweight = a.bodyweight))
    return byKey.values.toList()
}

enum class InsightKind { RECORD, UP, STALL, DOWN, INFO }

data class Insight(
    val kind: InsightKind,
    val text: String,
    /** Exercise to open when tapped. */
    val exerciseKey: String? = null,
)

private const val STALL_WEEKS = 3
private const val RECENT_WEEKS = 3
private const val MAX_RECORD_INSIGHTS = 2

private fun plural(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"
private fun plural(n: Double, word: String) = "${jsNumber(n)} $word${if (n == 1.0) "" else "s"}"
private fun pctText(pct: Double): String {
    val abs = Math.abs(pct)
    return "${jsNumber(if (abs >= 10) jsRound(abs) else jsRound(abs * 10) / 10)}%"
}

/** Short plain-language findings, most noteworthy first. `load` formats kilograms for display. */
fun buildInsights(progress: List<ExerciseProgress>, summary: Summary, load: (Double) -> String): List<Insight> {
    val current = weekIndex(summary.currentWeek)
    val out = mutableListOf<Insight>()
    val used = LinkedHashSet<String>()

    for (ev in recordEvents(progress)) {
        if (ev.index < current - 1 || ev.key in used) continue
        if (used.size >= MAX_RECORD_INSIGHTS) break
        used += ev.key
        val reps = jsNumber(ev.set.reps)
        val text = when (ev.kind) {
            RecordKind.REPS -> "New record: ${ev.name}, ${plural(ev.set.reps, "rep")}"
            RecordKind.WEIGHT -> "New record: ${ev.name}, ${load(ev.set.weight)} × $reps"
            RecordKind.E1RM -> "New best: ${ev.name}, ${load(ev.set.weight)} × $reps (est. max ${load(ev.value)})"
        }
        out += Insight(InsightKind.RECORD, text, ev.key)
    }

    val recent = progress.filter { !it.archived && it.weeks.size >= 2 && it.weeks.last().index >= current - RECENT_WEEKS }
    val trends = recent.map { it to trendOf(it) }

    for ((p, trend) in trends.filter { it.second.dir == TrendDir.UP && it.first.key !in used }.sortedByDescending { it.second.pct }.take(2)) {
        used += p.key
        out += Insight(InsightKind.UP, "${p.name} up ${pctText(trend.pct)} in ${plural(trend.span, "week")}", p.key)
    }
    for ((p, trend) in trends.filter { it.second.dir == TrendDir.DOWN && it.first.key !in used }.sortedBy { it.second.pct }.take(1)) {
        used += p.key
        out += Insight(InsightKind.DOWN, "${p.name} down ${pctText(trend.pct)} in ${plural(trend.span, "week")}", p.key)
    }
    val stalls = trends.map { it.first to weeksSinceBest(it.first) }
        .filter { it.second >= STALL_WEEKS && it.first.key !in used }
        .sortedByDescending { it.second }
        .take(1)
    for ((p, weeks) in stalls) {
        used += p.key
        out += Insight(InsightKind.STALL, "${p.name}: no new best in the last $weeks logged weeks", p.key)
    }

    if (summary.daysPlanned > 0 && summary.totalSessions > 0) {
        val left = summary.daysPlanned - summary.daysDone
        when {
            left == 0 -> out += Insight(InsightKind.INFO, "All ${plural(summary.daysPlanned, "planned day")} done this week")
            summary.streak >= 2 -> out += Insight(InsightKind.INFO, "${summary.streak}-week streak. ${plural(left, "day")} left this week")
            summary.streak == 0 -> out += Insight(InsightKind.INFO, "No workout logged this week or last week")
        }
    }
    return out
}

data class WeekChange(
    val weekKey: String,
    val index: Int,
    /** Heaviest weight that week (kg), or the most reps in a set for bodyweight exercises. */
    val value: Double,
    /** Reps done at that weight; equal to `value` for bodyweight exercises. */
    val reps: Double,
    /** Against the previous week this exercise was logged. Null for the first logged week. */
    val change: Double?,
    /** The same change in percent; null when there is nothing to compare with. */
    val changePct: Double?,
    /** Weeks since that previous logged week (1 = the week before). */
    val gap: Int?,
)

/** Heaviest set per logged week and how it changed from the previous logged week, oldest first. */
fun weekOverWeek(p: ExerciseProgress): List<WeekChange> = p.weeks.mapIndexed { i, w ->
    val value = if (p.bodyweight) w.maxReps else w.topWeight
    val reps = if (p.bodyweight) w.maxReps else w.topWeightReps
    val prev = p.weeks.getOrNull(i - 1) ?: return@mapIndexed WeekChange(w.weekKey, w.index, value, reps, null, null, null)
    val before = if (p.bodyweight) prev.maxReps else prev.topWeight
    val change = value - before
    WeekChange(w.weekKey, w.index, value, reps, change, if (before > 0) change / before * 100 else null, w.index - prev.index)
}

data class PreviousWorkout(val weekKey: String, val volume: Double)

data class WorkoutVolume(
    val dayId: String,
    /** The day's name in the plan, or "Workout" for a day no longer in it. */
    val dayName: String,
    val weekKey: String,
    val volume: Double,
    /** The same day the last time it was trained before this week. */
    val previous: PreviousWorkout?,
    /** Change against `previous` in percent. */
    val changePct: Double?,
)

private fun dayOrder(state: AppState): Map<String, Pair<String, Int>> =
    state.plan.days.withIndex().associate { (i, d) -> d.id to (d.name to i) }

private fun workoutVolume(state: AppState, session: Session, loads: Loads): WorkoutVolume {
    val volume = sessionVolume(session, loads)
    val index = weekIndex(session.weekKey)
    var previous: Session? = null
    for (other in state.sessions.values) {
        if (other.dayId != session.dayId || !sessionTrained(other)) continue
        val i = weekIndex(other.weekKey)
        if (i < index && (previous == null || i > weekIndex(previous.weekKey))) previous = other
    }
    val before = if (previous != null) sessionVolume(previous, loads) else 0.0
    return WorkoutVolume(
        dayId = session.dayId,
        dayName = dayOrder(state)[session.dayId]?.first ?: "Workout",
        weekKey = session.weekKey,
        volume = volume,
        previous = previous?.let { PreviousWorkout(it.weekKey, before) },
        changePct = if (previous != null && before > 0) (volume - before) / before * 100 else null,
    )
}

/**
 * The most recent workout: the latest week with a logged set, and within it
 * the day changed last. Correcting an older week does not make it "latest".
 */
fun lastWorkout(state: AppState): WorkoutVolume? {
    val names = dayOrder(state)
    fun rank(s: Session) = Triple(weekIndex(s.weekKey), parseIsoTimestamp(s.updatedAt) ?: 0L, names[s.dayId]?.second ?: -1)
    var latest: Session? = null
    for (session in state.sessions.values) {
        if (!sessionTrained(session)) continue
        val current = latest
        if (current == null) {
            latest = session
            continue
        }
        val a = rank(session)
        val b = rank(current)
        val newer = if (a.first != b.first) a.first > b.first else if (a.second != b.second) a.second > b.second else a.third > b.third
        if (newer) latest = session
    }
    return latest?.let { workoutVolume(state, it, loadsOf(state)) }
}

/** Every day trained in a week with its volume, in plan order; days no longer planned last. */
fun workoutsInWeek(state: AppState, weekKey: String): List<WorkoutVolume> {
    val names = dayOrder(state)
    val loads = loadsOf(state)
    return state.sessions.values
        .filter { it.weekKey == weekKey && sessionTrained(it) }
        .sortedBy { names[it.dayId]?.second ?: 99 }
        .map { workoutVolume(state, it, loads) }
}
