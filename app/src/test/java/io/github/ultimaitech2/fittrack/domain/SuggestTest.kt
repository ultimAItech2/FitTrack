package io.github.ultimaitech2.fittrack.domain

import io.github.ultimaitech2.fittrack.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Port of src/lib/suggest.test.ts. */
class SuggestTest {
    private fun sets(vararg pairs: Pair<Double, Double>) = pairs.map { (weight, reps) -> CompleteSet(weight, reps) }

    private val kg = WeightUnit.KG
    private val lb = WeightUnit.LB

    // parseTarget

    @Test
    fun `reads single numbers and ranges`() {
        assertEquals(RepTarget(8, 8), parseTarget("8"))
        assertEquals(RepTarget(8, 12), parseTarget("8-12"))
        assertEquals(RepTarget(8, 12), parseTarget(" 8 – 12 reps "))
        assertEquals(RepTarget(6, 8), parseTarget("6 to 8"))
        assertEquals(RepTarget(8, 12), parseTarget("12-8"))
    }

    @Test
    fun `gives up on anything else`() {
        assertNull(parseTarget(""))
        assertNull(parseTarget("AMRAP"))
        assertNull(parseTarget("30s"))
        assertNull(parseTarget("0"))
    }

    // nextWeight

    @Test
    fun `adds the smallest usual jump for the unit`() {
        assertEquals(62.5, nextWeight(60.0, kg), 0.0)
        assertEquals(9.0, nextWeight(8.0, kg), 0.0)
        assertEquals(fromDisplay(140.0, lb), nextWeight(fromDisplay(135.0, lb), lb), 1e-6)
        assertEquals(fromDisplay(17.5, lb), nextWeight(fromDisplay(15.0, lb), lb), 1e-6)
    }

    // nextStep

    @Test
    fun `says nothing without a target or without earlier sets`() {
        assertNull(nextStep(3, "", sets(60.0 to 12.0), kg))
        assertNull(nextStep(3, "AMRAP", sets(60.0 to 12.0), kg))
        assertNull(nextStep(3, "8-12", emptyList(), kg))
    }

    @Test
    fun `suggests more weight once every set is at the top of the range`() {
        val step = nextStep(3, "8-12", sets(60.0 to 12.0, 60.0 to 12.0, 60.0 to 13.0), kg)
        assertEquals(NextStep(StepKind.RAISE, "All 3 sets reached 12 reps. Add weight: try 62.5 kg.", 62.5), step)
    }

    @Test
    fun `suggests the weight in pounds when that is the unit`() {
        val step = nextStep(1, "5", sets(fromDisplay(225.0, lb) to 5.0), lb)
        assertEquals("Your set reached 5 reps. Add weight: try 230 lb.", step?.text)
        assertEquals(fromDisplay(230.0, lb), step?.weight!!, 1e-6)
    }

    @Test
    fun `holds the weight while reps are inside the range`() {
        val step = nextStep(3, "8-12", sets(60.0 to 12.0, 60.0 to 10.0, 60.0 to 9.0), kg)
        assertEquals(
            NextStep(StepKind.HOLD, "Stay at 60 kg and add a rep where you can. Add weight once every set reaches 12."),
            step,
        )
    }

    @Test
    fun `asks for the bottom of the range first`() {
        val step = nextStep(3, "8-12", sets(60.0 to 9.0, 60.0 to 7.0, 60.0 to 6.0), kg)
        assertEquals(NextStep(StepKind.HOLD, "Stay at 60 kg until every set reaches 8 reps."), step)
    }

    @Test
    fun `wants all planned sets before raising`() {
        val step = nextStep(3, "8-12", sets(60.0 to 12.0, 60.0 to 12.0), kg)
        assertEquals(NextStep(StepKind.HOLD, "Do all 3 sets with 12 reps before making it harder."), step)
    }

    @Test
    fun `names no weight when the sets used different ones`() {
        val top = nextStep(3, "8", sets(50.0 to 8.0, 60.0 to 8.0, 70.0 to 8.0), kg)
        assertEquals(NextStep(StepKind.RAISE, "All 3 sets reached 8 reps. Add a little weight to each set."), top)
        val low = nextStep(3, "8", sets(50.0 to 8.0, 60.0 to 8.0, 70.0 to 5.0), kg)
        assertEquals(NextStep(StepKind.HOLD, "Keep these weights until every set reaches 8 reps."), low)
    }

    @Test
    fun `handles sets without weight`() {
        val top = nextStep(2, "10-15", sets(0.0 to 15.0, 0.0 to 15.0), kg)
        assertEquals(NextStep(StepKind.RAISE, "Both sets reached 15 reps. Add weight or pick a harder variation."), top)
        val mid = nextStep(2, "10-15", sets(0.0 to 14.0, 0.0 to 11.0), kg)
        assertEquals(NextStep(StepKind.HOLD, "Add a rep where you can. Make it harder once every set reaches 15."), mid)
        val low = nextStep(2, "10-15", sets(0.0 to 9.0, 0.0 to 7.0), kg)
        assertEquals(NextStep(StepKind.HOLD, "Keep going until every set reaches 10 reps."), low)
    }
}
