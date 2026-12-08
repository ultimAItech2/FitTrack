package io.github.ultimaitech2.fittrack.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** JavaScript's Math.round: halves round up, towards positive infinity. */
fun jsRound(x: Double): Double = Math.floor(x + 0.5)

/**
 * A number as JavaScript's String(n) writes it: "82.5", "100", "0.001",
 * "1e-7", "1e+21". Used wherever the web version did, so stored data and
 * text look the same.
 */
fun jsNumber(d: Double): String {
    if (d.isNaN()) return "NaN"
    if (d.isInfinite()) return if (d > 0) "Infinity" else "-Infinity"
    if (d == 0.0) return "0"
    val abs = Math.abs(d)
    if (abs < 1e21 && abs >= 1e-7) {
        if (d == Math.rint(d) && abs < 9.0e15) return d.toLong().toString()
        return BigDecimal(d.toString()).stripTrailingZeros().toPlainString()
    }
    // Exponent form: "1.5e-7", "1e+21".
    val bd = BigDecimal(d.toString()).stripTrailingZeros()
    val digits = bd.unscaledValue().abs().toString()
    val exponent = digits.length - 1 - bd.scale()
    val mantissa = if (digits.length == 1) digits else digits[0] + "." + digits.substring(1)
    return (if (d < 0) "-" else "") + mantissa + "e" + (if (exponent >= 0) "+" else "") + exponent
}

/**
 * Like Intl.NumberFormat('en-GB', { maximumFractionDigits }): rounds half away
 * from zero, drops trailing zeros, groups thousands with commas.
 */
fun ukNumber(n: Double, maxFractionDigits: Int): String {
    if (n.isNaN()) return "NaN"
    if (n.isInfinite()) return if (n > 0) "∞" else "-∞"
    val negative = n < 0 || (n == 0.0 && 1.0 / n < 0)
    val rounded = BigDecimal(Math.abs(n).toString()).setScale(maxFractionDigits, RoundingMode.HALF_UP).stripTrailingZeros()
    val plain = rounded.toPlainString()
    val intPart = plain.substringBefore('.')
    val frac = plain.substringAfter('.', "")
    val grouped = intPart.reversed().chunked(3).joinToString(",").reversed()
    return (if (negative) "-" else "") + grouped + (if (frac.isEmpty()) "" else ".$frac")
}
