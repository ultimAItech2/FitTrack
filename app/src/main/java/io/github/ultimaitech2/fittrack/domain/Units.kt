package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.WeightUnit

const val LB_PER_KG = 2.2046226218

fun toDisplay(kg: Double, unit: WeightUnit): Double = if (unit == WeightUnit.KG) kg else kg * LB_PER_KG

fun fromDisplay(value: Double, unit: WeightUnit): Double = if (unit == WeightUnit.KG) value else value / LB_PER_KG

/** "82.5", "100", "135" – at most two decimals, no trailing zeros. */
fun formatWeight(kg: Double, unit: WeightUnit, decimals: Int = 2): String {
    val v = toDisplay(kg, unit)
    val factor = Math.pow(10.0, decimals.toDouble())
    return jsNumber(jsRound(v * factor) / factor)
}

/** A change in weight with its sign and one decimal: "+0.8", "−1.2" (a real minus sign) or "0". */
fun formatSignedWeight(kg: Double, unit: WeightUnit): String {
    val value = jsRound(toDisplay(kg, unit) * 10) / 10
    val sign = if (value > 0) "+" else if (value < 0) "−" else ""
    return sign + jsNumber(Math.abs(value))
}

fun formatInt(n: Double): String = ukNumber(n, 0)

/** 1,284 / 12.9K / 4.2M */
fun formatCompact(n: Double): String {
    val abs = Math.abs(n)
    if (abs >= 1_000_000) return "${ukNumber(n / 1_000_000, 1)}M"
    if (abs >= 10_000) return "${ukNumber(n / 1000, 1)}K"
    return ukNumber(n, 0)
}

fun formatPct(pct: Double): String {
    val abs = Math.abs(pct)
    val text = if (abs >= 10) jsNumber(jsRound(abs)) else ukNumber(abs, 1)
    return "$text%"
}

/** Accepts "82.5" and "82,5". Returns null for empty or invalid input. */
fun parseNumber(text: String): Double? {
    val cleaned = text.trim().replaceFirst(',', '.')
    if (cleaned.isEmpty()) return null
    val n = jsNumberFromString(cleaned) ?: return null
    return if (n.isFinite() && n >= 0) n else null
}

private val DECIMAL = Regex("""^[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?$""")
private val HEX = Regex("""^0[xX][0-9a-fA-F]+$|^0[oO][0-7]+$|^0[bB][01]+$""")

/** JavaScript's Number(text) for trimmed input. */
private fun jsNumberFromString(s: String): Double? = when {
    DECIMAL.matches(s) -> s.toDouble()
    HEX.matches(s) -> when (s[1].lowercaseChar()) {
        'x' -> s.substring(2).toLong(16).toDouble()
        'o' -> s.substring(2).toLong(8).toDouble()
        else -> s.substring(2).toLong(2).toDouble()
    }
    s == "Infinity" || s == "+Infinity" -> Double.POSITIVE_INFINITY
    s == "-Infinity" -> Double.NEGATIVE_INFINITY
    else -> null
}
