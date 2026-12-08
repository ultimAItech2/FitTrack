package io.github.ultimaitech2.fittrack.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.domain.CompleteSet
import io.github.ultimaitech2.fittrack.domain.LastPerformance
import io.github.ultimaitech2.fittrack.domain.Slot
import io.github.ultimaitech2.fittrack.domain.StepKind
import io.github.ultimaitech2.fittrack.domain.Template
import io.github.ultimaitech2.fittrack.domain.completeSets
import io.github.ultimaitech2.fittrack.domain.dayStatus
import io.github.ultimaitech2.fittrack.domain.e1rm
import io.github.ultimaitech2.fittrack.domain.exerciseTemplates
import io.github.ultimaitech2.fittrack.domain.formatWeight
import io.github.ultimaitech2.fittrack.domain.fromDisplay
import io.github.ultimaitech2.fittrack.domain.isWeekKey
import io.github.ultimaitech2.fittrack.domain.isoTimestamp
import io.github.ultimaitech2.fittrack.domain.jsNumber
import io.github.ultimaitech2.fittrack.domain.jsRound
import io.github.ultimaitech2.fittrack.domain.lastPerformance
import io.github.ultimaitech2.fittrack.domain.nameKey
import io.github.ultimaitech2.fittrack.domain.newId
import io.github.ultimaitech2.fittrack.domain.nextStep
import io.github.ultimaitech2.fittrack.domain.relativeWeek
import io.github.ultimaitech2.fittrack.domain.sessionSlots
import io.github.ultimaitech2.fittrack.domain.toDisplay
import io.github.ultimaitech2.fittrack.domain.weekNumber
import io.github.ultimaitech2.fittrack.domain.weekRange
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.MAX_EXTRAS
import io.github.ultimaitech2.fittrack.model.MAX_SETS
import io.github.ultimaitech2.fittrack.model.SetEntry
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.model.sessionKey
import io.github.ultimaitech2.fittrack.rest.restFor
import io.github.ultimaitech2.fittrack.ui.LocalEnv
import io.github.ultimaitech2.fittrack.ui.Nav
import io.github.ultimaitech2.fittrack.ui.Page
import io.github.ultimaitech2.fittrack.ui.Routes
import io.github.ultimaitech2.fittrack.ui.appState
import io.github.ultimaitech2.fittrack.ui.components.BackLink
import io.github.ultimaitech2.fittrack.ui.components.ButtonKind
import io.github.ultimaitech2.fittrack.ui.components.Card
import io.github.ultimaitech2.fittrack.ui.components.CardNote
import io.github.ultimaitech2.fittrack.ui.components.CardTitle
import io.github.ultimaitech2.fittrack.ui.components.Chip
import io.github.ultimaitech2.fittrack.ui.components.ChipKind
import io.github.ultimaitech2.fittrack.ui.components.ConfirmSheet
import io.github.ultimaitech2.fittrack.ui.components.Field
import io.github.ultimaitech2.fittrack.ui.components.FitButton
import io.github.ultimaitech2.fittrack.ui.components.FitIcon
import io.github.ultimaitech2.fittrack.ui.components.Icon
import io.github.ultimaitech2.fittrack.ui.components.IconButton
import io.github.ultimaitech2.fittrack.ui.components.Label
import io.github.ultimaitech2.fittrack.ui.components.Notice
import io.github.ultimaitech2.fittrack.ui.components.NumberField
import io.github.ultimaitech2.fittrack.ui.components.PageHead
import io.github.ultimaitech2.fittrack.ui.components.SetsStepper
import io.github.ultimaitech2.fittrack.ui.components.Sheet
import io.github.ultimaitech2.fittrack.ui.components.SheetScope
import io.github.ultimaitech2.fittrack.ui.components.TextInput
import io.github.ultimaitech2.fittrack.ui.rememberCurrentWeek
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitShapes
import io.github.ultimaitech2.fittrack.ui.theme.FitType
import kotlin.math.max
import kotlin.math.min

private const val DEFAULT_SETS = 3
private const val MAX_SUGGESTIONS = 6
private fun blank() = SetEntry(null, null)
private fun SetEntry.isBlank() = weight == null && reps == null
private fun round2(n: Double) = jsRound(n * 100) / 100

private fun setText(s: CompleteSet, unit: WeightUnit): String =
    if (s.weight > 0) "${formatWeight(s.weight, unit)} × ${jsNumber(s.reps)}" else "${jsNumber(s.reps)} reps"

/** Best set of a session as one comparable number: estimated max, or reps when unweighted. */
private fun best(sets: List<CompleteSet>): Double {
    val weighted = sets.any { it.weight > 0 }
    return sets.maxOf { if (weighted) e1rm(it.weight, it.reps) else it.reps }
}

private fun now() = isoTimestamp(System.currentTimeMillis())

@Composable
private fun ExerciseLog(
    slot: Slot,
    stored: List<SetEntry>?,
    previous: LastPerformance?,
    previousLabel: String,
    unit: WeightUnit,
    onChange: (List<SetEntry>) -> Unit,
    onSetDone: () -> Unit,
    onSwap: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = Fit.colors
    val exercise = slot.exercise
    val rows = stored ?: List(exercise.targetSets) { blank() }
    val done = completeSets(rows)
    val prev = previous?.sets.orEmpty()
    fun hint(i: Int) = prev.getOrNull(min(i, prev.size - 1))
    val step = nextStep(exercise.targetSets, exercise.targetReps, prev, unit)
    // On a body weight exercise the field holds what is added on top of the body.
    val weightWord = if (exercise.bodyweight) "Extra" else "Weight"

    fun update(i: Int, row: SetEntry) {
        val had = (rows[i].reps ?: 0.0) > 0
        onChange(rows.mapIndexed { index, r -> if (index == i) row else r })
        if (!had && (row.reps ?: 0.0) > 0) onSetDone()
    }

    fun fillFromPrevious() {
        val count = max(rows.size, prev.size)
        onChange(List(count) { i ->
            val row = rows.getOrNull(i) ?: blank()
            val p = prev.getOrNull(i)
            if (!row.isBlank() || p == null) row else SetEntry(if (p.weight > 0) p.weight else null, p.reps)
        })
    }

    /** Puts the suggested weight into every row that is still empty; the reps stay open. */
    fun fillWeight(kg: Double) = onChange(rows.map { if (it.isBlank()) it.copy(weight = kg) else it })

    val hasEmptyRow = rows.any { it.isBlank() }

    Card {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(exercise.name, Modifier.weight(1f))
            Text(
                if (exercise.targetReps.isNotEmpty()) "${exercise.targetSets} × ${exercise.targetReps}"
                else "${exercise.targetSets} ${plural(exercise.targetSets, "set", "sets")}",
                style = FitType.note.copy(fontWeight = FontWeight.Medium),
                color = c.text2,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (slot.extra) {
            CardNote(slot.replaces?.let { "Instead of ${it.name}, this workout only." } ?: "Added for this workout only.")
        }
        if (exercise.note.isNotEmpty()) CardNote(exercise.note)

        if (previous != null) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "$previousLabel: ${prev.joinToString(" · ") { setText(it, unit) }}",
                    style = FitType.note,
                    color = c.text,
                    modifier = Modifier.weight(1f),
                )
                if (hasEmptyRow) Chip("Use these", onClick = ::fillFromPrevious)
            }
        } else {
            Text("First time logging this exercise.", style = FitType.note, color = c.text2, modifier = Modifier.padding(top = 8.dp))
        }

        if (step != null) {
            val raise = step.kind == StepKind.RAISE
            FlowRow(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .clip(FitShapes.control)
                    .background(if (raise) c.primaryWash else c.surface2)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f).widthIn(min = 150.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(if (raise) FitIcon.Plus else FitIcon.Flat, if (raise) c.primaryText else c.text2, size = 16.dp)
                    Text(
                        step.text,
                        style = FitType.note.copy(fontWeight = FontWeight.Medium),
                        color = if (raise) c.primaryText else c.text,
                        modifier = Modifier.semantics { contentDescription = "Suggestion: ${step.text}" },
                    )
                }
                val w = step.weight
                if (w != null && hasEmptyRow) Chip("Use ${formatWeight(w, unit)} ${unit.key}", onClick = { fillWeight(w) }, kind = ChipKind.SOLID)
            }
        }

        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SetRow(
                index = { Label("#", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                weight = { Label("$weightWord (${unit.key})") },
                reps = { Label("Reps") },
                remove = {},
                modifier = Modifier.clearAndSetSemantics {},
            )
            rows.forEachIndexed { i, row ->
                val h = hint(i)
                val complete = row.reps != null && row.reps > 0
                SetRow(
                    index = {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f).clip(FitShapes.control).background(if (complete) c.goodSolid else c.surface2),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (complete) Icon(FitIcon.Check, c.onGood, size = 16.dp)
                            else Text("${i + 1}", style = FitType.square.copy(fontSize = FitType.square.fontSize * 0.95f), color = c.text2)
                        }
                    },
                    weight = {
                        NumberField(
                            value = row.weight?.let { round2(toDisplay(it, unit)) },
                            onChange = { v -> update(i, row.copy(weight = v?.let { fromDisplay(it, unit) })) },
                            label = "Set ${i + 1} ${weightWord.lowercase()} in ${unit.key}",
                            placeholder = if (h != null) (if (h.weight > 0) formatWeight(h.weight, unit) else "–") else "0",
                            decimal = true,
                        )
                    },
                    reps = {
                        NumberField(
                            value = row.reps,
                            onChange = { v -> update(i, row.copy(reps = v)) },
                            label = "Set ${i + 1} reps",
                            placeholder = h?.let { jsNumber(it.reps) } ?: "0",
                        )
                    },
                    remove = {
                        IconButton(
                            FitIcon.Close,
                            "Remove set ${i + 1}",
                            onClick = { onChange(rows.filterIndexed { index, _ -> index != i }) },
                            enabled = rows.size > 1,
                            size = 18.dp,
                        )
                    },
                )
            }
        }

        FlowRow(
            Modifier.padding(top = 12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(
                    "Add set",
                    icon = FitIcon.Plus,
                    enabled = rows.size < MAX_SETS,
                    onClick = { onChange(rows + SetEntry(rows.lastOrNull()?.weight, null)) },
                )
                if (slot.extra) {
                    Chip(if (slot.replaces != null) "Undo swap" else "Remove", onClick = onRemove, kind = ChipKind.QUIET)
                } else if (stored == null) {
                    // Once sets are logged the exercise stays; nothing that was entered is ever hidden.
                    Chip(
                        "Swap",
                        icon = FitIcon.Swap,
                        onClick = onSwap,
                        kind = ChipKind.QUIET,
                        modifier = Modifier.semantics { contentDescription = "Swap ${exercise.name} for another exercise" },
                    )
                }
            }
            if (done.isNotEmpty() && prev.isNotEmpty()) {
                val nowBest = best(done)
                val before = best(prev)
                val (icon, color, text) = when {
                    nowBest > before * 1.001 -> Triple(FitIcon.TrendUp, c.good, "Beat last time")
                    nowBest < before * 0.999 -> Triple(FitIcon.TrendDown, c.bad, "Below last time")
                    else -> Triple(null, c.text2, "Same as last time")
                }
                Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (icon != null) Icon(icon, color, size = 14.dp)
                    Text(text, style = FitType.note.copy(fontWeight = FontWeight.SemiBold), color = color)
                }
            }
        }
    }
}

/** One line of the sets grid: number, weight, reps, remove. */
@Composable
private fun SetRow(
    index: @Composable () -> Unit,
    weight: @Composable () -> Unit,
    reps: @Composable () -> Unit,
    remove: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(32.dp)) { index() }
        Box(Modifier.weight(1f)) { weight() }
        Box(Modifier.weight(1f)) { reps() }
        Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) { remove() }
    }
}

@Composable
private fun PickForm(sheet: SheetScope, planned: Exercise?, templates: List<Template>, taken: Set<String>, onPick: (Exercise) -> Unit) {
    val c = Fit.colors
    var name by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableStateOf(planned?.targetSets ?: DEFAULT_SETS) }
    var reps by rememberSaveable { mutableStateOf(planned?.targetReps ?: "") }
    var error by rememberSaveable { mutableStateOf("") }

    val key = nameKey(name)
    val matches = templates.filter {
        val k = nameKey(it.name)
        k != key && k.contains(key) && k !in taken
    }.take(MAX_SUGGESTIONS)

    fun submit() {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (key in taken) {
            error = "$trimmed is already part of this workout."
            return
        }
        // A known name brings its rest time and body weight setting along.
        val known = templates.find { nameKey(it.name) == key }
        val rest = if (known != null) known.restSeconds else planned?.restSeconds
        onPick(
            Exercise(
                id = newId(),
                name = known?.name ?: trimmed,
                targetSets = sets,
                targetReps = reps.trim(),
                note = "",
                restSeconds = rest,
                bodyweight = known?.bodyweight == true,
                replaces = planned?.id,
            ),
        )
        sheet.dismiss {}
    }

    Text(
        "${if (planned != null) "Log something else in its place." else "Log something that is not in your plan."} It counts for this workout only; your plan stays as it is.",
        style = FitType.body,
        color = c.text2,
    )
    Field("Name") {
        TextInput(
            name,
            onChange = {
                name = it
                error = ""
            },
            placeholder = "e.g. Dumbbell press",
            autoFocus = true,
            onDone = ::submit,
        )
    }
    if (error.isNotEmpty()) Notice(error, ok = false)
    if (matches.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.semantics { contentDescription = "Exercises you have used before" },
        ) {
            matches.forEach { t ->
                Chip(t.name, onClick = {
                    name = t.name
                    error = ""
                    t.targetSets?.let { sets = it }
                    t.targetReps?.let { reps = it }
                })
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SetsStepper(sets) { sets = it }
        Field("Target reps (optional)", Modifier.weight(1f)) {
            TextInput(reps, onChange = { reps = it }, placeholder = "e.g. 8–12", maxLength = 12, capitalize = false, onDone = ::submit)
        }
    }
    FitButton(
        if (planned != null) "Swap" else "Add exercise",
        onClick = ::submit,
        kind = ButtonKind.PRIMARY,
        enabled = name.isNotBlank(),
        modifier = Modifier.padding(top = 6.dp),
    )
}

private sealed interface DayDialog {
    data object Add : DayDialog
    data class Swap(val planned: Exercise) : DayDialog
    data class Remove(val slot: Slot, val sets: Int) : DayDialog
}

@Composable
fun LogDayScreen(nav: Nav, weekKey: String, dayId: String) {
    val env = LocalEnv.current
    val state = appState()
    val currentWeek = rememberCurrentWeek()
    var dialog by remember { mutableStateOf<DayDialog?>(null) }
    val unit = state.settings.unit
    val day = state.plan.days.find { it.id == dayId }
    val validWeek = isWeekKey(weekKey)
    if (day == null || !validWeek) {
        LaunchedEffect(Unit) { nav.replace(Routes.LOG) }
        return
    }
    val session = state.sessions[sessionKey(weekKey, day.id)]
    val extras = session?.extras
    val slots = remember(day, session) { sessionSlots(day, session) }
    // Earlier weeks do not change while this week is being edited, so this only
    // has to follow the list of exercises.
    val previous = remember(day, weekKey, extras) {
        slots.associate { it.exercise.id to lastPerformance(state, it.exercise.id, weekKey) }
    }
    val templates = remember(state) { exerciseTemplates(state) }
    val status = dayStatus(state, weekKey, day)
    val taken = slots.map { nameKey(it.exercise.name) }.toSet()
    val backLabel = relativeWeek(weekKey, currentWeek)
    fun back() {
        // Back to the week list, which may be one step up or a fresh screen.
        nav.back()
    }
    fun remove(slot: Slot) = env.dispatch(Action.RemoveExtra(weekKey, day.id, slot.exercise.id, now()))

    Page {
        BackLink(backLabel, ::back)
        PageHead(day.name, "Week ${weekNumber(weekKey)} · ${weekRange(weekKey)} · ${status.done} of ${status.total} logged")

        slots.forEach { slot ->
            key(slot.exercise.id) {
                val exercise = slot.exercise
                val prev = previous[exercise.id]
                val stored = session?.entries?.get(exercise.id)
                ExerciseLog(
                    slot = slot,
                    stored = stored,
                    previous = prev,
                    previousLabel = prev?.let { relativeWeek(it.weekKey, weekKey).replace("This week", "Earlier") }.orEmpty(),
                    unit = unit,
                    onChange = { sets -> env.dispatch(Action.SetSets(weekKey, day.id, exercise.id, sets, now())) },
                    onSetDone = {
                        // Filling in an earlier week is bookkeeping, not training.
                        if (weekKey == currentWeek) env.restTimer.start(restFor(exercise.restSeconds, state.settings.restSeconds), exercise.name)
                    },
                    onSwap = { dialog = DayDialog.Swap(exercise) },
                    onRemove = {
                        val sets = completeSets(stored).size
                        if (sets > 0) dialog = DayDialog.Remove(slot, sets) else remove(slot)
                    },
                )
            }
        }

        FitButton(
            "Add exercise to this workout",
            onClick = { dialog = DayDialog.Add },
            icon = FitIcon.Plus,
            enabled = (extras?.size ?: 0) < MAX_EXTRAS,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Leave the weight empty for bodyweight exercises. Saved automatically.",
            style = FitType.note,
            color = Fit.colors.text2,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        FitButton("Done", onClick = ::back, kind = ButtonKind.PRIMARY, modifier = Modifier.fillMaxWidth())
    }

    when (val d = dialog) {
        DayDialog.Add, is DayDialog.Swap -> {
            val planned = (d as? DayDialog.Swap)?.planned
            Sheet(if (planned != null) "Swap ${planned.name}" else "Add exercise", onClose = { dialog = null }) { sheet ->
                PickForm(sheet, planned, templates, taken) { exercise ->
                    env.dispatch(Action.AddExtra(weekKey, day.id, exercise, now()))
                }
            }
        }
        is DayDialog.Remove -> ConfirmSheet(
            title = "Remove ${d.slot.exercise.name}?",
            message = "Its ${d.sets} logged ${plural(d.sets, "set", "sets")} from this workout will be deleted." +
                (d.slot.replaces?.let { " ${it.name} comes back in its place." } ?: ""),
            confirmLabel = if (d.slot.replaces != null) "Undo swap" else "Remove exercise",
            onConfirm = { remove(d.slot) },
            onClose = { dialog = null },
        )
        null -> {}
    }
}
