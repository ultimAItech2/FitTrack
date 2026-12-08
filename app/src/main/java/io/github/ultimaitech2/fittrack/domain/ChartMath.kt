package io.github.ultimaitech2.fittrack.domain

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Rounded axis values that cover min..max with about `count` steps. */
fun niceTicks(min: Double, max: Double, count: Int = 4): List<Double> {
    var lo = min
    var hi = max
    if (!(hi > lo)) {
        val pad = if (Math.abs(lo) > 0) Math.abs(lo) * 0.05 else 1.0
        lo -= pad
        hi += pad
    }
    val rough = (hi - lo) / count
    val pow = 10.0.pow(floor(log10(rough)))
    val norm = rough / pow
    val step = (if (norm >= 5) 10.0 else if (norm >= 2) 5.0 else if (norm >= 1) 2.0 else 1.0) * pow
    val ticks = mutableListOf<Double>()
    var v = floor(lo / step + 1e-9) * step
    val end = ceil(hi / step - 1e-9) * step
    while (v <= end + step / 2) {
        ticks += jsRound(v * 1e6) / 1e6
        v += step
    }
    return ticks
}
