package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.SchemaFixtures
import my.edu.um.waterwatch.core.model.ServerTimestampSentinel
import my.edu.um.waterwatch.core.model.storedByServerAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** How decoding treats documents written by other clients, pending writes and bad data. */
class DocumentDecodingTest {
    private val observation = SchemaFixtures.observation
    private val stored = ObservationCodec
        .encode(observation, ServerTimestampSentinel)
        .storedByServerAt(SchemaFixtures.serverTime)

    private fun decodeWith(vararg changes: Pair<String, Any?>) =
        ObservationCodec.decode(observation.id, stored + changes)

    @Test
    fun pendingServerTimestamp_readsAsNull() {
        assertNull(decodeWith(ObservationFields.CREATED_AT to null).createdAt)
    }

    @Test
    fun integersFromTheSeedScript_readAsDoubles() {
        val decoded = decodeWith(
            ObservationFields.LAT to 3L,
            ObservationFields.LNG to 101L,
            ObservationFields.DISTANCE_FROM_SITE_M to 0L,
        )
        assertEquals(Coordinates(3.0, 101.0), decoded.position)
        assertEquals(0.0, decoded.distanceFromSiteM, 0.0)
    }

    @Test
    fun wholeDoubles_readAsInts_butFractionsAreRejected() {
        val sighting = SightingCodec
            .encode(SchemaFixtures.sighting, ServerTimestampSentinel)
            .storedByServerAt(SchemaFixtures.serverTime)
        assertEquals(3, SightingCodec.decode("s", sighting + (SightingFields.COUNT to 3.0)).count)
        assertThrows(SchemaViolation::class.java) {
            SightingCodec.decode("s", sighting + (SightingFields.COUNT to 2.5))
        }
    }

    @Test
    fun missingBooleans_readAsFalse() {
        val decoded = ObservationCodec.decode(
            observation.id,
            stored - listOf(ObservationFields.FILM, ObservationFields.FLAGGED, ObservationFields.DEMO),
        )
        assertFalse(decoded.film)
        assertFalse(decoded.flagged)
        assertFalse(decoded.demo)
    }

    @Test
    fun unknownEnumValue_isAViolationThatNamesTheDocumentAndValue() {
        val error = assertThrows(SchemaViolation::class.java) {
            decodeWith(ObservationFields.LITTER to "loads")
        }
        assertTrue(error.message!!.contains("observations/obs-0001"))
        assertTrue(error.message!!.contains("\"loads\""))
    }

    @Test
    fun decodeOrNull_skipsABadDocumentInsteadOfThrowing() {
        assertNull(ObservationCodec.decodeOrNull(observation.id, stored + (ObservationFields.LITTER to "loads")))
        assertEquals(observation.id, ObservationCodec.decodeOrNull(observation.id, stored)?.id)
    }

    @Test
    fun missingRequiredField_isAViolation() {
        assertThrows(SchemaViolation::class.java) {
            ObservationCodec.decode(observation.id, stored - ObservationFields.SITE_ID)
        }
    }

    @Test
    fun wrongType_isAViolation() {
        assertThrows(SchemaViolation::class.java) { decodeWith(ObservationFields.SITE_ID to 42L) }
        assertThrows(SchemaViolation::class.java) { decodeWith(ObservationFields.FILM to "yes") }
    }

    @Test
    fun latitudeWithoutLongitude_isAViolation() {
        val error = assertThrows(SchemaViolation::class.java) {
            decodeWith(ObservationFields.LNG to null)
        }
        assertTrue(error.message!!.contains("lat and lng must be stored together"))
    }

    /**
     * A raw com.google.firebase.Timestamp must be converted before decoding. It fails
     * loudly, and decodeOrNull does not hide it, so the mistake shows up in development
     * instead of every createdAt silently reading as null.
     */
    @Test
    fun unconvertedTimeType_failsLoudlyEvenInDecodeOrNull() {
        class FakeFirebaseTimestamp

        val unconverted = stored + (ObservationFields.DEVICE_TIME to FakeFirebaseTimestamp())
        assertThrows(IllegalStateException::class.java) {
            ObservationCodec.decodeOrNull(observation.id, unconverted)
        }
    }

    @Test
    fun site_missingActive_readsAsActive() {
        val site = SiteCodec.encodeEditableFields(SchemaFixtures.site) - SiteFields.ACTIVE
        assertTrue(SiteCodec.decode("tv-boathouse", site).active)
    }

    @Test
    fun registration_whoseUidDoesNotMatchItsDocumentId_isAViolation() {
        val registration = RegistrationCodec.encode(SchemaFixtures.registration, ServerTimestampSentinel)
            .storedByServerAt(SchemaFixtures.serverTime)
        assertThrows(SchemaViolation::class.java) {
            RegistrationCodec.decode("someone-else", registration)
        }
    }

    @Test
    fun incidentHistoryEntryWithUnknownStatus_isAViolation() {
        val incident = IncidentCodec.encode(SchemaFixtures.incident, ServerTimestampSentinel)
            .storedByServerAt(SchemaFixtures.serverTime)
        val badHistory = listOf(mapOf("status" to "reopened", "byUid" to "uid-admin", "at" to null))
        val error = assertThrows(SchemaViolation::class.java) {
            IncidentCodec.decode("inc-0001", incident + (IncidentFields.HISTORY to badHistory))
        }
        assertTrue(error.message!!.contains("history[0]"))
    }
}
