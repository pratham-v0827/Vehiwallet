package com.pratha.vehiwallet.core.export

import org.junit.Assert.*
import org.junit.Test

class ExportLayoutTest {
    @Test fun wrappedNotesSpanManyPagesWithoutLosingOrDuplicatingLines() {
        val heights = List(400) { if (it % 5 == 0) 18 else 14 }
        var bottom = 0
        val bottoms = heights.map { bottom += it; bottom }.toIntArray()
        var start = 0
        var pages = 0
        val seen = mutableListOf<Int>()
        while (start < bottoms.size) {
            val available = if (pages == 0) 43 else 722
            val end = lineEndForPage(bottoms, start, available)
            assertTrue(end > start)
            assertTrue(heights.subList(start, end).sum() <= available)
            seen.addAll(start until end)
            start = end
            pages++
        }
        assertTrue(pages > 5)
        assertEquals((0 until 400).toList(), seen)
    }

    @Test fun pageBoundariesFitWholeLinesOnly() {
        assertEquals(0, lineEndForPage(intArrayOf(15, 30, 45), 0, 14))
        assertEquals(2, lineEndForPage(intArrayOf(15, 30, 45), 0, 30))
        assertEquals(3, lineEndForPage(intArrayOf(15, 30, 45), 2, 15))
        assertEquals(0, lineEndForPage(intArrayOf(), 0, 700))
    }

    @Test fun chartScaleHandlesMixedSignsAndExtremelyLargeFiniteValues() {
        val mixed = ChartScale(listOf(-10.0, 0.0, 30.0))
        assertEquals(0f, mixed.fraction(-10.0), 0f)
        assertEquals(0.25f, mixed.fraction(0.0), 0f)
        assertEquals(1f, mixed.fraction(30.0), 0f)
        val extreme = ChartScale(listOf(-Double.MAX_VALUE, Double.MAX_VALUE))
        assertEquals(0.5f, extreme.fraction(0.0), 0f)
        assertEquals(1f, extreme.fraction(Double.MAX_VALUE), 0f)
    }

    @Test fun chartScaleHandlesEmptyAllZeroSingleAndNegativeOnlySeries() {
        for (values in listOf(emptyList(), listOf(0.0), listOf(0.0, 0.0))) {
            assertEquals(0f, ChartScale(values).fraction(0.0), 0f)
        }
        assertEquals(1f, ChartScale(listOf(2.0)).fraction(2.0), 0f)
        assertEquals(1f, ChartScale(listOf(-2.0)).fraction(0.0), 0f)
        assertEquals(0f, ChartScale(listOf(-2.0)).fraction(-2.0), 0f)
        assertEquals(1f, ChartScale(listOf(Double.MIN_VALUE)).fraction(Double.MIN_VALUE), 0f)
    }

    @Test fun chartRejectsNonFiniteData() {
        for (value in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { ChartScale(listOf(value)) }
        }
    }
}
