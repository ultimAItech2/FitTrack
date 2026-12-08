package io.github.ultimaitech2.fittrack.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ultimaitech2.fittrack.domain.niceTicks
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class Bar(
    /** Short label for the x axis. */
    val tick: String,
    /** Longer description for the readout and the table. */
    val caption: String,
    val value: Double,
    /** Drawn lighter, e.g. a period that is still in progress. */
    val soft: Boolean = false,
)

class Point(
    /** Position on the time axis (running week or day number). */
    val x: Double,
    val caption: String,
    val value: Double,
)

/**
 * Taps anywhere in the app, in window coordinates. A chart clears the value it
 * shows when the next tap lands outside it, as the web version did.
 */
val LocalTaps = staticCompositionLocalOf<MutableSharedFlow<Offset>?> { null }

/** Reports every touch on this layout (the app's root) to the charts below it. */
@Composable
fun TapBroadcaster(modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit) {
    val taps = remember { MutableSharedFlow<Offset>(extraBufferCapacity = 8) }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    CompositionLocalProvider(LocalTaps provides taps) {
        content(
            modifier
                .onGloballyPositioned { coords = it }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type != PointerEventType.Press) continue
                            val at = event.changes.firstOrNull()?.position ?: continue
                            taps.tryEmit(coords?.takeIf { it.isAttached }?.localToWindow(at) ?: at)
                        }
                    }
                },
        )
    }
}

private val tickStyle = TextStyle(fontFamily = FitType.body.fontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum")

/** The selected index, with touch, drag and outside-tap handling. */
private class Scrub {
    var active by mutableStateOf<Int?>(null)
    var bounds: Rect? = null
}

@Composable
private fun rememberScrub(count: Int): Scrub {
    val scrub = remember { Scrub() }
    if (scrub.active != null && scrub.active!! >= count) scrub.active = null
    val taps = LocalTaps.current
    LaunchedEffect(taps) {
        taps?.collect { at ->
            if (scrub.active != null && scrub.bounds?.contains(at) != true) scrub.active = null
        }
    }
    return scrub
}

private fun Modifier.scrubbing(scrub: Scrub, count: Int, indexAt: (Float) -> Int): Modifier =
    onGloballyPositioned { scrub.bounds = it.boundsInWindow() }
        .pointerInput(count) {
            if (count == 0) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                scrub.active = indexAt(down.position.x)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    // A vertical scroll of the page has taken over.
                    if (!change.pressed || change.isConsumed) break
                    scrub.active = indexAt(change.position.x)
                }
            }
        }

/** Value and caption above the plot. */
@Composable
private fun Readout(value: String, caption: String?) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        Text(value, style = FitType.readout.copy(lineHeight = 33.sp), color = Fit.colors.text)
        if (caption != null) {
            Text(caption, style = FitType.note, color = Fit.colors.text2, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

/** The "Show as table" fallback: newest first, also the screen-reader path. */
@Composable
private fun ChartTable(heading: String, valueLabel: String, rows: List<Pair<String, String>>) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(top = 6.dp)) {
        Row(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .pressable(onClick = { open = !open }, label = if (open) "Hide table" else "Show as table"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(if (open) FitIcon.Up else FitIcon.Down, tint = Fit.colors.primaryText, size = 16.dp)
            Text("Show as table", style = FitType.note.copy(fontWeight = FitType.strong.fontWeight), color = Fit.colors.primaryText)
        }
        AnimatedVisibility(open) {
            Column {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Label(heading, Modifier.weight(1f))
                    Label(valueLabel, textAlign = TextAlign.End)
                }
                rows.forEach { (caption, value) ->
                    Divider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(caption, style = FitType.note.copy(fontFeatureSettings = "tnum"), color = Fit.colors.text, modifier = Modifier.weight(1f))
                        Text(value, style = FitType.note.copy(fontFeatureSettings = "tnum"), color = Fit.colors.text, textAlign = TextAlign.End)
                    }
                }
            }
        }
    }
}

private fun DrawScope.label(layout: TextLayoutResult, x: Float, y: Float, color: androidx.compose.ui.graphics.Color) =
    drawText(layout, color = color, topLeft = Offset(x, y))

private fun TextMeasurer.tick(text: String): TextLayoutResult = measure(text, tickStyle, softWrap = false)

/** Rounded at the data end, square on the baseline. */
private fun barPath(x: Float, y: Float, w: Float, h: Float, radius: Float): Path {
    val r = min(radius, min(h, w / 2))
    return Path().apply {
        moveTo(x, y + h)
        lineTo(x, y + r)
        quadraticTo(x, y, x + r, y)
        lineTo(x + w - r, y)
        quadraticTo(x + w, y, x + w, y + r)
        lineTo(x + w, y + h)
        close()
    }
}

@Composable
fun BarChart(
    bars: List<Bar>,
    format: (Double) -> String,
    formatTick: (Double) -> String,
    valueLabel: String,
    description: String,
    modifier: Modifier = Modifier,
    heading: String = "Week",
) {
    val colors = Fit.colors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val scrub = rememberScrub(bars.size)
    var widthPx by remember { mutableIntStateOf(0) }

    val maxValue = bars.maxOfOrNull { it.value }?.coerceAtLeast(0.0) ?: 0.0
    val ticks = niceTicks(0.0, if (maxValue > 0) maxValue else 1.0, 3)
    val top = ticks.last()
    val yLabels = ticks.map { measurer.tick(formatTick(it)) }
    val xLabels = bars.map { measurer.tick(it.tick) }

    with(density) {
        // The web margins, widened only when larger text needs the room.
        val left = max(42.dp.toPx(), (yLabels.maxOfOrNull { it.size.width } ?: 0) + 8.dp.toPx())
        val right = 4.dp.toPx()
        val topM = 8.dp.toPx()
        val labelH = xLabels.maxOfOrNull { it.size.height }?.toFloat() ?: 16.sp.toPx()
        val bottom = max(24.dp.toPx(), labelH + 8.dp.toPx())
        val height = 156.dp.toPx() + bottom
        val plotW = max(0f, widthPx - left - right)
        val plotH = height - topM - bottom
        val band = if (bars.isNotEmpty()) plotW / bars.size else 0f
        val barW = max(2.dp.toPx(), min(24.dp.toPx(), min(band - 2.dp.toPx(), max(band * 0.76f, 6.dp.toPx()))))
        val widest = xLabels.maxOfOrNull { it.size.width }?.toFloat() ?: 0f
        val every = max(1, ceil(max(54.dp.toPx(), widest + 10.dp.toPx()) / (if (band > 0) band else 1f)).toInt())
        val half = max(24.dp.toPx(), widest / 2)
        fun y(v: Double) = topM + plotH - (v / top * plotH).toFloat()

        val shown = scrub.active ?: (bars.size - 1)
        val indexAt = { x: Float -> floor((x - left) / (if (band > 0) band else 1f)).toInt().coerceIn(0, max(0, bars.size - 1)) }

        Column(modifier.padding(top = 10.dp)) {
            Readout(bars.getOrNull(shown)?.let { format(it.value) } ?: "–", bars.getOrNull(shown)?.caption)
            Canvas(
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .height(height.toDp())
                    .onSizeChanged { widthPx = it.width }
                    .scrubbing(scrub, bars.size, indexAt)
                    .clearAndSetSemantics { contentDescription = "$description. Choose Show as table to read single values." },
            ) {
                if (widthPx == 0) return@Canvas
                ticks.forEachIndexed { i, t ->
                    val ty = y(t).roundToInt() + 0.5f
                    drawLine(if (t == 0.0) colors.axis else colors.grid, Offset(left, ty), Offset(size.width - right, ty), 1.dp.toPx())
                    val l = yLabels[i]
                    label(l, left - 6.dp.toPx() - l.size.width, ty - l.size.height / 2f, colors.text2)
                }
                bars.forEachIndexed { i, b ->
                    val cx = left + band * (i + 0.5f)
                    val h = if (b.value > 0) max(2.dp.toPx(), topM + plotH - y(b.value)) else 0f
                    if (h > 0) {
                        val dim = scrub.active != null && scrub.active != i
                        drawPath(
                            barPath(cx - barW / 2, topM + plotH - h, barW, h, 4.dp.toPx()),
                            color = if (b.soft) colors.seriesSoft else colors.series,
                            alpha = if (dim) 0.4f else 1f,
                        )
                    }
                    if ((bars.size - 1 - i) % every == 0) {
                        val l = xLabels[i]
                        val lx = max(left + half, min(size.width - half, cx))
                        label(l, lx - l.size.width / 2f, size.height - 6.dp.toPx() - l.size.height + 3.dp.toPx(), colors.text2)
                    }
                }
            }
            ChartTable(heading, valueLabel, bars.asReversed().map { it.caption to format(it.value) })
        }
    }
}

@Composable
fun LineChart(
    points: List<Point>,
    format: (Double) -> String,
    formatTick: (Double) -> String,
    xLabel: (Double) -> String,
    valueLabel: String,
    description: String,
    modifier: Modifier = Modifier,
    heading: String = "Week",
) {
    val colors = Fit.colors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val scrub = rememberScrub(points.size)
    var widthPx by remember { mutableIntStateOf(0) }

    val minX = points.minOfOrNull { it.x } ?: 0.0
    val maxX = points.maxOfOrNull { it.x } ?: 0.0
    val ticks = if (points.isEmpty()) listOf(0.0, 1.0) else niceTicks(points.minOf { it.value }, points.maxOf { it.value }, 3)
    val lo = ticks.first()
    val hi = ticks.last()
    val yLabels = ticks.map { measurer.tick(formatTick(it)) }

    with(density) {
        val left = max(42.dp.toPx(), (yLabels.maxOfOrNull { it.size.width } ?: 0) + 8.dp.toPx())
        val right = 12.dp.toPx()
        val topM = 10.dp.toPx()
        val sample = measurer.tick(xLabel(maxX))
        val bottom = max(24.dp.toPx(), sample.size.height + 8.dp.toPx())
        val height = 166.dp.toPx() + bottom
        val plotW = max(0f, widthPx - left - right)
        val plotH = height - topM - bottom
        fun px(x: Double) = if (maxX == minX) left + plotW / 2 else left + ((x - minX) / (maxX - minX)).toFloat() * plotW
        fun py(v: Double) = topM + plotH - ((v - lo) / (hi - lo)).toFloat() * plotH

        val last = points.size - 1
        val shown = scrub.active ?: last
        val indexAt = { target: Float ->
            var best = 0
            points.forEachIndexed { i, p -> if (abs(px(p.x) - target) < abs(px(points[best].x) - target)) best = i }
            best
        }
        // First, middle and last position on the time axis, where they fit.
        val xTicks = when {
            maxX == minX -> listOf(minX)
            plotW > 220.dp.toPx() && maxX - minX >= 4 -> listOf(minX, Math.round((minX + maxX) / 2).toDouble(), maxX)
            else -> listOf(minX, maxX)
        }
        val xLabels = xTicks.map { measurer.tick(xLabel(it)) }

        Column(modifier.padding(top = 10.dp)) {
            Readout(points.getOrNull(shown)?.let { format(it.value) } ?: "–", points.getOrNull(shown)?.caption)
            Canvas(
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .height(height.toDp())
                    .onSizeChanged { widthPx = it.width }
                    .scrubbing(scrub, points.size, indexAt)
                    .clearAndSetSemantics { contentDescription = "$description. Choose Show as table to read single values." },
            ) {
                if (widthPx == 0 || points.isEmpty()) return@Canvas
                ticks.forEachIndexed { i, t ->
                    val ty = py(t).roundToInt() + 0.5f
                    drawLine(colors.grid, Offset(left, ty), Offset(size.width - right, ty), 1.dp.toPx())
                    val l = yLabels[i]
                    label(l, left - 6.dp.toPx() - l.size.width, ty - l.size.height / 2f, colors.text2)
                }
                xTicks.forEachIndexed { i, x ->
                    val l = xLabels[i]
                    val anchor = px(x)
                    val lx = when {
                        xTicks.size == 1 -> anchor - l.size.width / 2f
                        i == 0 -> anchor
                        i == xTicks.size - 1 -> anchor - l.size.width
                        else -> anchor - l.size.width / 2f
                    }
                    label(l, lx, size.height - 3.dp.toPx() - l.size.height, colors.text2)
                }
                if (scrub.active != null) {
                    val cx = px(points[shown].x).roundToInt() + 0.5f
                    drawLine(colors.axis, Offset(cx, topM), Offset(cx, topM + plotH), 1.dp.toPx())
                }
                val path = Path()
                points.forEachIndexed { i, p ->
                    if (i == 0) path.moveTo(px(p.x), py(p.value)) else path.lineTo(px(p.x), py(p.value))
                }
                drawPath(path, colors.series, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                if (points.size <= 16) points.forEach { drawCircle(colors.series, 2.5.dp.toPx(), Offset(px(it.x), py(it.value))) }
                val dot = Offset(px(points[shown].x), py(points[shown].value))
                drawCircle(colors.surface, 6.dp.toPx(), dot)
                drawCircle(colors.series, 5.dp.toPx(), dot)
            }
            ChartTable(heading, valueLabel, points.asReversed().map { it.caption to format(it.value) })
        }
    }
}

/** A small trend line: muted stroke, the latest value marked in the accent colour. */
@Composable
fun Sparkline(points: List<Pair<Double, Double>>, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return
    val colors = Fit.colors
    Canvas(modifier.size(84.dp, 32.dp)) {
        val pad = 5.dp.toPx()
        val w = size.width
        val h = size.height
        val minX = points.minOf { it.first }
        val maxX = points.maxOf { it.first }
        val lo = points.minOf { it.second }
        val hi = points.maxOf { it.second }
        fun px(x: Double) = if (maxX == minX) w - pad else pad + ((x - minX) / (maxX - minX)).toFloat() * (w - 2 * pad)
        fun py(v: Double) = if (hi == lo) h / 2 else h - pad - ((v - lo) / (hi - lo)).toFloat() * (h - 2 * pad)
        if (points.size > 1) {
            val path = Path()
            points.forEachIndexed { i, (x, v) -> if (i == 0) path.moveTo(px(x), py(v)) else path.lineTo(px(x), py(v)) }
            drawPath(path, colors.axis, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val (ex, ev) = points.last()
        drawCircle(colors.surface, 4.25.dp.toPx(), Offset(px(ex), py(ev)))
        drawCircle(colors.series, 3.5.dp.toPx(), Offset(px(ex), py(ev)))
    }
}
