package io.github.ultimaitech2.fittrack.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.domain.bodyWeightChange
import io.github.ultimaitech2.fittrack.domain.dateKeyFromIndex
import io.github.ultimaitech2.fittrack.domain.dayIndex
import io.github.ultimaitech2.fittrack.domain.formatSignedWeight
import io.github.ultimaitech2.fittrack.domain.formatWeight
import io.github.ultimaitech2.fittrack.domain.fromDisplay
import io.github.ultimaitech2.fittrack.domain.isDateKey
import io.github.ultimaitech2.fittrack.domain.jsNumber
import io.github.ultimaitech2.fittrack.domain.jsRound
import io.github.ultimaitech2.fittrack.domain.longDay
import io.github.ultimaitech2.fittrack.domain.relativeDay
import io.github.ultimaitech2.fittrack.domain.shortDay
import io.github.ultimaitech2.fittrack.domain.toDisplay
import io.github.ultimaitech2.fittrack.model.BodyWeightEntry
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.ui.LocalEnv
import io.github.ultimaitech2.fittrack.ui.Nav
import io.github.ultimaitech2.fittrack.ui.Page
import io.github.ultimaitech2.fittrack.ui.appState
import io.github.ultimaitech2.fittrack.ui.components.BackLink
import io.github.ultimaitech2.fittrack.ui.components.ButtonKind
import io.github.ultimaitech2.fittrack.ui.components.Card
import io.github.ultimaitech2.fittrack.ui.components.CardNote
import io.github.ultimaitech2.fittrack.ui.components.CardTitle
import io.github.ultimaitech2.fittrack.ui.components.ConfirmSheet
import io.github.ultimaitech2.fittrack.ui.components.Divider
import io.github.ultimaitech2.fittrack.ui.components.Field
import io.github.ultimaitech2.fittrack.ui.components.FitButton
import io.github.ultimaitech2.fittrack.ui.components.FitIcon
import io.github.ultimaitech2.fittrack.ui.components.IconButton
import io.github.ultimaitech2.fittrack.ui.components.LineChart
import io.github.ultimaitech2.fittrack.ui.components.Notice
import io.github.ultimaitech2.fittrack.ui.components.NumberField
import io.github.ultimaitech2.fittrack.ui.components.PageHead
import io.github.ultimaitech2.fittrack.ui.components.Point
import io.github.ultimaitech2.fittrack.ui.components.SectionTitle
import io.github.ultimaitech2.fittrack.ui.components.Segmented
import io.github.ultimaitech2.fittrack.ui.components.Tile
import io.github.ultimaitech2.fittrack.ui.components.TileSub
import io.github.ultimaitech2.fittrack.ui.components.pressable
import io.github.ultimaitech2.fittrack.ui.rememberToday
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitShapes
import io.github.ultimaitech2.fittrack.ui.theme.FitSpace
import io.github.ultimaitech2.fittrack.ui.theme.FitType

private enum class DayRange(val label: String, val days: Long) { W8("8 weeks", 56), M6("6 months", 182), ALL("All", Long.MAX_VALUE / 4) }

private const val HISTORY_PREVIEW = 10
/** Anything outside this is a typing mistake. */
private const val MIN_KG = 20.0
private const val MAX_KG = 400.0
private const val DAY_MS = 86_400_000L

private fun round1(n: Double) = jsRound(n * 10) / 10
private fun shown(kg: Double, unit: WeightUnit) = "${formatWeight(kg, unit, 1)} ${unit.key}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(date: String, today: String, onChange: (String) -> Unit) {
    val c = Fit.colors
    var open by remember { mutableStateOf(false) }
    Field("Date") {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = FitSpace.control)
                .clip(FitShapes.control)
                .background(c.surface)
                .border(2.dp, c.borderStrong, FitShapes.control)
                .pressable({ open = true }, pressedScale = 1f, role = Role.Button, label = "Choose a date")
                .semantics { contentDescription = "Date, ${longDay(date)}" }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(if (date == today) "Today" else shortDay(date), style = FitType.body, color = c.text, maxLines = 1)
        }
    }
    if (open) {
        val last = dayIndex(today) * DAY_MS
        val state = rememberDatePickerState(
            initialSelectedDateMillis = dayIndex(date) * DAY_MS,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= last
            },
        )
        val colors = DatePickerDefaults.colors(containerColor = c.surface)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { onChange(dateKeyFromIndex(Math.floorDiv(it, DAY_MS))) }
                    open = false
                }) { Text("OK", style = FitType.strong, color = c.primaryText) }
            },
            dismissButton = { TextButton({ open = false }) { Text("Cancel", style = FitType.strong, color = c.primaryText) } },
            colors = colors,
        ) {
            DatePicker(state, colors = colors, showModeToggle = false)
        }
    }
}

@Composable
fun BodyWeightScreen(nav: Nav) {
    val env = LocalEnv.current
    val state = appState()
    val unit = state.settings.unit
    val entries = state.bodyWeights
    val today = rememberToday()
    val c = Fit.colors
    fun stored(date: String) = entries.find { it.date == date }?.let { round1(toDisplay(it.kg, unit)) }

    var date by rememberSaveable { mutableStateOf(today) }
    var weight by rememberSaveable { mutableStateOf(stored(today)) }
    var message by remember { mutableStateOf<Message?>(null) }
    var range by rememberSaveable { mutableStateOf(DayRange.W8) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<BodyWeightEntry?>(null) }

    fun save() {
        val kg = weight?.let { fromDisplay(it, unit) } ?: 0.0
        if (!isDateKey(date) || date > today) {
            message = Message(false, "Choose a date that is not in the future.")
            return
        }
        if (kg < MIN_KG || kg > MAX_KG) {
            message = Message(false, "Enter a weight between ${formatWeight(MIN_KG, unit, 0)} and ${formatWeight(MAX_KG, unit, 0)} ${unit.key}.")
            return
        }
        env.dispatch(Action.SetBodyWeight(date, kg))
        message = Message(true, "Saved ${shown(kg, unit)} for ${relativeDay(date, today).lowercase()}.")
    }

    val latest = entries.lastOrNull()
    val change = bodyWeightChange(entries)
    val from = dayIndex(today) - range.days + 1
    val points = entries.filter { dayIndex(it.date) >= from }
        .map { Point(dayIndex(it.date).toDouble(), longDay(it.date), round1(toDisplay(it.kg, unit))) }
    val newestFirst = entries.asReversed()
    val listed = if (showAll) newestFirst else newestFirst.take(HISTORY_PREVIEW)

    Page {
        BackLink("Progress") { nav.back() }
        PageHead("Body weight", "Sets logged without a weight count your body weight × reps, so pull-ups and dips show up in your volume.")

        Card {
            CardTitle("Log your weight")
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Field("Weight (${unit.key})", Modifier.weight(1f)) {
                        NumberField(
                            weight,
                            onChange = {
                                weight = it
                                message = null
                            },
                            label = "Weight (${unit.key})",
                            placeholder = latest?.let { formatWeight(it.kg, unit, 1) } ?: "0",
                            decimal = true,
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        DateField(date, today) {
                            date = it
                            weight = stored(it)
                            message = null
                        }
                    }
                }
                FitButton(if (stored(date) == null) "Save" else "Update", ::save, kind = ButtonKind.PRIMARY)
            }
            message?.let { Notice(it.text, it.ok, Modifier.padding(top = 12.dp)) }
        }

        if (latest != null) {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics { contentDescription = "Summary" },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Tile("Latest", formatWeight(latest.kg, unit, 1), Modifier.weight(1f).fillMaxHeight(), small = " ${unit.key}") {
                    TileSub(relativeDay(latest.date, today))
                }
                Tile(
                    "Change",
                    change?.let { formatSignedWeight(it.deltaKg, unit) } ?: "–",
                    Modifier.weight(1f).fillMaxHeight(),
                    small = if (change != null) " ${unit.key}" else null,
                ) {
                    TileSub(change?.let { "since ${longDay(it.base.date)}" } ?: "Needs a second entry")
                }
            }

            Segmented(DayRange.entries.map { it to it.label }, range, { range = it }, onPage = true)

            Card {
                CardTitle("Trend")
                if (points.isEmpty()) {
                    CardNote("No entries in this period. Choose a longer range.")
                } else {
                    LineChart(
                        points,
                        format = { "${jsNumber(it)} ${unit.key}" },
                        formatTick = ::jsNumber,
                        xLabel = { shortDay(dateKeyFromIndex(it.toLong())) },
                        valueLabel = "Weight (${unit.key})",
                        description = "Body weight over time",
                        heading = "Date",
                    )
                }
            }

            Column {
                SectionTitle("Entries")
                Card(Modifier.padding(top = 12.dp), padding = 0.dp) {
                    Column(Modifier.padding(start = 16.dp, end = 4.dp)) {
                        listed.forEachIndexed { i, entry ->
                            if (i > 0) Divider()
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(relativeDay(entry.date, today), style = FitType.bodySmall.copy(fontWeight = FitType.strong.fontWeight), color = c.text, modifier = Modifier.weight(1f))
                                Text(shown(entry.kg, unit), style = FitType.bodySmall.copy(fontFeatureSettings = "tnum"), color = c.text)
                                IconButton(FitIcon.Trash, "Delete the entry of ${longDay(entry.date)}", { pendingDelete = entry }, size = 18.dp)
                            }
                        }
                    }
                }
                if (newestFirst.size > HISTORY_PREVIEW && !showAll) {
                    FitButton("Show all ${newestFirst.size} entries", { showAll = true }, kind = ButtonKind.QUIET, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        ConfirmSheet(
            title = "Delete this entry?",
            message = "${shown(entry.kg, unit)} on ${longDay(entry.date)} will be removed.",
            confirmLabel = "Delete entry",
            onConfirm = {
                env.dispatch(Action.DeleteBodyWeight(entry.date))
                if (entry.date == date) weight = null
                message = null
            },
            onClose = { pendingDelete = null },
        )
    }
}
