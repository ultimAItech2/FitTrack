package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.WeightUnit

// "What to do today": double progression. Stay at a weight until every set
// reaches the top of the target rep range, then add weight and start again at
// the bottom of the range.

data class RepTarget(val min: Int, val max: Int)

private val TARGET = Regex("""^\s*(\d{1,3})\s*(?:(?:-|–|—|to)\s*(\d{1,3}))?\s*(?:reps?)?\s*$""", RegexOption.IGNORE_CASE)

/** Reads "8", "8-12", "8–12" or "8 to 12 reps". Anything else (such as "AMRAP") has no target. */
fun parseTarget(text: String): RepTarget? {
    val match = TARGET.matchEntire(text) ?: return null
    val a = match.groupValues[1].toInt()
    val b = match.groupValues[2].ifEmpty { null }?.toInt() ?: a
    if (a <= 0 || b <= 0) return null
    return RepTarget(minOf(a, b), maxOf(a, b))
}

/** The smallest usual jump: 2.5 kg or 5 lb, and 1 kg or 2.5 lb for light weights. */
fun nextWeight(kg: Double, unit: WeightUnit): Double {
    val shown = toDisplay(kg, unit)
    val step = if (unit == WeightUnit.KG) (if (shown <= 10) 1.0 else 2.5) else if (shown <= 20) 2.5 else 5.0
    return fromDisplay(jsRound((shown + step) * 100) / 100, unit)
}

enum class StepKind { RAISE, HOLD }

data class NextStep(
    /** RAISE: time to make it harder. HOLD: keep the weight and work on reps. */
    val kind: StepKind,
    val text: String,
    /** Weight in kilograms to load, when there is one to suggest. */
    val weight: Double? = null,
)

private fun reps(n: Int) = "$n ${if (n == 1) "rep" else "reps"}"

/**
 * A suggestion for today, from what was done last time and the exercise's
 * target. Returns null without a readable target or without earlier sets.
 */
fun nextStep(targetSets: Int, targetReps: String, previous: List<CompleteSet>, unit: WeightUnit): NextStep? {
    val range = parseTarget(targetReps) ?: return null
    if (previous.isEmpty()) return null

    val first = previous[0].weight
    val sameWeight = previous.all { Math.abs(it.weight - first) < 0.01 }
    val unweighted = previous.all { it.weight == 0.0 }
    val load = "${formatWeight(first, unit)} ${unit.key}"
    val allSets = previous.size >= targetSets
    val count = when (previous.size) {
        1 -> "Your set"
        2 -> "Both sets"
        else -> "All ${previous.size} sets"
    }

    if (previous.all { it.reps >= range.max }) {
        if (!allSets) return NextStep(StepKind.HOLD, "Do all $targetSets sets with ${reps(range.max)} before making it harder.")
        val reached = "$count reached ${reps(range.max)}."
        if (unweighted) return NextStep(StepKind.RAISE, "$reached Add weight or pick a harder variation.")
        if (!sameWeight) return NextStep(StepKind.RAISE, "$reached Add a little weight to each set.")
        val weight = nextWeight(first, unit)
        return NextStep(StepKind.RAISE, "$reached Add weight: try ${formatWeight(weight, unit)} ${unit.key}.", weight)
    }

    val stay = if (unweighted) "Keep going" else if (sameWeight) "Stay at $load" else "Keep these weights"
    if (previous.any { it.reps < range.min }) {
        return NextStep(StepKind.HOLD, "$stay until every set reaches ${reps(range.min)}.")
    }
    val goal = if (unweighted) "Make it harder" else "Add weight"
    val more = if (unweighted) "Add a rep where you can" else "$stay and add a rep where you can"
    return NextStep(StepKind.HOLD, "$more. $goal once every set reaches ${range.max}.")
}
