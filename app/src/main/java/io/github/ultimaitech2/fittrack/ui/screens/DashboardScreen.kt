package io.github.ultimaitech2.fittrack.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.domain.ExerciseProgress
import io.github.ultimaitech2.fittrack.domain.InsightKind
import io.github.ultimaitech2.fittrack.domain.PreviousWorkout
import io.github.ultimaitech2.fittrack.domain.Trend
import io.github.ultimaitech2.fittrack.domain.TrendDir
import io.github.ultimaitech2.fittrack.domain.bodyWeightChange
import io.github.ultimaitech2.fittrack.domain.buildInsights
import io.github.ultimaitech2.fittrack.domain.buildProgress
import io.github.ultimaitech2.fittrack.domain.dayIndex
import io.github.ultimaitech2.fittrack.domain.formatCompact
import io.github.ultimaitech2.fittrack.domain.formatInt
import io.github.ultimaitech2.fittrack.domain.formatPct
import io.github.ultimaitech2.fittrack.domain.formatSignedWeight
import io.github.ultimaitech2.fittrack.domain.formatWeight
import io.github.ultimaitech2.fittrack.domain.jsNumber
import io.github.ultimaitech2.fittrack.domain.lastWorkout
import io.github.ultimaitech2.fittrack.domain.metric
import io.github.ultimaitech2.fittrack.domain.recordEvents
import io.github.ultimaitech2.fittrack.domain.relativeDay
import io.github.ultimaitech2.fittrack.domain.relativeWeek
import io.github.ultimaitech2.fittrack.domain.summarize
import io.github.ultimaitech2.fittrack.domain.toDisplay
import io.github.ultimaitech2.fittrack.domain.trendOf
import io.github.ultimaitech2.fittrack.domain.weekIndex
import io.github.ultimaitech2.fittrack.domain.weekNumber
import io.github.ultimaitech2.fittrack.domain.weekRange
import io.github.ultimaitech2.fittrack.domain.weekShortDate
import io.github.ultimaitech2.fittrack.domain.workoutsInWeek
import io.github.ultimaitech2.fittrack.model.BodyWeightEntry
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.ui.Nav
import io.github.ultimaitech2.fittrack.ui.Page
import io.github.ultimaitech2.fittrack.ui.Routes
import io.github.ultimaitech2.fittrack.ui.appState
import io.github.ultimaitech2.fittrack.ui.components.Badge
import io.github.ultimaitech2.fittrack.ui.components.Bar
import io.github.ultimaitech2.fittrack.ui.components.BarChart
import io.github.ultimaitech2.fittrack.ui.components.ButtonKind
import io.github.ultimaitech2.fittrack.ui.components.Card
import io.github.ultimaitech2.fittrack.ui.components.CardNote
import io.github.ultimaitech2.fittrack.ui.components.CardTitle
import io.github.ultimaitech2.fittrack.ui.components.Divider
import io.github.ultimaitech2.fittrack.ui.components.EmptyState
import io.github.ultimaitech2.fittrack.ui.components.FitButton
import io.github.ultimaitech2.fittrack.ui.components.FitIcon
import io.github.ultimaitech2.fittrack.ui.components.Icon
import io.github.ultimaitech2.fittrack.ui.components.Label
import io.github.ultimaitech2.fittrack.ui.components.PageHead
import io.github.ultimaitech2.fittrack.ui.components.RowCard
import io.github.ultimaitech2.fittrack.ui.components.RowText
import io.github.ultimaitech2.fittrack.ui.components.SectionTitle
import io.github.ultimaitech2.fittrack.ui.components.Sparkline
import io.github.ultimaitech2.fittrack.ui.components.Tile
import io.github.ultimaitech2.fittrack.ui.components.TileSub
import io.github.ultimaitech2.fittrack.ui.components.Tone
import io.github.ultimaitech2.fittrack.ui.components.pressable
import io.github.ultimaitech2.fittrack.ui.rememberCurrentWeek
import io.github.ultimaitech2.fittrack.ui.rememberToday
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitShapes
import io.github.ultimaitech2.fittrack.ui.theme.FitType

private const val RECORD_WINDOW_WEEKS = 4
private const val BODY_SPARK_ENTRIES = 12

/** "+", "−" or nothing in front of a percentage. */
fun sign(n: Double) = if (n > 0) "+" else if (n < 0) "−" else ""

/** Arrow for a change in percent, flat within ±1 %. */
fun changeIcon(pct: Double) = if (pct > 1) FitIcon.TrendUp else if (pct < -1) FitIcon.TrendDown else FitIcon.Flat

@Composable
fun changeColor(pct: Double): Color = if (pct > 1) Fit.colors.good else if (pct < -1) Fit.colors.bad else Fit.colors.text2

@Composable
fun TrendBadge(trend: Trend) {
    if (trend.dir == TrendDir.NEW) return Badge("New")
    val (icon, tone, word) = when (trend.dir) {
        TrendDir.UP -> Triple(FitIcon.TrendUp, Tone.UP, "Up")
        TrendDir.DOWN -> Triple(FitIcon.TrendDown, Tone.DOWN, "Down")
        else -> Triple(FitIcon.Flat, Tone.NEUTRAL, "Steady")
    }
    val text = if (trend.dir == TrendDir.FLAT) "Steady" else "${sign(trend.pct)}${formatPct(trend.pct)}"
    Badge(text, tone, icon, description = if (trend.dir == TrendDir.FLAT) "Steady" else "$word $text")
}

@Composable
private fun ExerciseCard(p: ExerciseProgress, unit: WeightUnit, onClick: () -> Unit) {
    val last = p.weeks.last()
    val trend = trendOf(p)
    val points = p.weeks.takeLast(12).map { it.index.toDouble() to metric(p, it) }
    RowCard(onClick) {
        RowText(
            p.name,
            (if (p.bodyweight) "Best set ${jsNumber(last.maxReps)} reps"
            else "${formatWeight(last.bestSet.weight, unit)} ${unit.key} × ${jsNumber(last.bestSet.reps)}") +
                (if (p.archived) " · not in plan" else ""),
        )
        Sparkline(points)
        TrendBadge(trend)
    }
}

/** Latest body weight with its recent course, or an invitation to start logging it. */
@Composable
private fun BodyWeightCard(entries: List<BodyWeightEntry>, unit: WeightUnit, nav: Nav) {
    val today = rememberToday()
    val latest = entries.lastOrNull()
    if (latest == null) {
        Card {
            CardTitle("Body weight")
            CardNote("Follow your weight over time. Once it is logged, pull-ups, dips and other sets without a weight count towards your volume.")
            FitButton("Log body weight", { nav.go(Routes.BODY) }, modifier = Modifier.padding(top = 12.dp))
        }
        return
    }
    val change = bodyWeightChange(entries)
    val points = entries.takeLast(BODY_SPARK_ENTRIES).map { dayIndex(it.date).toDouble() to it.kg }
    RowCard({ nav.go(Routes.BODY) }) {
        RowText("Body weight", "${formatWeight(latest.kg, unit, 1)} ${unit.key} · ${relativeDay(latest.date, today).lowercase()}")
        Sparkline(points)
        // Neutral on purpose: whether up or down is good depends on the goal.
        if (change != null) {
            val text = "${formatSignedWeight(change.deltaKg, unit)} ${unit.key}"
            Badge(text, description = "Change $text")
        }
    }
}

@Composable
private fun InsightIcon(kind: InsightKind) {
    val c = Fit.colors
    val (icon, bg, fg) = when (kind) {
        InsightKind.RECORD -> Triple(FitIcon.Trophy, c.primary, c.onPrimary)
        InsightKind.UP -> Triple(FitIcon.TrendUp, c.goodWash, c.good)
        InsightKind.DOWN -> Triple(FitIcon.TrendDown, c.badWash, c.bad)
        InsightKind.STALL -> Triple(FitIcon.Pause, c.surface2, c.text2)
        InsightKind.INFO -> Triple(FitIcon.Info, c.surface2, c.text2)
    }
    Box(Modifier.size(32.dp).clip(FitShapes.control).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, fg, size = 16.dp)
    }
}

@Composable
fun DashboardScreen(nav: Nav) {
    val state = appState()
    val currentWeek = rememberCurrentWeek()
    val unit = state.settings.unit
    val c = Fit.colors

    val progress = remember(state) { buildProgress(state) }
    val summary = remember(state, currentWeek) { summarize(state, currentWeek) }
    val latest = remember(state) { lastWorkout(state) }
    val thisWeekDays = remember(state, currentWeek) { workoutsInWeek(state, currentWeek) }
    val insights = remember(progress, summary, unit) { buildInsights(progress, summary) { kg -> "${formatWeight(kg, unit)} ${unit.key}" } }
    val recentRecords = remember(progress, currentWeek) {
        val from = weekIndex(currentWeek) - RECORD_WINDOW_WEEKS + 1
        recordEvents(progress).count { it.index >= from }
    }
    val withData = progress.filter { it.weeks.isNotEmpty() }
    val hasPlan = state.plan.days.isNotEmpty()
    val hasExercises = state.plan.days.any { it.exercises.isNotEmpty() }

    Page {
        PageHead("Progress", "Week ${weekNumber(currentWeek)} · ${weekRange(currentWeek)}")

        if (summary.totalSessions == 0) {
            if (!hasPlan || !hasExercises) {
                EmptyState(
                    FitIcon.Dashboard,
                    "Start with your plan",
                    "Set up your training days and the exercises you do. Your progress shows up here as soon as you log a workout.",
                ) {
                    FitButton(if (hasPlan) "Add exercises" else "Create plan", { nav.tab(Routes.PLAN) }, kind = ButtonKind.PRIMARY, fill = false)
                }
            } else {
                EmptyState(
                    FitIcon.Dashboard,
                    "Log your first workout",
                    "Your plan is ready. Enter the weight and reps for each set, and this page turns them into charts and trends.",
                ) {
                    FitButton("Log a workout", { nav.tab(Routes.LOG) }, kind = ButtonKind.PRIMARY, fill = false)
                }
            }
            BodyWeightCard(state.bodyWeights, unit, nav)
            return@Page
        }

        fun volumeText(kg: Double) = "${formatInt(toDisplay(kg, unit))} ${unit.key}"

        // Tiles, two per row; each row as tall as its taller tile.
        val tiles = buildList<@Composable (Modifier) -> Unit> {
            add { m ->
                Tile("Days trained", "${summary.daysDone}", m, small = " of ${summary.daysPlanned}", hero = true) {
                    TileSub("this week", c.onPrimary)
                    Row(Modifier.padding(top = 10.dp).fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(summary.daysPlanned) { i ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(FitShapes.small.copy(all = androidx.compose.foundation.shape.CornerSize(2.dp)))
                                    .background(if (i < summary.daysDone) c.onPrimary else Color.White.copy(alpha = 0.3f)),
                            )
                        }
                    }
                }
            }
            if (latest != null) add { m ->
                Tile("Last workout", formatCompact(toDisplay(latest.volume, unit)), m, small = " ${unit.key}") {
                    TileSub("${latest.dayName} · ${relativeWeek(latest.weekKey, currentWeek).lowercase()}")
                    ChangeLine(latest.changePct, latest.previous, currentWeek)
                }
            }
            add { m ->
                Tile("Streak", "${summary.streak}", m, small = " ${plural(summary.streak, "week", "weeks")}") {
                    TileSub("in a row with a workout")
                }
            }
            add { m ->
                Tile("New records", "$recentRecords", m) {
                    TileSub("in the last $RECORD_WINDOW_WEEKS weeks")
                }
            }
        }
        Column(Modifier.semantics { contentDescription = "This week" }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
        }

        if (insights.isNotEmpty()) {
            Card {
                CardTitle("What stands out")
                Column(Modifier.padding(top = 8.dp)) {
                    insights.forEachIndexed { i, insight ->
                        if (i > 0) Divider()
                        val key = insight.exerciseKey
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .then(if (key != null) Modifier.pressable({ nav.go(Routes.exercise(key)) }, pressedScale = 0.985f) else Modifier)
                                .heightIn(min = 52.dp)
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            InsightIcon(insight.kind)
                            Text(insight.text, style = FitType.bodySmall.copy(fontWeight = FontWeight.Medium), color = c.text, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Card {
            CardTitle("Weekly volume")
            CardNote(
                "Weight × reps over all sets, last 12 weeks." +
                    (if (state.bodyWeights.isNotEmpty()) " Sets without a weight count your body weight." else "") +
                    " The lighter bar is this week, still in progress.",
            )
            val bars = summary.weeklyVolume.map {
                Bar(
                    tick = weekShortDate(it.weekKey),
                    caption = "${relativeWeek(it.weekKey, currentWeek)} · ${weekRange(it.weekKey)}",
                    value = toDisplay(it.volume, unit),
                    soft = it.weekKey == currentWeek,
                )
            }
            BarChart(
                bars,
                format = { "${formatInt(it)} ${unit.key}" },
                formatTick = ::formatCompact,
                valueLabel = "Volume (${unit.key})",
                description = "Weekly volume for the last 12 weeks. This week ${volumeText(summary.volumeThisWeek)}",
            )
            Label("This week by day", Modifier.padding(top = 16.dp, bottom = 4.dp), style = FitType.label.copy(fontSize = FitType.badge.fontSize))
            if (thisWeekDays.isEmpty()) {
                CardNote("No workout logged this week yet.")
            } else {
                // With large text the day name gets its own line, so it does not break inside words.
                val stacked = LocalDensity.current.fontScale >= 1.5f
                thisWeekDays.forEach { d ->
                    Divider()
                    val volume = @Composable {
                        Text(volumeText(d.volume), style = FitType.body.copy(fontFeatureSettings = "tnum"), color = c.text)
                    }
                    val change = @Composable {
                        val pct = d.changePct
                        if (pct == null) {
                            Text(if (d.previous != null) "–" else "first time", style = FitType.strong, color = c.text2, modifier = Modifier.widthIn(min = 72.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        } else {
                            val word = if (pct > 1) "up" else if (pct < -1) "down" else "about the same"
                            Row(
                                Modifier.widthIn(min = 72.dp).clearAndSetSemantics {
                                    contentDescription = "$word ${sign(pct)}${formatPct(pct)}, compared with ${d.dayName} ${relativeWeek(d.previous!!.weekKey, currentWeek).lowercase()}"
                                },
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(changeIcon(pct), changeColor(pct), size = 14.dp)
                                Text("${sign(pct)}${formatPct(pct)}", style = FitType.strong.copy(fontFeatureSettings = "tnum"), color = changeColor(pct))
                            }
                        }
                    }
                    if (stacked) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(d.dayName, style = FitType.strong, color = c.text)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                volume()
                                change()
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(d.dayName, style = FitType.strong, color = c.text, modifier = Modifier.weight(1f))
                            volume()
                            change()
                        }
                    }
                }
                CardNote("Change against the same day the last time it was trained.")
            }
        }

        BodyWeightCard(state.bodyWeights, unit, nav)

        Column {
            SectionTitle("Exercises", "Trend compares your latest best set with about four weeks earlier. Tap an exercise for the full history.")
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                withData.forEach { p -> ExerciseCard(p, unit) { nav.go(Routes.exercise(p.key)) } }
            }
        }
    }
}

/** "+10% vs last time", with the direction in an icon too. */
@Composable
private fun ChangeLine(pct: Double?, previous: PreviousWorkout?, currentWeek: String) {
    if (pct == null) {
        TileSub(if (previous != null) "no volume to compare" else "first time logged")
    } else {
        TileSub(
            "${sign(pct)}${formatPct(pct)} vs ${previous?.let { relativeWeek(it.weekKey, currentWeek).lowercase() } ?: "last time"}",
            changeColor(pct),
            changeIcon(pct),
        )
    }
}
