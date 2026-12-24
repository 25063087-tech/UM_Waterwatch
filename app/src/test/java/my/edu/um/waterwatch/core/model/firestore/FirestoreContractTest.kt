package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.EventCheckInSecret
import my.edu.um.waterwatch.core.model.SchemaFixtures
import my.edu.um.waterwatch.core.model.ServerTimestampSentinel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.util.Date

/**
 * Pins every stored key to docs/firestore-schema.md. The Cloud Functions, security
 * rules and seed script use these exact strings, so a failure here means the change
 * needs a schema version bump and their agreement, not just an updated test.
 */
class FirestoreContractTest {
    private val server = ServerTimestampSentinel

    @Test
    fun collections() {
        assertEquals(
            listOf(
                "users", "waterBodies", "sites", "observations", "sightings", "incidents",
                "stewardReadings", "events", "registrations", "private", "checkin", "observationFlags",
            ),
            with(FirestoreCollections) {
                listOf(
                    USERS, WATER_BODIES, SITES, OBSERVATIONS, SIGHTINGS, INCIDENTS,
                    STEWARD_READINGS, EVENTS, REGISTRATIONS, EVENT_PRIVATE, CHECK_IN_DOC, OBSERVATION_FLAGS,
                )
            },
        )
    }

    @Test
    fun users() {
        assertEquals(
            setOf("name", "email", "age", "bio", "role", "language", "fcmToken", "createdAt", "demo"),
            UserCodec.encode(SchemaFixtures.user, server).keys,
        )
    }

    /** The Me tab edits only these; the rules refuse changes to email, role, createdAt or demo. */
    @Test
    fun users_profileEdit() {
        assertEquals(setOf("name", "age", "bio"), UserCodec.encodeProfileEdit("Amira", 22, null).keys)
    }

    /** Unset age and bio are stored as explicit null, as the rules require every key. */
    @Test
    fun users_unsetAgeAndBioAreExplicitNull() {
        val stored = UserCodec.encode(SchemaFixtures.user.copy(age = null, bio = null), server)
        assertEquals(true, stored.containsKey("age") && stored["age"] == null)
        assertEquals(true, stored.containsKey("bio") && stored["bio"] == null)
    }

    @Test
    fun waterBodies() {
        val stored = WaterBodyCodec.encode(SchemaFixtures.waterBody)
        assertEquals(setOf("name", "type", "outline", "demo"), stored.keys)
        val firstPoint = (stored.getValue("outline") as List<*>).first() as Map<*, *>
        assertEquals(setOf("lat", "lng"), firstPoint.keys)
    }

    @Test
    fun sites_adminWritesOnlyTheEditableFields() {
        assertEquals(
            setOf("name", "waterBodyId", "lat", "lng", "description", "active", "demo"),
            SiteCodec.encodeEditableFields(SchemaFixtures.site).keys,
        )
        assertEquals(
            listOf("condition", "conditionReason", "conditionObservationCount", "conditionUpdatedAt"),
            with(SiteFields) {
                listOf(CONDITION, CONDITION_REASON, CONDITION_OBSERVATION_COUNT, CONDITION_UPDATED_AT)
            },
        )
    }

    @Test
    fun observations() {
        assertEquals(
            setOf(
                "siteId", "uid", "colour", "clarity", "smell", "litter", "film", "algae", "deadFish",
                "photoUrl", "note", "lat", "lng", "distanceFromSiteM", "offSiteFlag", "createdAt",
                "deviceTime", "flagged", "flagReason", "demo",
            ),
            ObservationCodec.encode(SchemaFixtures.observation, server).keys,
        )
    }

    @Test
    fun observationFlags() {
        val stored = ObservationFlagCodec.encode(SchemaFixtures.flag, server)
        assertEquals(
            setOf(
                "observationId", "reporterUid", "reason", "note", "status", "reviews", "createdAt",
                "reviewedAt", "demo",
            ),
            stored.keys,
        )
        assertEquals("obs-0001_uid-badrul", SchemaFixtures.flag.id)
        val decision = (stored.getValue("reviews") as List<*>).single() as Map<*, *>
        assertEquals(setOf("status", "byUid", "at", "note"), decision.keys)
        assertSame(server, stored["createdAt"])
    }

    @Test
    fun sightings() {
        assertEquals(
            setOf(
                "siteId", "uid", "species", "count", "photoUrl", "lat", "lng", "createdAt",
                "deviceTime", "demo",
            ),
            SightingCodec.encode(SchemaFixtures.sighting, server).keys,
        )
    }

    @Test
    fun incidents() {
        val stored = IncidentCodec.encode(SchemaFixtures.incident, server)
        assertEquals(
            setOf(
                "type", "lat", "lng", "siteId", "photoUrl", "description", "reporterUid", "status",
                "assignedTo", "history", "createdAt", "deviceTime", "statusUpdatedAt", "demo",
            ),
            stored.keys,
        )
        val firstEntry = (stored.getValue("history") as List<*>).first() as Map<*, *>
        assertEquals(setOf("status", "byUid", "at", "assignedTo"), firstEntry.keys)
    }

    /** The proposal writes pH and turbidityNTU with capitals. Keep them exactly. */
    @Test
    fun stewardReadings_keepTheProposalCapitalisation() {
        assertEquals(
            setOf(
                "siteId", "uid", "pH", "tempC", "turbidityNTU", "doMgL", "method", "createdAt",
                "deviceTime", "demo",
            ),
            StewardReadingCodec.encode(SchemaFixtures.reading, server).keys,
        )
    }

    @Test
    fun events() {
        val stored = EventCodec.encode(SchemaFixtures.event)
        assertEquals(
            setOf(
                "title", "type", "siteId", "start", "end", "capacity", "registeredCount",
                "description", "outcome", "demo",
            ),
            stored.keys,
        )
        assertEquals(
            setOf("participants", "hours", "litterKg", "bags"),
            (stored.getValue("outcome") as Map<*, *>).keys,
        )
    }

    @Test
    fun registrations() {
        assertEquals(
            setOf("eventId", "uid", "registeredAt", "checkedInAt", "checkInCode", "demo"),
            RegistrationCodec.encode(SchemaFixtures.registration, server).keys,
        )
    }

    @Test
    fun checkInSecret() {
        assertEquals(
            setOf("secret"),
            CheckInSecretCodec.encode(EventCheckInSecret("evt-0001", "s3cret")).keys,
        )
    }

    @Test
    fun serverStampedFields_receiveTheServerTimestampSentinel() {
        assertSame(server, UserCodec.encode(SchemaFixtures.user, server)["createdAt"])
        assertSame(server, ObservationCodec.encode(SchemaFixtures.observation, server)["createdAt"])
        assertSame(server, SightingCodec.encode(SchemaFixtures.sighting, server)["createdAt"])
        assertSame(server, StewardReadingCodec.encode(SchemaFixtures.reading, server)["createdAt"])
        assertSame(server, IncidentCodec.encode(SchemaFixtures.incident, server)["createdAt"])
        assertSame(server, RegistrationCodec.encode(SchemaFixtures.registration, server)["registeredAt"])
    }

    @Test
    fun enumsAreStoredAsWireStrings_andTimesAsDates() {
        val stored = ObservationCodec.encode(SchemaFixtures.observation, server)
        assertEquals("alot", stored["litter"])
        assertEquals("cloudy", stored["clarity"])
        assertEquals(Date.from(SchemaFixtures.deviceTime), stored["deviceTime"])
    }
}
