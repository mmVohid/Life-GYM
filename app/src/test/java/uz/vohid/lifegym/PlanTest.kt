package uz.vohid.lifegym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanTest {
    private val data = Data(sets = listOf(SetLog("2026-12-29", "Jim (yotib)", 40.0, 10)))

    @Test fun shortPlanBecomesFullWeek() {
        val own = listOf(Day("Meniki", listOf("Turnik")))
        val week = own.toWeek()
        assertEquals(7, week.size)
        assertEquals("Meniki", week.first().name)
        assertTrue(week.last().exercises.isEmpty())
        assertEquals(week, week.toWeek())
    }

    @Test fun move() {
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").moved(1, 0))
        assertEquals(listOf("a", "b"), listOf("a", "b").moved(0, -1))
    }

    @Test fun renameKeepsHistoryAndMuscles() {
        val out = data.renameExercise("Jim (yotib)", "Shtanga jimi")
        assertEquals("Shtanga jimi", out.sets.single().exercise)
        assertTrue("Shtanga jimi" in out.plan.first().exercises)
        assertEquals(musclesOf("Jim (yotib)", emptyMap()), musclesOf("Shtanga jimi", out.muscles))
    }

    @Test fun renameTwiceStillKnowsMuscles() {
        val out = data.renameExercise("Jim (yotib)", "A").renameExercise("A", "B")
        assertEquals(musclesOf("Jim (yotib)", emptyMap()), musclesOf("B", out.muscles))
    }

    @Test fun cannotRenameToExistingName() {
        assertEquals(data, data.renameExercise("Jim (yotib)", "Turnik"))
    }

    @Test fun impossibleSizesAreRejected() {
        assertTrue(Metric.BICEPS.isWrong("600"))
        assertFalse(Metric.BICEPS.isWrong("38,5"))
        assertFalse(Metric.SON.isWrong(""))
    }
}
