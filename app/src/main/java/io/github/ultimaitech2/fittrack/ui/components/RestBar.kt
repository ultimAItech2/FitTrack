package io.github.ultimaitech2.fittrack.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.rest.Rest
import io.github.ultimaitech2.fittrack.rest.formatClock
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitMotion
import io.github.ultimaitech2.fittrack.ui.theme.FitType
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.max

private const val STEP_SECONDS = 15

/** The running rest timer. It sits above the tab bar on every screen until it is stopped. */
@Composable
fun RestBar(rest: Rest, now: () -> Long, onAdd: (Int) -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    var time by remember { mutableLongStateOf(now()) }
    LaunchedEffect(rest) {
        while (true) {
            time = now()
            delay(250)
        }
    }
    val left = ceil((rest.endsAt - time) / 1000.0).toLong()
    val over = left <= 0
    val colors = Fit.colors
    val bg by animateColorAsState(if (over) colors.primary else colors.surface, tween(FitMotion.STATE), label = "rest bg")
    val fg = if (over) colors.onPrimary else colors.text
    val fg2 = if (over) colors.onPrimary else colors.text2

    Column(
        modifier
            .fillMaxWidth()
            .background(bg)
            .drawBehind {
                if (!over) drawLine(colors.border, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            }
            .semantics { paneTitle = "Rest timer" },
    ) {
        if (!over) {
            val fraction = (max(0L, rest.endsAt - time) / 1000f / rest.total).coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(colors.surface2)
                    .drawBehind { drawRect(colors.primary, size = Size(size.width * fraction, size.height)) }
                    .semantics {
                        contentDescription = "Rest remaining"
                        progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    },
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (over) "+${formatClock(-left.toDouble())}" else formatClock(left.toDouble()),
                    style = FitType.clock.copy(fontFeatureSettings = "tnum"),
                    color = fg,
                    maxLines = 1,
                    // The ticking time is not read out; the end is announced once below.
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = if (over) "Time since the rest ended" else "Rest time left"
                    },
                )
                Text(
                    "${if (over) "Rest over" else "Rest"} · ${rest.label}",
                    style = FitType.note.copy(fontSize = FitType.badge.fontSize),
                    color = fg2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (!over) {
                Chip("+$STEP_SECONDS s", onClick = { onAdd(STEP_SECONDS) }, modifier = Modifier.semantics { contentDescription = "Add $STEP_SECONDS seconds" })
            }
            IconButton(
                FitIcon.Close,
                description = if (over) "Dismiss rest timer" else "Stop rest timer",
                onClick = onStop,
                tint = fg2,
            )
        }
    }
}
