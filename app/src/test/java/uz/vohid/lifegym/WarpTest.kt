package uz.vohid.lifegym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarpTest {
    private fun x(path: String) = path.removePrefix("M").substringBefore(" ").toFloat()

    @Test fun averageShapeKeepsPoints() {
        assertEquals("M60.00 120.00C43.00 90.00 98.50 147.00 80.00 260.00Z",
            warp("M60 120C43 90 98.5 147 80 260Z", BodyShape()))
    }

    @Test fun biggerChestIsWiderAndCentreStays() {
        val big = BodyShape(chest = 1.2f)
        assertTrue(x(warp("M65 110", big)) < 65f)
        assertEquals(100f, x(warp("M100 110", big)), 0.001f)
    }

    @Test fun calfChangesOnlyTheLowerLeg() {
        val big = BodyShape(calf = 1.2f)
        assertTrue(x(warp("M66 360", big)) < 66f)
        assertEquals(61f, x(warp("M61 260", big)), 0.001f)
    }

    @Test fun factorsAreLimitedAndMissingValuesAreNeutral() {
        assertEquals(BodyShape(), shapeOf({ null }, 170))
        assertEquals(1.3f, shapeOf({ 500.0 }, 170).biceps, 0.001f)
        assertEquals(0.8f, shapeOf({ 1.0 }, 170).waist, 0.001f)
    }
}
