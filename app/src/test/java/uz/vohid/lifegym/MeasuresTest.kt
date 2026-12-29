package uz.vohid.lifegym

import org.junit.Assert.assertEquals
import org.junit.Test

class MeasuresTest {
    private val list = listOf(
        Measure("2026-12-01", 64.0, 98.0, 0.0, 0.0, 0.0),
        Measure("2026-12-15", 63.0, 0.0, 0.0, 0.0, 0.0),
    )

    @Test fun latestSkipsEmptyValues() {
        assertEquals(63.0, latest(list, Metric.VAZN)!!, 0.0)
        assertEquals(98.0, latest(list, Metric.KOKRAK)!!, 0.0)
    }

    @Test fun recordChangesOnlyGivenMetric() {
        val out = record(list, "2026-12-01", mapOf(Metric.BEL to 80.0))
        val day = out.first { it.date == "2026-12-01" }
        assertEquals(64.0, day.weight, 0.0)
        assertEquals(80.0, day.waist, 0.0)
    }

    @Test fun deletingLastValueRemovesEntry() {
        assertEquals(1, record(list, "2026-12-15", mapOf(Metric.VAZN to 0.0)).size)
        assertEquals(2, record(list, "2026-12-01", mapOf(Metric.VAZN to 0.0)).size)
    }
}
