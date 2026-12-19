package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.ConditionReason
import my.edu.um.waterwatch.core.model.EventCheckInSecret
import my.edu.um.waterwatch.core.model.SchemaFixtures
import my.edu.um.waterwatch.core.model.SchemaFixtures.serverTime
import my.edu.um.waterwatch.core.model.ServerTimestampSentinel
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.core.model.storedByServerAt
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

/** Encoding a record and decoding what the server stores gives the same record back. */
class CodecRoundTripTest {
    private val server = ServerTimestampSentinel

    @Test
    fun user() {
        val original = SchemaFixtures.user
        val stored = UserCodec.encode(original, server).storedByServerAt(serverTime)
        assertEquals(original.copy(createdAt = serverTime), UserCodec.decode(original.uid, stored))
    }

    @Test
    fun user_withoutAgeOrBio() {
        val original = SchemaFixtures.user.copy(age = null, bio = null)
        val stored = UserCodec.encode(original, server).storedByServerAt(serverTime)
        assertEquals(original.copy(createdAt = serverTime), UserCodec.decode(original.uid, stored))
    }

    /** Profiles written before age and bio existed (and the seed data) have no such keys. */
    @Test
    fun user_storedBeforeAgeAndBioExisted() {
        val stored = UserCodec.encode(SchemaFixtures.user, server).storedByServerAt(serverTime) - "age" - "bio"
        val decoded = UserCodec.decode(SchemaFixtures.user.uid, stored)
        assertEquals(null, decoded.age)
        assertEquals(null, decoded.bio)
    }

    /** Firestore returns integers as Long. */
    @Test
    fun user_ageStoredAsLong() {
        val stored = UserCodec.encode(SchemaFixtures.user, server).storedByServerAt(serverTime) + ("age" to 22L)
        assertEquals(22, UserCodec.decode(SchemaFixtures.user.uid, stored).age)
    }

    @Test
    fun waterBody() {
        val original = SchemaFixtures.waterBody
        assertEquals(original, WaterBodyCodec.decode(original.id, WaterBodyCodec.encode(original)))
    }

    @Test
    fun site_withoutConditionYet_readsAsNoData() {
        val original = SchemaFixtures.site
        val decoded = SiteCodec.decode(original.id, SiteCodec.encodeEditableFields(original))
        assertEquals(original, decoded)
        assertEquals(SiteCondition.NO_DATA, decoded.condition)
    }

    @Test
    fun site_withConditionWrittenByTheFunction() {
        val original = SchemaFixtures.site
        val stored = SiteCodec.encodeEditableFields(original) + mapOf(
            SiteFields.CONDITION to "concern",
            SiteFields.CONDITION_REASON to "heavy_litter",
            SiteFields.CONDITION_OBSERVATION_COUNT to 5L,
            SiteFields.CONDITION_UPDATED_AT to Date.from(serverTime),
        )
        val expected = original.copy(
            condition = SiteCondition.CONCERN,
            conditionReason = ConditionReason.HEAVY_LITTER,
            conditionObservationCount = 5,
            conditionUpdatedAt = serverTime,
        )
        assertEquals(expected, SiteCodec.decode(original.id, stored))
    }

    @Test
    fun observation() {
        val original = SchemaFixtures.observation
        val stored = ObservationCodec.encode(original, server).storedByServerAt(serverTime)
        assertEquals(original.copy(createdAt = serverTime), ObservationCodec.decode(original.id, stored))
    }

    @Test
    fun sighting() {
        val original = SchemaFixtures.sighting
        val stored = SightingCodec.encode(original, server).storedByServerAt(serverTime)
        assertEquals(original.copy(createdAt = serverTime), SightingCodec.decode(original.id, stored))
    }

    @Test
    fun sighting_withoutPosition() {
        val original = SchemaFixtures.sighting.copy(position = null)
        val stored = SightingCodec.encode(original, server).storedByServerAt(serverTime)
        assertEquals(original.copy(createdAt = serverTime), SightingCodec.decode(original.id, stored))
    }

    @Test
    fun stewardReading() {
        val original = SchemaFixtures.reading
        val stored = StewardReadingCodec.encode(original, server).storedByServerAt(serverTime)
        assertEquals(original.copy(createdAt = serverTime), StewardReadingCodec.decode(original.id, stored))
    }

    @Test
    fun incident_withHistory() {
        val original = SchemaFixtures.incident
        val stored = IncidentCodec.encode(original, server).storedByServerAt(serverTime)
        assertEquals(original.copy(createdAt = serverTime), IncidentCodec.decode(original.id, stored))
    }

    @Test
    fun event_withAndWithoutOutcome() {
        val withOutcome = SchemaFixtures.event
        assertEquals(withOutcome, EventCodec.decode(withOutcome.id, EventCodec.encode(withOutcome)))

        val withoutOutcome = withOutcome.copy(outcome = null)
        assertEquals(withoutOutcome, EventCodec.decode(withoutOutcome.id, EventCodec.encode(withoutOutcome)))
    }

    @Test
    fun registration() {
        val original = SchemaFixtures.registration
        val stored = RegistrationCodec.encode(original, server).storedByServerAt(serverTime)
        assertEquals(original.copy(registeredAt = serverTime), RegistrationCodec.decode(original.uid, stored))
    }

    @Test
    fun checkInSecret() {
        val original = EventCheckInSecret(eventId = "evt-0001", secret = "s3cret")
        assertEquals(original, CheckInSecretCodec.decode("evt-0001", CheckInSecretCodec.encode(original)))
    }
}
