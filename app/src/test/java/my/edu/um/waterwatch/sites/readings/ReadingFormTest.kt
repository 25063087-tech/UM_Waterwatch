package my.edu.um.waterwatch.sites.readings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ReadingFormTest {
    @Test
    fun acceptsEndpointsAndACommaDecimalWithoutInventingMissingValues() {
        val form = ReadingForm(
            mapOf(ReadingField.PH to "14", ReadingField.TEMPERATURE to "15,5"),
            method = "  Field kit  ",
        )
        val reading = checkNotNull(convert(form))
        assertEquals(14.0, checkNotNull(reading.ph), 0.0)
        assertEquals(15.5, checkNotNull(reading.tempC), 0.0)
        assertNull(reading.turbidityNtu)
        assertNull(reading.doMgL)
        assertEquals("Field kit", reading.method)
        assertFalse(reading.demo)
    }

    @Test
    fun verifiesAllRangesAndRejectsNonDecimalInput() {
        ReadingField.entries.forEach { field ->
            val valid = ReadingForm(mapOf(field to field.range.start.toInt().toString()), "Meter")
            assertFalse(valid.invalid(field))
            val invalid = ReadingForm(mapOf(field to (field.range.endInclusive + 1).toString()), "Meter")
            assertTrue(invalid.invalid(field))
            assertNull(convert(invalid))
        }
        listOf("NaN", "Infinity", "1e1", "1,0.2", "-1").forEach { value ->
            assertNull(convert(ReadingForm(mapOf(ReadingField.PH to value), "Meter")))
        }
    }

    @Test
    fun requiresOneResultAndANonBlankMethodWithinTheRulesLimit() {
        assertNull(convert(ReadingForm(method = "Meter")))
        assertNull(convert(ReadingForm(mapOf(ReadingField.PH to "7"), " ")))
        assertNull(convert(ReadingForm(mapOf(ReadingField.PH to "7"), "x".repeat(101))))
    }

    @Test
    fun roleChecksMatchTrackSixRules() {
        assertTrue(canRecordReadings("steward"))
        assertTrue(canRecordReadings("admin"))
        assertFalse(canRecordReadings("member"))
        assertFalse(canRecordReadings(null))
        assertFalse(canRecordReadings("STEWARD"))
    }

    private fun convert(form: ReadingForm) = form.toReading("id", "site", "user", Instant.EPOCH)
}
