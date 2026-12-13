package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.wildlife.model.WildlifeSpeciesCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WildlifeSightingFormTest {
    @Test
    fun parseCount_acceptsPositiveWholeNumbersInRange() {
        assertEquals(1, WildlifeSightingForm.parseCount("1"))
        assertEquals(42, WildlifeSightingForm.parseCount("42"))
        assertEquals(WildlifeSightingForm.MAX_COUNT, WildlifeSightingForm.parseCount("9999"))
        assertEquals(7, WildlifeSightingForm.parseCount("07"))
    }

    @Test
    fun parseCount_rejectsZeroNegativeDecimalEmptyAndOversized() {
        listOf("", "0", "00", "-1", "1.5", "1,000", " 3", "3 ", "abc", "10000", "99999", "٣").forEach {
            assertNull("\"$it\" should be invalid", WildlifeSightingForm.parseCount(it))
        }
    }

    @Test
    fun sanitizeCountInput_keepsOnlyDigits_andLimitsLength() {
        assertEquals("12", WildlifeSightingForm.sanitizeCountInput("-1.2"))
        assertEquals("1234", WildlifeSightingForm.sanitizeCountInput("123456"))
        assertEquals("", WildlifeSightingForm.sanitizeCountInput("abc"))
    }

    @Test
    fun defaultForm_countIsOne_speciesIsMissing() {
        val form = WildlifeSightingForm()
        assertEquals(1, form.count)
        assertEquals(listOf(WildlifeField.Species), form.missingFields)
        assertFalse(form.isComplete)
    }

    @Test
    fun unknownSpeciesId_isTreatedAsMissing() {
        val form = WildlifeSightingForm(speciesId = "not-a-species")
        assertNull(form.species)
        assertTrue(WildlifeField.Species in form.missingFields)
    }

    @Test
    fun completeForm_hasNoMissingFields() {
        val form = WildlifeSightingForm(speciesId = WildlifeSpeciesCatalog.species.first().id, countText = "5")
        assertTrue(form.isComplete)
    }

    @Test
    fun catalog_isMarkedDemo_andIdsAreUnique() {
        assertTrue(WildlifeSpeciesCatalog.IS_DEMO)
        val ids = WildlifeSpeciesCatalog.species.map { it.id }
        assertTrue(ids.isNotEmpty())
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it.startsWith("demo_") })
    }
}
