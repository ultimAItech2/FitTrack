package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.ArchivedExercise
import io.github.ultimaitech2.fittrack.model.Day
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.MAX_DAYS
import io.github.ultimaitech2.fittrack.model.MAX_EXTRAS
import io.github.ultimaitech2.fittrack.model.MIN_DAYS
import io.github.ultimaitech2.fittrack.model.Plan
import io.github.ultimaitech2.fittrack.model.Session
import io.github.ultimaitech2.fittrack.model.SetEntry
import io.github.ultimaitech2.fittrack.model.Settings
import io.github.ultimaitech2.fittrack.model.sessionKey

/** Every change to the app's data. `at` is an ISO timestamp of when it happened. */
sealed interface Action {
    data class AddDay(val id: String, val name: String) : Action
    data class RenameDay(val dayId: String, val name: String) : Action
    data class MoveDay(val dayId: String, val dir: Int) : Action
    data class DeleteDay(val dayId: String, val deleteHistory: Boolean) : Action
    data class LoadPlan(val days: List<Day>) : Action
    data class AddExercise(val dayId: String, val exercise: Exercise) : Action
    data class UpdateExercise(val dayId: String, val exercise: Exercise) : Action
    data class MoveExercise(val dayId: String, val exerciseId: String, val dir: Int) : Action
    data class DeleteExercise(val dayId: String, val exerciseId: String, val deleteHistory: Boolean) : Action
    data class DeleteHistory(val exerciseIds: List<String>) : Action
    data class SetSets(val weekKey: String, val dayId: String, val exerciseId: String, val sets: List<SetEntry>, val at: String) : Action
    data class AddExtra(val weekKey: String, val dayId: String, val exercise: Exercise, val at: String) : Action
    data class RemoveExtra(val weekKey: String, val dayId: String, val exerciseId: String, val at: String) : Action
    data class SetBodyWeight(val date: String, val kg: Double) : Action
    data class DeleteBodyWeight(val date: String) : Action
    data class SetSettings(val update: (Settings) -> Settings) : Action
    data class Replace(val state: AppState) : Action
    data object Reset : Action
}

private fun <T> List<T>.move(index: Int, dir: Int): List<T> {
    val target = index + dir
    if (index < 0 || target < 0 || target >= size) return this
    val copy = toMutableList()
    copy[index] = this[target]
    copy[target] = this[index]
    return copy
}

private fun AppState.mapDay(dayId: String, fn: (Day) -> Day): AppState =
    copy(plan = Plan(plan.days.map { if (it.id == dayId) fn(it) else it }))

private fun SetEntry.isBlank() = weight == null && reps == null

/** A session is worth keeping while it holds logged sets or one-off exercises. */
private fun withSession(sessions: Map<String, Session>, session: Session): Map<String, Session> {
    val next = LinkedHashMap(sessions)
    val key = sessionKey(session.weekKey, session.dayId)
    if (session.entries.isEmpty() && session.extras.isEmpty()) next.remove(key) else next[key] = session
    return next
}

/** Removes logged sets and one-off exercises for the given ids and drops sessions left empty. */
private fun stripHistory(sessions: Map<String, Session>, ids: Set<String>): Map<String, Session> {
    var next: Map<String, Session> = LinkedHashMap()
    for (session in sessions.values) {
        val entries = LinkedHashMap<String, List<SetEntry>>()
        for ((exerciseId, sets) in session.entries) if (exerciseId !in ids) entries[exerciseId] = sets
        next = withSession(next, session.copy(entries = entries, extras = session.extras.filter { it.id !in ids }))
    }
    return next
}

private fun hasHistory(sessions: Map<String, Session>, exerciseId: String) = sessions.values.any { exerciseId in it.entries }

/** Takes exercises out of the plan's bookkeeping: either archive them or erase their logs. */
private fun retire(state: AppState, day: Day, exercises: List<Exercise>, deleteHistory: Boolean): AppState {
    val ids = exercises.map { it.id }.toSet()
    if (deleteHistory) return state.copy(sessions = stripHistory(state.sessions, ids))
    val archived = exercises
        .filter { hasHistory(state.sessions, it.id) }
        .map { ArchivedExercise(it.id, it.name, day.name, it.bodyweight) }
    return state.copy(archived = state.archived + archived)
}

private const val EPOCH = "1970-01-01T00:00:00.000Z"

/** The stored session for a week and day, or an empty one to build on. */
private fun AppState.sessionOf(weekKey: String, dayId: String): Session =
    sessions[sessionKey(weekKey, dayId)] ?: Session(weekKey, dayId, EPOCH, emptyMap())

fun reduce(state: AppState, action: Action): AppState = when (action) {
    is Action.AddDay ->
        if (state.plan.days.size >= MAX_DAYS) state
        else state.copy(plan = Plan(state.plan.days + Day(action.id, action.name, emptyList())))
    is Action.RenameDay -> state.mapDay(action.dayId) { it.copy(name = action.name) }
    is Action.MoveDay -> {
        val index = state.plan.days.indexOfFirst { it.id == action.dayId }
        state.copy(plan = Plan(state.plan.days.move(index, action.dir)))
    }
    is Action.DeleteDay -> {
        val day = state.plan.days.find { it.id == action.dayId }
        if (day == null || state.plan.days.size <= MIN_DAYS) state
        else retire(state, day, day.exercises, action.deleteHistory).copy(plan = Plan(state.plan.days.filter { it.id != day.id }))
    }
    is Action.LoadPlan ->
        if (action.days.size < MIN_DAYS || action.days.size > MAX_DAYS) state
        else {
            // Old exercises with logs are archived, so their history stays on the Progress page.
            val next = state.plan.days.fold(state) { acc, day -> retire(acc, day, day.exercises, false) }
            next.copy(plan = Plan(action.days))
        }
    is Action.AddExercise -> state.mapDay(action.dayId) { it.copy(exercises = it.exercises + action.exercise) }
    is Action.UpdateExercise -> state.mapDay(action.dayId) { d ->
        d.copy(exercises = d.exercises.map { if (it.id == action.exercise.id) action.exercise else it })
    }
    is Action.MoveExercise -> state.mapDay(action.dayId) { d ->
        d.copy(exercises = d.exercises.move(d.exercises.indexOfFirst { it.id == action.exerciseId }, action.dir))
    }
    is Action.DeleteExercise -> {
        val day = state.plan.days.find { it.id == action.dayId }
        val exercise = day?.exercises?.find { it.id == action.exerciseId }
        if (day == null || exercise == null) state
        else retire(state, day, listOf(exercise), action.deleteHistory).mapDay(day.id) { d ->
            d.copy(exercises = d.exercises.filter { it.id != exercise.id })
        }
    }
    is Action.DeleteHistory -> {
        val ids = action.exerciseIds.toSet()
        state.copy(sessions = stripHistory(state.sessions, ids), archived = state.archived.filter { it.id !in ids })
    }
    is Action.SetSets -> {
        val existing = state.sessionOf(action.weekKey, action.dayId)
        val entries = LinkedHashMap(existing.entries)
        if (action.sets.all { it.isBlank() }) entries.remove(action.exerciseId) else entries[action.exerciseId] = action.sets
        state.copy(sessions = withSession(state.sessions, existing.copy(updatedAt = action.at, entries = entries)))
    }
    is Action.AddExtra -> {
        val existing = state.sessionOf(action.weekKey, action.dayId)
        val exercise = action.exercise
        val taken = existing.extras.any { it.id == exercise.id || (exercise.replaces != null && it.replaces == exercise.replaces) }
        if (taken || existing.extras.size >= MAX_EXTRAS) state
        else state.copy(
            sessions = withSession(state.sessions, existing.copy(updatedAt = action.at, extras = existing.extras + exercise)),
        )
    }
    is Action.RemoveExtra -> {
        val existing = state.sessionOf(action.weekKey, action.dayId)
        val entries = LinkedHashMap(existing.entries)
        entries.remove(action.exerciseId)
        val session = existing.copy(updatedAt = action.at, entries = entries, extras = existing.extras.filter { it.id != action.exerciseId })
        state.copy(sessions = withSession(state.sessions, session))
    }
    is Action.SetBodyWeight -> {
        val others = state.bodyWeights.filter { it.date != action.date }
        state.copy(bodyWeights = (others + io.github.ultimaitech2.fittrack.model.BodyWeightEntry(action.date, action.kg)).sortedBy { it.date })
    }
    is Action.DeleteBodyWeight -> state.copy(bodyWeights = state.bodyWeights.filter { it.date != action.date })
    is Action.SetSettings -> state.copy(settings = action.update(state.settings))
    is Action.Replace -> action.state
    Action.Reset -> AppState(settings = state.settings)
}
