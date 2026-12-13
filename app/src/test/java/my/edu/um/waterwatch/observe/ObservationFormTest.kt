package my.edu.um.waterwatch.observe

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell
import my.edu.um.waterwatch.sites.ObservationSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObservationFormTest {
    private val complete = ObservationForm(
        colour = WaterColour.Clear,
        clarity = WaterClarity.Cloudy,
        smell = WaterSmell.None,
        litter = LitterAmount.Some,
        oilFilm = Presence.Absent,
        algae = Presence.Present,
        deadFish = Presence.Absent,
    )

    @Test
    fun emptyForm_missesEveryChecklistCategory_inDisplayOrder() {
        val form = ObservationForm()

        assertEquals(ChecklistField.entries, form.missingFields)
        assertEquals(0, form.answeredCount)
        assertNull(form.toChecklistOrNull())
    }

    @Test
    fun partialForm_listsOnlyUnansweredCategories() {
        val form = ObservationForm(colour = WaterColour.Brown, litter = LitterAmount.ALot, deadFish = Presence.Present)

        assertEquals(
            listOf(ChecklistField.Clarity, ChecklistField.Smell, ChecklistField.OilFilm, ChecklistField.Algae),
            form.missingFields,
        )
        assertEquals(3, form.answeredCount)
        assertNull(form.toChecklistOrNull())
    }

    @Test
    fun eachSingleMissingCategory_blocksTheChecklist() {
        val blanked = listOf(
            complete.copy(colour = null),
            complete.copy(clarity = null),
            complete.copy(smell = null),
            complete.copy(litter = null),
            complete.copy(oilFilm = null),
            complete.copy(algae = null),
            complete.copy(deadFish = null),
        )

        blanked.forEachIndexed { index, form ->
            assertEquals(listOf(ChecklistField.entries[index]), form.missingFields)
            assertNull(form.toChecklistOrNull())
        }
    }

    @Test
    fun completeForm_withoutPhotoOrNote_isValid() {
        assertTrue(complete.missingFields.isEmpty())
        assertNull(complete.photoUri)
        assertNull(complete.normalizedNote)

        val checklist = complete.toChecklistOrNull()
        assertNotNull(checklist)
        checklist!!
        assertEquals(WaterColour.Clear, checklist.colour)
        assertEquals(WaterClarity.Cloudy, checklist.clarity)
        assertEquals(WaterSmell.None, checklist.smell)
        assertEquals(LitterAmount.Some, checklist.litter)
        assertEquals(Presence.Absent, checklist.oilFilm)
        assertEquals(Presence.Present, checklist.algae)
        assertEquals(Presence.Absent, checklist.deadFish)
    }

    @Test
    fun photoAndNote_doNotAffectValidation() {
        val withExtras = complete.copy(photoUri = "content://media/1", note = "  Foam near the outlet  ")

        assertTrue(withExtras.missingFields.isEmpty())
        assertEquals("Foam near the outlet", withExtras.normalizedNote)
        assertTrue(ObservationForm(note = "x", photoUri = "content://p").missingFields.size == 7)
    }

    @Test
    fun blankNote_isStoredAsNull() {
        assertNull(complete.copy(note = "   \n ").normalizedNote)
    }

    @Test
    fun siteOption_atExactlyOneHundredMetres_isOnSite_andJustBeyondIsOffSite() {
        val site = ObservationSite("s", "Demo", Coordinates(0.0, 0.0))

        assertFalse(SiteOption(site, distanceM = 100.0).isOffSite)
        assertTrue(SiteOption(site, distanceM = 100.01).isOffSite)
        assertFalse(SiteOption(site, distanceM = 0.0).isOffSite)
    }

    @Test
    fun rankSitesByDistance_ordersNearestFirst() {
        val origin = Coordinates(0.0, 0.0)
        val far = ObservationSite("far", "Far", Coordinates(0.01, 0.0))
        val near = ObservationSite("near", "Near", Coordinates(0.0005, 0.0))
        val mid = ObservationSite("mid", "Mid", Coordinates(0.003, 0.0))

        val ranked = rankSitesByDistance(origin, listOf(far, near, mid))

        assertEquals(listOf("near", "mid", "far"), ranked.map { it.site.id })
        assertTrue(ranked.zipWithNext().all { (a, b) -> a.distanceM <= b.distanceM })
    }

    @Test
    fun uiState_cannotSubmit_withoutALocatedSite_evenWhenChecklistIsComplete() {
        val state = ObservationUiState(form = complete, locationStatus = LocationStatus.PermissionDenied)

        assertFalse(state.hasLocatedSite)
        assertFalse(state.canSubmit)
    }
}
