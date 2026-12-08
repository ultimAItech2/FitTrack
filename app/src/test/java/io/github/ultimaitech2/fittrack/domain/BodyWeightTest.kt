package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.BodyWeightEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of src/lib/bodyweight.test.ts. */
class BodyWeightTest {
    // calendar days

    @Test
    fun `accepts real dates only`() {
        assertTrue(isDateKey("2026-11-30"))
        assertTrue(isDateKey("2024-02-29"))
        assertFalse(isDateKey("2026-02-29"))
        assertFalse(isDateKey("2026-13-01"))
        assertFalse(isDateKey("2026-1-1"))
        // isDateKey(20261130) has no Kotlin equivalent (the parameter is a String); null is the closest non-key input.
        assertFalse(isDateKey(null))
    }

    @Test
    fun `counts days and converts back`() {
        assertEquals(1L, dayIndex("2026-12-01") - dayIndex("2026-11-30"))
        assertEquals(365L, dayIndex("2027-01-01") - dayIndex("2026-01-01"))
        assertEquals("2026-03-29", dateKeyFromIndex(dayIndex("2026-03-29")))
        // new Date(2026, 10, 30, 23, 59): only the calendar day matters.
        assertEquals("2026-11-30", dateKeyOfDay(epochDay(2026, 11, 30)))
    }

    @Test
    fun `knows the training week of a day`() {
        assertEquals("2026-W49", weekKeyOfDate("2026-11-30"))
        assertEquals("2026-W48", weekKeyOfDate("2026-11-29"))
    }

    @Test
    fun `formats days`() {
        assertEquals("30 Nov 2026", longDay("2026-11-30"))
        assertEquals("Today", relativeDay("2026-11-30", "2026-11-30"))
        assertEquals("Yesterday", relativeDay("2026-11-29", "2026-11-30"))
        assertEquals("20 Nov 2026", relativeDay("2026-11-20", "2026-11-30"))
    }

    // body weight per week

    private val entries = listOf(
        BodyWeightEntry("2026-11-18", 81.0), // Wednesday of W47
        BodyWeightEntry("2026-11-29", 80.0), // Sunday of W48
        BodyWeightEntry("2026-11-30", 79.5), // Monday of W49
    )
    private val at = bodyWeightByWeek(entries)

    @Test
    fun `uses the latest entry up to the end of the week`() {
        assertEquals(81.0, at("2026-W47"), 0.0)
        assertEquals(80.0, at("2026-W48"), 0.0)
        assertEquals(79.5, at("2026-W49"), 0.0)
        assertEquals(79.5, at("2027-W05"), 0.0)
    }

    @Test
    fun `uses the first entry for weeks before it`() {
        assertEquals(81.0, at("2026-W40"), 0.0)
    }

    @Test
    fun `is zero when nothing is logged`() {
        assertEquals(0.0, bodyWeightByWeek(emptyList())("2026-W48"), 0.0)
    }

    // body weight change

    @Test
    fun `needs two entries`() {
        assertNull(bodyWeightChange(emptyList()))
        assertNull(bodyWeightChange(listOf(BodyWeightEntry("2026-11-30", 80.0))))
    }

    @Test
    fun `compares with the entry at least four weeks back`() {
        val change = bodyWeightChange(
            listOf(
                BodyWeightEntry("2026-10-01", 84.0),
                BodyWeightEntry("2026-10-30", 83.0),
                BodyWeightEntry("2026-11-20", 82.0),
                BodyWeightEntry("2026-11-30", 81.5),
            ),
        )!!
        assertEquals("2026-10-30", change.base.date)
        assertEquals(-1.5, change.deltaKg, 1e-6)
        assertEquals(31, change.days)
    }

    @Test
    fun `falls back to the first entry for short histories`() {
        val change = bodyWeightChange(
            listOf(
                BodyWeightEntry("2026-11-25", 80.0),
                BodyWeightEntry("2026-11-30", 80.6),
            ),
        )!!
        assertEquals("2026-11-25", change.base.date)
        assertEquals(0.6, change.deltaKg, 1e-6)
    }
}
