package my.edu.um.waterwatch.incident

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.IncidentAssignee
import my.edu.um.waterwatch.core.model.IncidentStatus
import my.edu.um.waterwatch.core.model.IncidentType
import my.edu.um.waterwatch.core.model.firestore.IncidentCodec
import my.edu.um.waterwatch.sites.ObservationSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.PI

class IncidentFormTest {
    private val time = Instant.parse("2026-01-01T10:00:00Z")
    private val form = IncidentForm(
        type = IncidentType.DISCHARGE,
        position = Coordinates(3.12, 101.64),
        description = "  Smoke near drain  ",
    )
    private val report = form.report("reporter", time)
    private val team = IncidentAssignee.JPPHB

    @Test
    fun nearestSiteWithinRangeSurvivesCodec() {
        val farther = ObservationSite("farther", "Lake", Coordinates(3.1207, 101.64))
        val closer = ObservationSite("closer", "Stream", Coordinates(3.1202, 101.64))
        val linked = form.report("reporter", time, listOf(farther, closer))
        assertEquals(closer.id, linked.siteId)
        val stored = IncidentCodec.decode(linked.id, IncidentCodec.encode(linked, java.util.Date.from(time)))
        assertEquals(closer.id, stored.siteId)
    }

    @Test
    fun siteAtExactlyOneHundredMetresIsIncludedButOneCentimetreFartherIsNot() {
        val origin = form.copy(position = Coordinates(0.0, 0.0))
        fun siteNorth(metres: Double): ObservationSite {
            val latitude = metres / 6_371_000.0 * (180.0 / PI)
            return ObservationSite("north", "Lake", Coordinates(latitude, 0.0))
        }

        assertEquals("north", origin.report("reporter", time, listOf(siteNorth(100.0))).siteId)
        assertNull(origin.report("reporter", time, listOf(siteNorth(100.01))).siteId)
    }

    @Test
    fun aReportWithoutAvailableSitesKeepsItsCoordinatesAndNoSiteId() {
        val unlinked = form.report("reporter", time, emptyList())
        assertEquals(form.position, unlinked.position)
        assertNull(unlinked.siteId)
    }

    @Test
    fun validatesEvidenceAndCoordinatesWithoutRequiringAnUnsafePhoto() {
        assertTrue(form.ready)
        assertFalse(form.copy(type = null).ready)
        assertFalse(form.copy(position = null).ready)
        assertFalse(form.copy(position = Coordinates(Double.NaN, 0.0)).ready)
        assertFalse(form.copy(position = Coordinates(0.0, 180.1)).ready)
        assertFalse(form.copy(description = "  ").ready)
        assertTrue(form.copy(description = "x".repeat(2_000)).ready)
        assertFalse(form.copy(description = "x".repeat(2_001)).ready)
    }

    @Test
    fun stableDocumentIdAndSingleNewHistoryEntrySurviveCodec() {
        val withPhoto = form.copy(photoUri = "content://local/image").report("reporter", time)
        assertEquals(report.id, withPhoto.id)
        val stored = IncidentCodec.decode(report.id, IncidentCodec.encode(withPhoto, java.util.Date.from(time)))
        assertEquals("Smoke near drain", stored.description)
        assertEquals(IncidentStatus.NEW, stored.status)
        assertEquals(IncidentStatus.NEW, stored.history.single().status)
        assertEquals("reporter", stored.history.single().byUid)
        assertEquals(time, stored.history.single().at)
        assertNull(stored.assignedTo)
        assertNull(stored.statusUpdatedAt)
        assertNull(stored.photoUrl)
    }

    @Test
    fun diskCacheNeverExposesAnotherReportEvenWithAnAdminClaim() {
        assertTrue(report.visibleTo("reporter", admin = false, cached = true))
        assertFalse(report.visibleTo("other", admin = false, cached = false))
        assertFalse(report.visibleTo("other", admin = true, cached = true))
        assertTrue(report.visibleTo("other", admin = true, cached = false))
    }

    @Test
    fun onlyAnAdminCanAdvanceAndCannotSkipReassignOrReopen() {
        for (role in listOf(null, "member", "steward", "ADMIN")) {
            assertThrows(IllegalArgumentException::class.java) { report.nextEntry("user", role, team, time) }
        }
        for (assignee in IncidentAssignee.entries) {
            var current = report
            for (expected in listOf(IncidentStatus.ASSIGNED, IncidentStatus.IN_PROGRESS, IncidentStatus.RESOLVED)) {
                val entry = current.nextEntry("admin1", "admin", assignee, time)
                assertEquals(expected, entry.status)
                assertEquals("admin1", entry.byUid)
                assertEquals(assignee, entry.assignedTo)
                current = current.copy(status = entry.status, assignedTo = entry.assignedTo)
            }
            assertThrows(IllegalStateException::class.java) { current.nextEntry("admin1", "admin", assignee, time) }
        }
        val assigned = report.copy(status = IncidentStatus.ASSIGNED, assignedTo = team)
        assertThrows(IllegalArgumentException::class.java) {
            assigned.nextEntry("admin1", "admin", IncidentAssignee.WATER_WARRIORS, time)
        }
    }
}
