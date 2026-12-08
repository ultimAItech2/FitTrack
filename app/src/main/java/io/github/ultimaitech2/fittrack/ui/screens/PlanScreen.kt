package io.github.ultimaitech2.fittrack.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.domain.FIVE_DAY_SPLIT
import io.github.ultimaitech2.fittrack.domain.newId
import io.github.ultimaitech2.fittrack.domain.templateDays
import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.Day
import io.github.ultimaitech2.fittrack.model.Exercise
import io.github.ultimaitech2.fittrack.model.MAX_DAYS
import io.github.ultimaitech2.fittrack.model.MIN_DAYS
import io.github.ultimaitech2.fittrack.ui.LocalEnv
import io.github.ultimaitech2.fittrack.ui.Nav
import io.github.ultimaitech2.fittrack.ui.Page
import io.github.ultimaitech2.fittrack.ui.appState
import io.github.ultimaitech2.fittrack.ui.components.ButtonKind
import io.github.ultimaitech2.fittrack.ui.components.Card
import io.github.ultimaitech2.fittrack.ui.components.CheckRow
import io.github.ultimaitech2.fittrack.ui.components.ConfirmSheet
import io.github.ultimaitech2.fittrack.ui.components.Divider
import io.github.ultimaitech2.fittrack.ui.components.EmptyState
import io.github.ultimaitech2.fittrack.ui.components.Field
import io.github.ultimaitech2.fittrack.ui.components.FitButton
import io.github.ultimaitech2.fittrack.ui.components.FitIcon
import io.github.ultimaitech2.fittrack.ui.components.IconButton
import io.github.ultimaitech2.fittrack.ui.components.PageHead
import io.github.ultimaitech2.fittrack.ui.components.RestSelect
import io.github.ultimaitech2.fittrack.ui.components.SetsStepper
import io.github.ultimaitech2.fittrack.ui.components.Sheet
import io.github.ultimaitech2.fittrack.ui.components.SheetScope
import io.github.ultimaitech2.fittrack.ui.components.SquareKind
import io.github.ultimaitech2.fittrack.ui.components.StatusSquare
import io.github.ultimaitech2.fittrack.ui.components.TextInput
import io.github.ultimaitech2.fittrack.ui.components.pressable
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitType

private const val DEFAULT_SETS = 3

private fun hasHistory(state: AppState, exerciseIds: List<String>): Boolean =
    state.sessions.values.any { s -> exerciseIds.any { it in s.entries } }

@Composable
private fun EditorForm(sheet: SheetScope, day: Day, exercise: Exercise?, onDelete: (Exercise) -> Unit) {
    val env = LocalEnv.current
    val state = appState()
    var name by rememberSaveable { mutableStateOf(exercise?.name ?: "") }
    var sets by rememberSaveable { mutableStateOf(exercise?.targetSets ?: DEFAULT_SETS) }
    var reps by rememberSaveable { mutableStateOf(exercise?.targetReps ?: "") }
    var note by rememberSaveable { mutableStateOf(exercise?.note ?: "") }
    var rest by rememberSaveable { mutableStateOf(exercise?.restSeconds) }
    var bodyweight by rememberSaveable { mutableStateOf(exercise?.bodyweight == true) }

    fun submit() {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val next = Exercise(
            id = exercise?.id ?: newId(),
            name = trimmed,
            targetSets = sets,
            targetReps = reps.trim(),
            note = note.trim(),
            restSeconds = rest,
            bodyweight = bodyweight,
        )
        env.dispatch(if (exercise != null) Action.UpdateExercise(day.id, next) else Action.AddExercise(day.id, next))
        sheet.dismiss {}
    }

    Field("Name") {
        TextInput(name, { name = it }, placeholder = "e.g. Bench press", autoFocus = exercise == null)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SetsStepper(sets) { sets = it }
        Field("Target reps (optional)", Modifier.weight(1f)) {
            TextInput(reps, { reps = it }, placeholder = "e.g. 8–12", maxLength = 12, capitalize = false)
        }
    }
    Text(
        "With a target such as 8–12, the log tells you when it is time to add weight.",
        style = FitType.note,
        color = Fit.colors.text2,
        modifier = Modifier.padding(top = 0.dp),
    )
    Field("Note (optional)") {
        TextInput(note, { note = it }, placeholder = "e.g. Incline, seat position 4", maxLength = 120)
    }
    RestSelect(rest, { rest = it }, label = "Rest between sets", defaultSeconds = state.settings.restSeconds)
    CheckRow(
        bodyweight,
        { bodyweight = it },
        "Body weight exercise, such as pull-ups or dips. Your body weight counts as load, and the weight you enter is what you add on top.",
    )
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FitButton(if (exercise != null) "Save" else "Add exercise", ::submit, kind = ButtonKind.PRIMARY, enabled = name.isNotBlank())
        if (exercise != null) {
            FitButton("Delete exercise", { onDelete(exercise) }, kind = ButtonKind.DANGER_QUIET, icon = FitIcon.Trash)
        }
    }
}

private sealed interface PlanDialog {
    data class Edit(val dayId: String, val exerciseId: String?) : PlanDialog
    data class DeleteExercise(val dayId: String, val exercise: Exercise) : PlanDialog
    data class DeleteDay(val dayId: String) : PlanDialog
    data object Template : PlanDialog
}

@Composable
fun PlanScreen(@Suppress("UNUSED_PARAMETER") nav: Nav) {
    val env = LocalEnv.current
    val state = appState()
    var dialog by remember { mutableStateOf<PlanDialog?>(null) }
    var alsoHistory by remember { mutableStateOf(false) }
    val days = state.plan.days

    fun open(next: PlanDialog) {
        alsoHistory = false
        dialog = next
    }
    val close = { dialog = null }
    fun addDay() = env.dispatch(Action.AddDay(newId(), "Day ${days.size + 1}"))
    fun loadTemplate() = env.dispatch(Action.LoadPlan(templateDays(FIVE_DAY_SPLIT, ::newId)))
    val dialogDay = when (val d = dialog) {
        is PlanDialog.Edit -> days.find { it.id == d.dayId }
        is PlanDialog.DeleteExercise -> days.find { it.id == d.dayId }
        is PlanDialog.DeleteDay -> days.find { it.id == d.dayId }
        else -> null
    }

    Page {
        PageHead(
            "Plan",
            if (days.isEmpty()) "Between 1 and 7 training days per week."
            else "${days.size} of $MAX_DAYS training days. Tap an exercise to change it.",
        )

        if (days.isEmpty()) {
            EmptyState(FitIcon.Plan, "Build your week", "Add a day for each workout you do in a week, then fill it with exercises.") {
                Column(Modifier.widthIn(max = 340.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FitButton("Add first day", ::addDay, kind = ButtonKind.PRIMARY)
                    FitButton("Use the 5-day split", ::loadTemplate)
                }
                Text(
                    "Chest & triceps, back & biceps, legs & shoulders, upper body, lower body. 3 sets of 8–12 each.",
                    style = FitType.note,
                    color = Fit.colors.text2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 340.dp),
                )
            }
        }

        days.forEachIndexed { dayIndex, day ->
            key(day.id) {
                Card(padding = 0.dp) {
                    Column(Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(Modifier.weight(1f).widthIn(min = 160.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusSquare(SquareKind.OPEN, content = "${dayIndex + 1}")
                                TextInput(
                                    day.name,
                                    onChange = { env.dispatch(Action.RenameDay(day.id, it)) },
                                    modifier = Modifier.weight(1f).padding(start = 8.dp, end = 4.dp),
                                    placeholder = "Day ${dayIndex + 1}",
                                    maxLength = 40,
                                    style = FitType.dayName,
                                    description = "Name of day ${dayIndex + 1}",
                                    quiet = true,
                                    onBlur = { if (day.name.isBlank()) env.dispatch(Action.RenameDay(day.id, "Day ${dayIndex + 1}")) },
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(FitIcon.Up, "Move ${day.name} up", { env.dispatch(Action.MoveDay(day.id, -1)) }, enabled = dayIndex > 0)
                                IconButton(FitIcon.Down, "Move ${day.name} down", { env.dispatch(Action.MoveDay(day.id, 1)) }, enabled = dayIndex < days.size - 1)
                                IconButton(FitIcon.Trash, "Delete ${day.name}", { open(PlanDialog.DeleteDay(day.id)) }, enabled = days.size > MIN_DAYS)
                            }
                        }

                        if (day.exercises.isEmpty()) {
                            Text("No exercises yet.", style = FitType.bodySmall, color = Fit.colors.text2, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                        } else {
                            Column(Modifier.padding(top = 6.dp)) {
                                day.exercises.forEachIndexed { i, exercise ->
                                    key(exercise.id) {
                                        Divider()
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(
                                                Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 56.dp)
                                                    .pressable({ open(PlanDialog.Edit(day.id, exercise.id)) }, pressedScale = 0.985f)
                                                    .padding(top = 8.dp, bottom = 8.dp, end = 4.dp),
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                Text(exercise.name, style = FitType.cardTitle, color = Fit.colors.text)
                                                Text(
                                                    buildString {
                                                        append("${exercise.targetSets} ${plural(exercise.targetSets, "set", "sets")}")
                                                        if (exercise.targetReps.isNotEmpty()) append(" × ${exercise.targetReps}")
                                                        if (exercise.note.isNotEmpty()) append(" · ${exercise.note}")
                                                    },
                                                    style = FitType.note,
                                                    color = Fit.colors.text2,
                                                )
                                            }
                                            IconButton(FitIcon.Up, "Move ${exercise.name} up", { env.dispatch(Action.MoveExercise(day.id, exercise.id, -1)) }, enabled = i > 0, size = 18.dp)
                                            IconButton(FitIcon.Down, "Move ${exercise.name} down", { env.dispatch(Action.MoveExercise(day.id, exercise.id, 1)) }, enabled = i < day.exercises.size - 1, size = 18.dp)
                                        }
                                    }
                                }
                            }
                        }

                        FitButton("Add exercise", { open(PlanDialog.Edit(day.id, null)) }, kind = ButtonKind.QUIET, icon = FitIcon.Plus, fill = false)
                    }
                }
            }
        }

        if (days.isNotEmpty()) {
            FitButton(
                if (days.size >= MAX_DAYS) "All 7 days in use" else "Add day",
                ::addDay,
                icon = FitIcon.Plus,
                enabled = days.size < MAX_DAYS,
            )
            FitButton("Use the 5-day split", { open(PlanDialog.Template) }, kind = ButtonKind.QUIET)
        }
    }

    val historyChoice: @Composable () -> Unit = {
        CheckRow(alsoHistory, { alsoHistory = it }, "Also delete the logged history. Otherwise it stays on the Progress page.")
    }

    when (val d = dialog) {
        PlanDialog.Template -> ConfirmSheet(
            title = "Use the 5-day split?",
            message = "Replaces your ${days.size} ${plural(days.size, "day", "days")} with five days: chest & triceps, back & biceps, legs & shoulders, upper body and lower body. Every exercise is 3 sets of 8–12. Your logged workouts stay on the Progress page.",
            confirmLabel = "Replace plan",
            onConfirm = ::loadTemplate,
            onClose = close,
        )
        is PlanDialog.Edit -> if (dialogDay != null) {
            val exercise = dialogDay.exercises.find { it.id == d.exerciseId }
            Sheet(if (exercise != null) "Edit exercise" else "Add exercise to ${dialogDay.name}", onClose = close) { sheet ->
                EditorForm(sheet, dialogDay, exercise) { open(PlanDialog.DeleteExercise(dialogDay.id, it)) }
            }
        }
        is PlanDialog.DeleteExercise -> ConfirmSheet(
            title = "Delete ${d.exercise.name}?",
            message = "The exercise is removed from your plan.",
            confirmLabel = "Delete exercise",
            onConfirm = { env.dispatch(Action.DeleteExercise(d.dayId, d.exercise.id, alsoHistory)) },
            onClose = close,
        ) {
            if (hasHistory(state, listOf(d.exercise.id))) historyChoice()
        }
        is PlanDialog.DeleteDay -> if (dialogDay != null) {
            val n = dialogDay.exercises.size
            ConfirmSheet(
                title = "Delete ${dialogDay.name}?",
                message = if (n == 0) "The day is removed from your plan."
                else "The day and its $n ${plural(n, "exercise", "exercises")} are removed from your plan.",
                confirmLabel = "Delete day",
                onConfirm = { env.dispatch(Action.DeleteDay(dialogDay.id, alsoHistory)) },
                onClose = close,
            ) {
                if (hasHistory(state, dialogDay.exercises.map { it.id })) historyChoice()
            }
        }
        null -> {}
    }
}
