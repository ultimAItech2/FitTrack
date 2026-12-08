package io.github.ultimaitech2.fittrack.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of src/components/chart.test.ts. */
class ChartMathTest {
    @Test
    fun `picks round steps that cover the range`() {
        assertEquals(listOf(0.0, 5000.0, 10000.0), niceTicks(0.0, 9300.0, 3))
        assertEquals(listOf(0.0, 5000.0, 10000.0, 15000.0), niceTicks(0.0, 12400.0, 3))
        assertEquals(listOf(95.0, 100.0, 105.0, 110.0), niceTicks(96.0, 107.0, 3))
        assertEquals(listOf(8.0, 10.0, 12.0), niceTicks(8.0, 12.0, 3))
    }

    @Test
    fun `copes with a flat or empty range`() {
        assertEquals(listOf(95.0, 100.0, 105.0), niceTicks(100.0, 100.0, 3))
        val flat = niceTicks(0.0, 0.0, 3)
        assertTrue(flat.first() < 0)
        assertTrue(flat.last() > 0)
    }
}
