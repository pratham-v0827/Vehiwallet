package com.pratha.vehiwallet.core.export

/** Exclusive end line; never clips or skips a line when splitting wrapped PDF text. */
internal fun lineEndForPage(lineBottoms: IntArray, start: Int, availableHeight: Int): Int {
    val offset = if (start == 0) 0 else lineBottoms[start - 1]
    var end = start
    while (end < lineBottoms.size && lineBottoms[end] - offset <= availableHeight) end++
    return end
}

/** Scale before subtracting so even opposite Double.MAX_VALUE values remain finite. */
internal class ChartScale(values: List<Double>) {
    val minimum: Double = minOf(0.0, values.minOrNull() ?: 0.0)
    val maximum: Double = maxOf(0.0, values.maxOrNull() ?: 0.0)
    private val magnitude = maxOf(kotlin.math.abs(minimum), kotlin.math.abs(maximum)).takeIf { it > 0.0 } ?: 1.0
    private val low = minimum / magnitude
    private val high = maximum / magnitude
    private val range = (high - low).takeIf { it > 0.0 } ?: 1.0

    init { require(values.all { it.isFinite() }) { "Chart values must be finite numbers." } }

    fun fraction(value: Double): Float = ((value / magnitude - low) / range).toFloat()
}
