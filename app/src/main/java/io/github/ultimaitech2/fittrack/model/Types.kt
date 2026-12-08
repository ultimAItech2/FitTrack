package io.github.ultimaitech2.fittrack.model

// The app's data, in the same shape as the backup file (and the data the
// earlier web version kept in localStorage). See domain/Backup.kt.

/**
 * A planned exercise, or one that belongs to a single logged day (`replaces`
 * set when it stands in for a planned one).
 */
data class Exercise(
    val id: String,
    val name: String,
    val targetSets: Int,
    /** Free text such as "8" or "8-12". */
    val targetReps: String,
    val note: String,
    /** Rest between sets in seconds. 0 turns the timer off; null means the default from the settings. */
    val restSeconds: Int? = null,
    /** Done with the body as load (pull-ups, dips): body weight counts on top of any entered weight. */
    val bodyweight: Boolean = false,
    /** One-off exercises only: id of the planned exercise this one stands in for. */
    val replaces: String? = null,
)

data class Day(val id: String, val name: String, val exercises: List<Exercise>)

data class Plan(val days: List<Day>)

/** One row in the log. Either field may still be empty while typing. */
data class SetEntry(
    /** Always stored in kilograms. Empty means bodyweight. */
    val weight: Double?,
    val reps: Double?,
)

data class Session(
    val weekKey: String,
    val dayId: String,
    /** ISO timestamp of the last change. */
    val updatedAt: String,
    /** By exercise id, in the order they were first logged. */
    val entries: Map<String, List<SetEntry>>,
    /** Exercises that are not in the plan, in the order they were added. */
    val extras: List<Exercise> = emptyList(),
)

/** An exercise that left the plan but still has logged history. */
data class ArchivedExercise(val id: String, val name: String, val dayName: String, val bodyweight: Boolean = false)

data class BodyWeightEntry(
    /** Calendar day as "2026-11-30". One entry per day. */
    val date: String,
    val kg: Double,
)

enum class WeightUnit(val key: String) { KG("kg"), LB("lb") }

enum class Theme(val key: String) { SYSTEM("system"), LIGHT("light"), DARK("dark") }

data class Settings(
    val unit: WeightUnit = WeightUnit.KG,
    val theme: Theme = Theme.SYSTEM,
    /** Default rest between sets in seconds. 0 turns the timer off. */
    val restSeconds: Int = DEFAULT_REST_SECONDS,
    /** Play a short tone when the rest is over. */
    val restSound: Boolean = true,
)

data class AppState(
    val plan: Plan = Plan(emptyList()),
    /** Keyed by sessionKey(weekKey, dayId), in the order they were created. */
    val sessions: Map<String, Session> = emptyMap(),
    val archived: List<ArchivedExercise> = emptyList(),
    /** Oldest first. */
    val bodyWeights: List<BodyWeightEntry> = emptyList(),
    val settings: Settings = Settings(),
)

const val STATE_VERSION = 1
const val MAX_DAYS = 7
const val MIN_DAYS = 1
const val MAX_SETS = 12
/** One-off exercises per logged day. */
const val MAX_EXTRAS = 10
const val DEFAULT_REST_SECONDS = 90
const val MAX_REST_SECONDS = 600

fun sessionKey(weekKey: String, dayId: String) = "$weekKey|$dayId"
