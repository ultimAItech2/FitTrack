package io.github.ultimaitech2.fittrack.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.domain.DayState
import io.github.ultimaitech2.fittrack.domain.addWeeks
import io.github.ultimaitech2.fittrack.domain.dayStatus
import io.github.ultimaitech2.fittrack.domain.formatInt
import io.github.ultimaitech2.fittrack.domain.isWeekKey
import io.github.ultimaitech2.fittrack.domain.relativeWeek
import io.github.ultimaitech2.fittrack.domain.toDisplay
import io.github.ultimaitech2.fittrack.domain.weekIndex
import io.github.ultimaitech2.fittrack.domain.weekNumber
import io.github.ultimaitech2.fittrack.domain.weekRange
import io.github.ultimaitech2.fittrack.ui.Nav
import io.github.ultimaitech2.fittrack.ui.Page
import io.github.ultimaitech2.fittrack.ui.Routes
import io.github.ultimaitech2.fittrack.ui.appState
import io.github.ultimaitech2.fittrack.ui.components.ButtonKind
import io.github.ultimaitech2.fittrack.ui.components.EmptyState
import io.github.ultimaitech2.fittrack.ui.components.FitButton
import io.github.ultimaitech2.fittrack.ui.components.FitIcon
import io.github.ultimaitech2.fittrack.ui.components.Icon
import io.github.ultimaitech2.fittrack.ui.components.IconButton
import io.github.ultimaitech2.fittrack.ui.components.PageHead
import io.github.ultimaitech2.fittrack.ui.components.RowCard
import io.github.ultimaitech2.fittrack.ui.components.RowText
import io.github.ultimaitech2.fittrack.ui.components.SquareKind
import io.github.ultimaitech2.fittrack.ui.components.StatusSquare
import io.github.ultimaitech2.fittrack.ui.rememberCurrentWeek
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitShapes
import io.github.ultimaitech2.fittrack.ui.theme.FitType

fun DayState.square() = when (this) {
    DayState.OPEN -> SquareKind.OPEN
    DayState.PARTIAL -> SquareKind.PARTIAL
    DayState.DONE -> SquareKind.DONE
}

fun plural(n: Int, one: String, many: String) = if (n == 1) one else many

/** A line under a form: confirmation or error. */
class Message(val ok: Boolean, val text: String)

@Composable
fun LogScreen(nav: Nav, week: String?) {
    val state = appState()
    val currentWeek = rememberCurrentWeek()
    if (week != null && !isWeekKey(week)) {
        LaunchedEffect(Unit) { nav.replace(Routes.LOG) }
        return
    }
    val unit = state.settings.unit
    val weekKey = week ?: currentWeek
    val isCurrent = weekKey == currentWeek
    val canGoForward = weekIndex(weekKey) < weekIndex(currentWeek)
    fun go(n: Int) {
        val target = addWeeks(weekKey, n)
        nav.replace(Routes.log(target.takeIf { it != currentWeek }))
    }

    Page {
        PageHead("Log", "Enter weight and reps for each set. Everything is saved as you type.")

        Row(
            Modifier
                .fillMaxWidth()
                .clip(FitShapes.card)
                .background(Fit.colors.surface)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(FitIcon.Back, "Previous week", onClick = { go(-1) })
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    relativeWeek(weekKey, currentWeek).uppercase(),
                    style = FitType.sectionTitle.copy(fontSize = FitType.button.fontSize, lineHeight = FitType.button.lineHeight),
                    color = Fit.colors.text,
                    textAlign = TextAlign.Center,
                )
                Text("Week ${weekNumber(weekKey)} · ${weekRange(weekKey)}", style = FitType.note, color = Fit.colors.text2, textAlign = TextAlign.Center)
            }
            IconButton(FitIcon.Forward, "Next week", onClick = { go(1) }, enabled = canGoForward)
        }

        val days = state.plan.days
        if (days.isEmpty()) {
            EmptyState(FitIcon.Log, "No plan yet", "Create your training days first. They appear here every week, ready to fill in.") {
                FitButton("Create plan", onClick = { nav.tab(Routes.PLAN) }, kind = ButtonKind.PRIMARY)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                days.forEachIndexed { i, day ->
                    val st = dayStatus(state, weekKey, day)
                    val empty = day.exercises.isEmpty()
                    val n = day.exercises.size
                    RowCard(
                        onClick = { if (empty) nav.tab(Routes.PLAN) else nav.go(Routes.logDay(weekKey, day.id)) },
                        enabled = !empty,
                    ) {
                        StatusSquare(st.status.square(), content = if (st.status == DayState.DONE) null else "${i + 1}")
                        RowText(
                            day.name,
                            when {
                                empty -> "No exercises yet. Tap to add some."
                                st.status == DayState.OPEN -> "$n ${plural(n, "exercise", "exercises")} · not logged"
                                st.status == DayState.DONE -> "Done · ${formatInt(toDisplay(st.volume, unit))} ${unit.key} lifted"
                                else -> "${st.done} of ${st.total} exercises logged"
                            },
                        )
                        Icon(FitIcon.Forward, Fit.colors.text2, size = 18.dp)
                    }
                }
            }
        }

        if (!isCurrent) {
            FitButton("Back to this week", onClick = { nav.replace(Routes.LOG) }, kind = ButtonKind.QUIET, modifier = Modifier.fillMaxWidth())
        }
    }
}
