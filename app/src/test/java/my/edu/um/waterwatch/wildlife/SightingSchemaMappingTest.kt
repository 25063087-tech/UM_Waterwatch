package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.Species
import my.edu.um.waterwatch.core.model.firestore.SightingCodec
import my.edu.um.waterwatch.wildlife.model.SightingLocation
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import my.edu.um.waterwatch.wildlife.model.WildlifeSpeciesCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class SightingSchemaMappingTest {
    private val sighting = WildlifeSighting(
        localId = "local-456",
        speciesId = "demo_frog",
        count = 4,
        photoUri = "content://media/picker/0/photo",
        location = SightingLocation(
            siteId = "tv-south",
            userLocation = Coordinates(3.1206, 101.6542),
            distanceFromSiteM = 20.0,
            offSiteFlag = false,
        ),
        deviceTime = Instant.parse("2026-12-13T02:00:00Z"),
    )

    @Test
    fun everyFormSpeciesHasAStoredValue_andBack() {
        for (option in WildlifeSpeciesCatalog.species) {
            val stored = storedSpecies(option.id)
            assertEquals(option.id, formSpeciesId(stored))
        }
        assertEquals(Species.entries.size, WildlifeSpeciesCatalog.species.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun anUnknownSpeciesIsRefused_notStoredAsSomethingElse() {
        storedSpecies("demo_dragon")
    }

    @Test
    fun toStored_usesTheLocalIdAndTheSharedLocation() {
        val stored = sighting.toStored(uid = "alice")
        assertEquals("local-456", stored.id)
        assertEquals("alice", stored.uid)
        assertEquals("tv-south", stored.siteId)
        assertEquals(Species.FROG, stored.species)
        assertEquals(4, stored.count)
        assertEquals(sighting.location.userLocation, stored.position)
        assertNull(stored.photoUrl)
    }

    @Test
    fun theDocumentStoresTheGroupWithoutTheDemoPrefix() {
        val fields = SightingCodec.encode(sighting.toStored("alice"), serverTimestamp = "server-time")
        assertEquals("frog", fields["species"])
    }

    @Test
    fun aDecodedDocumentReadsBackForTheMeTab() {
        val fields = SightingCodec.encode(sighting.toStored("alice"), serverTimestamp = java.util.Date())
        val back = SightingCodec.decode("local-456", fields).toForm()!!
        assertEquals("demo_frog", back.speciesId)
        assertEquals(4, back.count)
        assertEquals("tv-south", back.location.siteId)
        assertEquals(sighting.deviceTime, back.deviceTime)
    }

    @Test
    fun aSightingWithoutAPositionIsSkipped() {
        val stored = sighting.toStored("alice").copy(position = null)
        assertNull(stored.toForm())
    }
}
