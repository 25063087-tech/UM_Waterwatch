package my.edu.um.waterwatch.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Range checks behind TC-24: an out-of-range steward reading is refused. */
class StewardReadingRangesTest {
    private val blank = SchemaFixtures.reading.copy(ph = null, tempC = null, turbidityNtu = null, doMgL = null)

    @Test
    fun boundsAreInclusive() {
        assertTrue(blank.copy(ph = 0.0, tempC = 15.0, turbidityNtu = 0.0, doMgL = 0.0).isWithinRanges())
        assertTrue(blank.copy(ph = 14.0, tempC = 40.0, turbidityNtu = 1000.0, doMgL = 20.0).isWithinRanges())
    }

    @Test
    fun anyValueOutsideItsRange_isRefused() {
        assertFalse(blank.copy(ph = 14.1).isWithinRanges())
        assertFalse(blank.copy(tempC = 14.9).isWithinRanges())
        assertFalse(blank.copy(turbidityNtu = -1.0).isWithinRanges())
        assertFalse(blank.copy(doMgL = 20.5).isWithinRanges())
    }

    @Test
    fun parametersThatWereNotMeasured_areIgnored() {
        assertTrue(blank.isWithinRanges())
        assertTrue(blank.copy(ph = 7.0).isWithinRanges())
    }
}
