package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.Day
import io.github.ultimaitech2.fittrack.model.Exercise

data class TemplateExercise(val name: String, val note: String = "", val restSeconds: Int? = null, val bodyweight: Boolean = false)

data class TemplateDay(val name: String, val exercises: List<TemplateExercise>)

data class PlanTemplate(val name: String, val sets: Int, val reps: String, val days: List<TemplateDay>)

/** Longer rest for the heavy barbell lifts; everything else follows the default rest in Settings. */
private const val HEAVY = 120
private const val PROGRESS = "Add weight once all 3 sets reach 12"

val FIVE_DAY_SPLIT = PlanTemplate(
    name = "5-day split",
    sets = 3,
    reps = "8-12",
    days = listOf(
        TemplateDay(
            "Chest & Triceps",
            listOf(
                TemplateExercise("Barbell bench press", restSeconds = HEAVY),
                TemplateExercise("Incline dumbbell press"),
                TemplateExercise("Cable fly"),
                TemplateExercise("Dips", bodyweight = true, note = PROGRESS),
                TemplateExercise("Overhead cable triceps extension"),
                TemplateExercise("Triceps pushdown"),
            ),
        ),
        TemplateDay(
            "Back & Biceps",
            listOf(
                TemplateExercise("Pull-up", bodyweight = true, note = PROGRESS),
                TemplateExercise("Barbell row", restSeconds = HEAVY),
                TemplateExercise("Lat pulldown"),
                TemplateExercise("Seated cable row"),
                TemplateExercise("Barbell curl"),
                TemplateExercise("Hammer curl"),
            ),
        ),
        TemplateDay(
            "Legs & Shoulders",
            listOf(
                TemplateExercise("Back squat", restSeconds = HEAVY),
                TemplateExercise("Romanian deadlift", restSeconds = HEAVY),
                TemplateExercise("Leg press"),
                TemplateExercise("Overhead press", restSeconds = HEAVY),
                TemplateExercise("Lateral raise"),
                TemplateExercise("Rear delt fly"),
            ),
        ),
        TemplateDay(
            "Upper Body",
            listOf(
                TemplateExercise("Dumbbell bench press"),
                TemplateExercise("One-arm dumbbell row", note = "Per arm"),
                TemplateExercise("Seated dumbbell shoulder press"),
                TemplateExercise("Neutral-grip lat pulldown"),
                TemplateExercise("EZ-bar curl"),
                TemplateExercise("Skull crusher"),
            ),
        ),
        TemplateDay(
            "Lower Body",
            listOf(
                TemplateExercise("Deadlift", restSeconds = HEAVY),
                TemplateExercise("Bulgarian split squat", note = "Per leg"),
                TemplateExercise("Hip thrust"),
                TemplateExercise("Lying leg curl"),
                TemplateExercise("Leg extension"),
                TemplateExercise("Standing calf raise"),
            ),
        ),
    ),
)

/** The template as plan days with fresh ids, ready for the LoadPlan action. */
fun templateDays(template: PlanTemplate, makeId: () -> String): List<Day> = template.days.map { day ->
    Day(
        id = makeId(),
        name = day.name,
        exercises = day.exercises.map { t ->
            Exercise(
                id = makeId(),
                name = t.name,
                targetSets = template.sets,
                targetReps = template.reps,
                note = t.note,
                restSeconds = t.restSeconds,
                bodyweight = t.bodyweight,
            )
        },
    )
}

fun newId(): String = java.util.UUID.randomUUID().toString()
