package io.github.ultimaitech2.fittrack.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.domain.TrendDir
import io.github.ultimaitech2.fittrack.domain.WeekChange
import io.github.ultimaitech2.fittrack.domain.WeekStat
import io.github.ultimaitech2.fittrack.domain.buildProgress
import io.github.ultimaitech2.fittrack.domain.formatCompact
import io.github.ultimaitech2.fittrack.domain.formatInt
import io.github.ultimaitech2.fittrack.domain.formatPct
import io.github.ultimaitech2.fittrack.domain.formatWeight
import io.github.ultimaitech2.fittrack.domain.jsNumber
import io.github.ultimaitech2.fittrack.domain.jsRound
import io.github.ultimaitech2.fittrack.domain.metric
import io.github.ultimaitech2.fittrack.domain.recordsOf
import io.github.ultimaitech2.fittrack.domain.relativeWeek
import io.github.ultimaitech2.fittrack.domain.toDisplay
import io.github.ultimaitech2.fittrack.domain.trendOf
import io.github.ultimaitech2.fittrack.domain.weekIndex
import io.github.ultimaitech2.fittrack.domain.weekKeyFromIndex
import io.github.ultimaitech2.fittrack.domain.weekLongDate
import io.github.ultimaitech2.fittrack.domain.weekNumber
import io.github.ultimaitech2.fittrack.domain.weekOverWeek
import io.github.ultimaitech2.fittrack.domain.weekRange
import io.github.ultimaitech2.fittrack.domain.weekShortDate
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.ui.LocalEnv
import io.github.ultimaitech2.fittrack.ui.Nav
import io.github.ultimaitech2.fittrack.ui.Page
import io.github.ultimaitech2.fittrack.ui.Routes
import io.github.ultimaitech2.fittrack.ui.appState
import io.github.ultimaitech2.fittrack.ui.components.BackLink
import io.github.ultimaitech2.fittrack.ui.components.Bar
import io.github.ultimaitech2.fittrack.ui.components.BarChart
import io.github.ultimaitech2.fittrack.ui.components.ButtonKind
import io.github.ultimaitech2.fittrack.ui.components.Card
import io.github.ultimaitech2.fittrack.ui.components.CardNote
import io.github.ultimaitech2.fittrack.ui.components.CardTitle
import io.github.ultimaitech2.fittrack.ui.components.ConfirmSheet
import io.github.ultimaitech2.fittrack.ui.components.Divider
import io.github.ultimaitech2.fittrack.ui.components.EmptyState
import io.github.ultimaitech2.fittrack.ui.components.FitButton
import io.github.ultimaitech2.fittrack.ui.components.FitIcon
import io.github.ultimaitech2.fittrack.ui.components.Icon
import io.github.ultimaitech2.fittrack.ui.components.Label
import io.github.ultimaitech2.fittrack.ui.components.LineChart
import io.github.ultimaitech2.fittrack.ui.components.PageHead
import io.github.ultimaitech2.fittrack.ui.components.Point
import io.github.ultimaitech2.fittrack.ui.components.SectionTitle
import io.github.ultimaitech2.fittrack.ui.components.Segmented
import io.github.ultimaitech2.fittrack.ui.components.Tile
import io.github.ultimaitech2.fittrack.ui.components.TileSub
import io.github.ultimaitech2.fittrack.ui.rememberCurrentWeek
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitType
import kotlin.math.abs
import kotlin.math.max

private enum class WeekRange(val label: String, val weeks: Int) { W8("8 weeks", 8), M6("6 months", 26), ALL("All", 104) }

/** "+2.5 kg (+3.1%)", "−2 reps (−10%)" or "Same". */
@Composable
private fun ChangeCell(row: WeekChange, bodyweight: Boolean, unit: WeightUnit) {
    val c = Fit.colors
    val change = row.change
    if (change == null) {
        Text("First week", style = FitType.bodySmall, color = c.text2, textAlign = TextAlign.End)
        return
    }
    val dir = if (change > 0) 1 else if (change < 0) -1 else 0
    val size = abs(change)
    val amount = if (bodyweight) "${jsNumber(size)} ${if (size == 1.0) "rep" else "reps"}" else "${formatWeight(size, unit)} ${unit.key}"
    val sign = sign(change)
    val color = if (dir > 0) c.good else if (dir < 0) c.bad else c.text2
    val main = if (dir == 0) "Same" else "$sign$amount"
    val pct = row.changePct?.takeIf { dir != 0 }?.let { " ($sign${formatPct(it)})" }.orEmpty()
    val gap = row.gap?.takeIf { it > 1 }?.let { " · $it wks" }.orEmpty()
    FlowRow(
        Modifier.clearAndSetSemantics { contentDescription = "${if (dir > 0) "Up" else if (dir < 0) "Down" else "No change"} $main$pct$gap" },
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (dir > 0) FitIcon.TrendUp else if (dir < 0) FitIcon.TrendDown else FitIcon.Flat, color, size = 14.dp)
        Text(main, style = FitType.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = color)
        if (pct.isNotEmpty() || gap.isNotEmpty()) Text("$pct$gap".trim(), style = FitType.bodySmall.copy(fontFeatureSettings = "tnum"), color = color)
    }
}

/** A table: uppercase headings, rows divided by lines, last column to the right. */
@Composable
private fun Table(headings: List<String>, weights: List<Float>, rows: List<List<@Composable () -> Unit>>) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            headings.forEachIndexed { i, h ->
                Label(h, Modifier.weight(weights[i]), textAlign = if (i == headings.lastIndex) TextAlign.End else TextAlign.Start)
            }
        }
        rows.forEach { cells ->
            Divider()
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                cells.forEachIndexed { i, cell ->
                    Box(Modifier.weight(weights[i]), contentAlignment = if (i == cells.lastIndex) Alignment.TopEnd else Alignment.TopStart) { cell() }
                }
            }
        }
    }
}

@Composable
private fun Cell(text: String) =
    Text(text, style = FitType.bodySmall.copy(fontFeatureSettings = "tnum"), color = Fit.colors.text)

@Composable
fun ExerciseScreen(nav: Nav, key: String) {
    val env = LocalEnv.current
    val state = appState()
    val currentWeek = rememberCurrentWeek()
    val unit = state.settings.unit
    val c = Fit.colors
    var range by rememberSaveable { mutableStateOf(WeekRange.W8) }
    var confirmDelete by remember { mutableStateOf(false) }
    val p = remember(state, key) { buildProgress(state).find { it.key == key } }

    Page {
        BackLink("Progress") { nav.back() }

        if (p == null || p.weeks.isEmpty()) {
            EmptyState(null, "Nothing logged yet", "This exercise has no logged sets.") {
                FitButton("Log a workout", { nav.tab(Routes.LOG) }, kind = ButtonKind.PRIMARY, fill = false)
            }
            return@Page
        }

        val current = weekIndex(currentWeek)
        val from = if (range == WeekRange.ALL) max(p.weeks.first().index, current - range.weeks + 1) else current - range.weeks + 1
        val weeks = p.weeks.filter { it.index >= from }
        val records = recordsOf(p)
        val trend = trendOf(p)
        fun load(kg: Double) = "${formatWeight(kg, unit)} ${unit.key}"
        fun caption(weekKey: String) = "${relativeWeek(weekKey, currentWeek)} · ${weekRange(weekKey)}"
        fun reps(v: Double) = "${jsNumber(v)} reps"

        val points = weeks.map { w: WeekStat ->
            Point(w.index.toDouble(), caption(w.weekKey), if (p.bodyweight) w.maxReps else jsRound(toDisplay(metric(p, w), unit) * 10) / 10)
        }
        val changes = weekOverWeek(p).filter { it.index >= from }
        val heaviestPoints = changes.map {
            Point(it.index.toDouble(), caption(it.weekKey), if (p.bodyweight) it.value else jsRound(toDisplay(it.value, unit) * 100) / 100)
        }
        val byIndex = weeks.associateBy { it.index }
        val bars = if (weeks.isEmpty()) emptyList() else (weeks.first().index..max(current, weeks.last().index)).map { i ->
            val w = byIndex[i]
            val weekKey = weekKeyFromIndex(i)
            Bar(
                tick = weekShortDate(weekKey),
                caption = caption(weekKey),
                value = if (w == null) 0.0 else if (p.bodyweight) w.totalReps else toDisplay(w.volume, unit),
                soft = weekKey == currentWeek,
            )
        }
        val format = { v: Double -> if (p.bodyweight) reps(v) else "${jsNumber(v)} ${unit.key}" }
        val xLabel = { x: Double -> weekShortDate(weekKeyFromIndex(x.toInt())) }

        Column {
            PageHead(p.name)
            FlowRow(
                Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                TrendBadge(trend)
                Text(
                    (if (trend.dir == TrendDir.NEW) "Log a second week to see a trend" else "over ${trend.span} ${plural(trend.span, "week", "weeks")}") +
                        (if (p.archived) " · not in your plan" else ""),
                    style = FitType.bodySmall,
                    color = c.text2,
                )
            }
        }

        Segmented(WeekRange.entries.map { it to it.label }, range, { range = it }, onPage = true)

        if (weeks.isEmpty()) {
            Card { Text("No workouts logged in this period. Choose a longer range.", style = FitType.body, color = c.text2) }
        } else {
            Card {
                CardTitle(if (p.bodyweight) "Most reps, week over week" else "Heaviest set, week over week")
                CardNote(
                    if (p.bodyweight) "Most reps in one set each week, and the change from the previous week you did this exercise."
                    else "The heaviest weight you lifted each week, and the change from the previous week you did this exercise.",
                )
                LineChart(
                    heaviestPoints,
                    format = format,
                    formatTick = ::jsNumber,
                    xLabel = xLabel,
                    valueLabel = if (p.bodyweight) "Most reps" else "Heaviest (${unit.key})",
                    description = "${if (p.bodyweight) "Most reps" else "Heaviest weight"} per week for ${p.name}",
                )
                Box(Modifier.padding(top = 4.dp)) {
                    Table(
                        listOf("Week", if (p.bodyweight) "Most reps" else "Heaviest", "Change"),
                        listOf(0.9f, 1.1f, 1.3f),
                        changes.asReversed().map { ch ->
                            listOf(
                                {
                                    Column {
                                        Cell("Week ${weekNumber(ch.weekKey)}")
                                        Text(weekShortDate(ch.weekKey), style = FitType.note.copy(fontSize = FitType.badge.fontSize), color = c.text2)
                                    }
                                },
                                { Cell(if (p.bodyweight) reps(ch.value) else "${formatWeight(ch.value, unit)} ${unit.key} × ${jsNumber(ch.reps)}") },
                                { ChangeCell(ch, p.bodyweight, unit) },
                            )
                        },
                    )
                }
                if (changes.any { (it.gap ?: 0) > 1 }) CardNote("“2 wks” means the previous time was two weeks earlier.")
            }

            Card {
                CardTitle(if (p.bodyweight) "Best set" else "Estimated 1-rep max")
                CardNote(
                    if (p.bodyweight) "Most reps in a single set each week."
                    else "Your best set each week, converted to a one-rep equivalent (Epley formula).",
                )
                LineChart(
                    points,
                    format = format,
                    formatTick = ::jsNumber,
                    xLabel = xLabel,
                    valueLabel = if (p.bodyweight) "Reps" else "Est. 1RM (${unit.key})",
                    description = "${if (p.bodyweight) "Best set" else "Estimated one-rep max"} per week for ${p.name}",
                )
            }

            Card {
                CardTitle(if (p.bodyweight) "Total reps per week" else "Volume per week")
                CardNote(
                    when {
                        p.bodyweight -> "All reps over all sets."
                        p.bodyLoad -> "Weight × reps over all sets, your body weight included."
                        else -> "Weight × reps over all sets."
                    },
                )
                BarChart(
                    bars,
                    format = { if (p.bodyweight) "${formatInt(it)} reps" else "${formatInt(it)} ${unit.key}" },
                    formatTick = ::formatCompact,
                    valueLabel = if (p.bodyweight) "Reps" else "Volume (${unit.key})",
                    description = "${if (p.bodyweight) "Total reps" else "Volume"} per week for ${p.name}",
                )
            }
        }

        Column {
            SectionTitle("Records")
            val tiles = buildList<@Composable (Modifier) -> Unit> {
                records.heaviest?.let { r ->
                    add { m -> Tile("Heaviest set", formatWeight(r.weight, unit), m, small = " ${unit.key} × ${jsNumber(r.reps)}") { TileSub(weekLongDate(r.weekKey)) } }
                }
                records.bestE1rm?.let { r ->
                    add { m -> Tile("Best est. 1RM", formatWeight(r.value, unit, 1), m, small = " ${unit.key}") { TileSub("${load(r.weight)} × ${jsNumber(r.reps)}") } }
                }
                records.mostReps?.let { r ->
                    add { m ->
                        Tile("Most reps in a set", jsNumber(r.reps), m) {
                            TileSub(if (p.bodyweight) weekLongDate(r.weekKey) else "at ${load(r.weight)}")
                        }
                    }
                }
                records.bestVolume?.let { r ->
                    add { m -> Tile("Biggest week", formatCompact(toDisplay(r.volume, unit)), m, small = " ${unit.key}") { TileSub(weekLongDate(r.weekKey)) } }
                }
            }
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                tiles.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                        if (row.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
        }

        if (records.repsByWeight.size > 1) {
            Card {
                CardTitle("Best reps by weight")
                Table(
                    listOf("Weight", "Reps", "Week of"),
                    listOf(1f, 0.6f, 1.2f),
                    records.repsByWeight.map { r -> listOf({ Cell(load(r.weight)) }, { Cell(jsNumber(r.reps)) }, { Cell(weekLongDate(r.weekKey)) }) },
                )
            }
        }

        Column {
            SectionTitle("History")
            Card(Modifier.padding(top = 12.dp), padding = 0.dp) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    p.weeks.asReversed().forEachIndexed { i, w ->
                        if (i > 0) Divider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.width(104.dp)) {
                                Text("Week ${weekNumber(w.weekKey)}", style = FitType.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = c.text)
                                Text(weekLongDate(w.weekKey), style = FitType.note.copy(fontSize = FitType.badge.fontSize), color = c.text2)
                            }
                            Text(
                                w.sets.joinToString(" · ") { s ->
                                    if (s.weight > 0) "${formatWeight(s.weight, unit)} × ${jsNumber(s.reps)}" else "${jsNumber(s.reps)} reps"
                                },
                                style = FitType.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = c.text,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        if (p.archived) {
            Card {
                Text("This exercise is not in your plan. Its history is kept until you delete it.", style = FitType.body, color = c.text2)
                FitButton("Delete history", { confirmDelete = true }, kind = ButtonKind.DANGER_QUIET, icon = FitIcon.Trash, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }

    if (confirmDelete && p != null) {
        ConfirmSheet(
            title = "Delete history?",
            message = "All logged sets for ${p.name} will be removed. This cannot be undone.",
            confirmLabel = "Delete history",
            onConfirm = {
                env.dispatch(Action.DeleteHistory(p.ids))
                nav.back()
            },
            onClose = { confirmDelete = false },
        )
    }
}
