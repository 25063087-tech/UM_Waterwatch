package my.edu.um.waterwatch.observe

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.LitterLevel
import my.edu.um.waterwatch.core.model.firestore.ObservationCodec
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Observation
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterChecklist
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import my.edu.um.waterwatch.core.model.WaterClarity as StoredClarity
import my.edu.um.waterwatch.core.model.WaterColour as StoredColour
import my.edu.um.waterwatch.core.model.WaterSmell as StoredSmell

class ObservationSchemaMappingTest {
    private val observation = Observation(
        localId = "local-123",
        siteId = "tv-north",
        checklist = WaterChecklist(
            colour = WaterColour.Grey,
            clarity = WaterClarity.Cloudy,
            smell = WaterSmell.Chemical,
            litter = LitterAmount.ALot,
            oilFilm = Presence.Present,
            algae = Presence.Absent,
            deadFish = Presence.Present,
        ),
        userLocation = Coordinates(3.1224, 101.6541),
        distanceFromSiteM = 140.0,
        offSiteFlag = true,
        deviceTime = Instant.parse("2026-12-13T02:00:00Z"),
        note = "Oily sheen",
        photoUri = "content://media/picker/0/photo",
    )

    @Test
    fun toStored_keepsTheLocalIdAsTheDocumentId_andSetsTheWriter() {
        val stored = observation.toStored(uid = "alice")
        assertEquals("local-123", stored.id)
        assertEquals("alice", stored.uid)
        assertEquals("tv-north", stored.siteId)
    }

    @Test
    fun toStored_mapsEveryAnswer() {
        val stored = observation.toStored("alice")
        assertEquals(StoredColour.GREY, stored.colour)
        assertEquals(StoredClarity.CLOUDY, stored.clarity)
        assertEquals(StoredSmell.CHEMICAL, stored.smell)
        assertEquals(LitterLevel.A_LOT, stored.litter)
        assertEquals(true, stored.film)
        assertEquals(false, stored.algae)
        assertEquals(true, stored.deadFish)
        assertEquals(140.0, stored.distanceFromSiteM, 0.0)
        assertEquals(true, stored.offSiteFlag)
        assertEquals("Oily sheen", stored.note)
    }

    @Test
    fun toStored_neverStoresTheLocalPhotoUri() {
        assertNull(observation.toStored("alice").photoUrl)
    }

    @Test
    fun theDocumentUsesTheAgreedWireValues() {
        val fields = ObservationCodec.encode(observation.toStored("alice"), serverTimestamp = "server-time")
        assertEquals("grey", fields["colour"])
        assertEquals("cloudy", fields["clarity"])
        assertEquals("chemical", fields["smell"])
        assertEquals("alot", fields["litter"])
        assertEquals(false, fields["demo"])
        assertEquals(false, fields["flagged"])
    }

    @Test
    fun everyFormAnswerRoundTrips() {
        WaterColour.entries.forEach { assertEquals(it, it.toStored().toForm()) }
        WaterClarity.entries.forEach { assertEquals(it, it.toStored().toForm()) }
        WaterSmell.entries.forEach { assertEquals(it, it.toStored().toForm()) }
        LitterAmount.entries.forEach { assertEquals(it, it.toStored().toForm()) }
    }

    @Test
    fun everyStoredValueHasAFormAnswer() {
        assertEquals(StoredColour.entries.size, WaterColour.entries.size)
        assertEquals(StoredClarity.entries.size, WaterClarity.entries.size)
        assertEquals(StoredSmell.entries.size, WaterSmell.entries.size)
        assertEquals(LitterLevel.entries.size, LitterAmount.entries.size)
    }

    @Test
    fun aStoredObservationReadsBackAsTheSameForm() {
        val back = observation.toStored("alice").toForm()
        assertEquals(observation.copy(photoUri = null), back)
    }

    @Test
    fun aDecodedDocumentReadsBackForTheMeTab() {
        val fields = ObservationCodec.encode(observation.toStored("alice"), serverTimestamp = java.util.Date())
        val decoded = ObservationCodec.decode("local-123", fields)
        assertEquals(observation.copy(photoUri = null), decoded.toForm())
    }
}
