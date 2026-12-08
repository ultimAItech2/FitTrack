package io.github.ultimaitech2.fittrack.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of src/lib/weeks.test.ts. JS months are 0-based; epochDay takes 1-based months. */
class WeeksTest {
    @Test
    fun `uses ISO weeks, Monday to Sunday`() {
        assertEquals("2026-W48", weekKeyOfDay(epochDay(2026, 11, 29))) // Sunday
        assertEquals("2026-W49", weekKeyOfDay(epochDay(2026, 11, 30))) // Monday
        assertEquals("2026-W48", weekKeyOfDay(epochDay(2026, 11, 23))) // Monday
    }

    @Test
    fun `handles year boundaries`() {
        assertEquals("2026-W53", weekKeyOfDay(epochDay(2027, 1, 1))) // Friday in week 53 of 2026
        assertEquals("2025-W01", weekKeyOfDay(epochDay(2024, 12, 30)))
        assertEquals("2020-W53", weekKeyOfDay(epochDay(2021, 1, 3)))
    }

    @Test
    fun `finds the Monday of a week`() {
        assertEquals("2026-11-23", dateKeyFromIndex(weekStartDay("2026-W48")))
        assertEquals("2024-12-30", dateKeyFromIndex(weekStartDay("2025-W01")))
    }

    @Test
    fun `steps across years in both directions`() {
        assertEquals("2027-W01", addWeeks("2026-W53", 1))
        assertEquals("2026-W53", addWeeks("2027-W01", -1))
        assertEquals("2025-W52", addWeeks("2026-W48", -48))
    }

    @Test
    fun `round-trips through the running index`() {
        for (key in listOf("2020-W53", "2024-W01", "2026-W48", "2026-W53", "2027-W01")) {
            assertEquals(key, weekKeyFromIndex(weekIndex(key)))
        }
        assertEquals(6, weekIndex("2027-W01") - weekIndex("2026-W48"))
    }

    @Test
    fun `validates keys`() {
        assertTrue(isWeekKey("2026-W48"))
        assertTrue(isWeekKey("2026-W53"))
        assertFalse(isWeekKey("2025-W53")) // 2025 has 52 weeks
        assertFalse(isWeekKey("2026-W00"))
        assertFalse(isWeekKey("2026-48"))
        // isWeekKey(48) has no Kotlin equivalent (the parameter is a String); null is the closest non-key input.
        assertFalse(isWeekKey(null))
    }

    @Test
    fun `formats ranges and relative labels`() {
        assertEquals("23–29 Nov", weekRange("2026-W48"))
        assertEquals("30 Nov – 6 Dec", weekRange("2026-W49"))
        assertEquals("This week", relativeWeek("2026-W48", "2026-W48"))
        assertEquals("Last week", relativeWeek("2026-W47", "2026-W48"))
        assertEquals("3 weeks ago", relativeWeek("2026-W45", "2026-W48"))
    }
}
