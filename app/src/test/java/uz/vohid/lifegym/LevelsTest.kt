package uz.vohid.lifegym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LevelsTest {
    private val start = LocalDate.of(2026, 1, 1)
    private fun sets(n: Int, date: LocalDate = start) = List(n) { SetLog(date.toString(), "Kabel kross", 20.0, 10) }
    private fun chest(list: List<SetLog>, day: Long) = progress(list, emptyMap(), start.plusDays(day)).getValue(Muscle.KOKRAK)

    @Test fun thresholds() {
        assertEquals(0, levelFor(4.0))
        assertEquals(1, levelFor(5.0))
        assertEquals(40, levelFor(5000.0))
        assertEquals(1253, setsFor(40))
    }

    @Test fun levelDropsEveryThreeWeeks() {
        val list = sets(setsFor(5))
        assertEquals(5, chest(list, 20).level)
        assertEquals(4, chest(list, 21).level)
        assertEquals(3, chest(list, 42).level)
        assertEquals(0, chest(list, 400).level)
    }

    @Test fun warnsBeforeDrop() {
        val list = sets(setsFor(5))
        assertNull(chest(list, 17).dropsIn)
        assertEquals(3L, chest(list, 18).dropsIn)
    }

    @Test fun trainingAfterBreakContinuesFromLowerLevel() {
        val list = sets(setsFor(5)) + sets(1, start.plusDays(21))
        assertEquals(4, chest(list, 21).level)
        assertEquals(setsFor(4) + 1.0, chest(list, 21).points, 0.001)
    }

    @Test fun customMuscleAndUnknownExercise() {
        assertEquals(mapOf(Muscle.BEL to 1.0), musclesOf("Stanovoy", mapOf("Stanovoy" to "BEL")))
        assertEquals(emptyMap<Muscle, Double>(), musclesOf("Stanovoy", emptyMap()))
    }

    @Test fun everyMuscleBelongsToOneGroup() {
        assertEquals(Muscle.entries.toSet(), Size.entries.flatMap { musclesBySize(it) }.toSet())
        assertEquals(Muscle.entries.size, Size.entries.sumOf { musclesBySize(it).size })
    }

    @Test fun overallIsAverageOfAllMuscles() {
        assertEquals(1, overallLevel(emptyMap()))
        assertEquals(1, overallLevel(mapOf(Muscle.KOKRAK to 20)))
        assertEquals(3, overallLevel(Muscle.entries.associateWith { 3 }))
    }
}
