package my.edu.um.waterwatch.core.model

import java.time.Instant
import java.util.Date

/** Stands in for FieldValue.serverTimestamp(), which needs the Firebase SDK. */
object ServerTimestampSentinel

/** What the server stores: the sentinel replaced by the commit time, as a java.util.Date after normalising. */
fun Map<String, Any?>.storedByServerAt(time: Instant): Map<String, Any?> =
    mapValues { (_, value) -> if (value === ServerTimestampSentinel) Date.from(time) else value }

object SchemaFixtures {
    val deviceTime: Instant = Instant.parse("2026-12-05T09:30:00.123Z")
    val serverTime: Instant = Instant.parse("2026-12-05T09:30:04.456Z")

    val boathouse = Coordinates(latitude = 3.1218, longitude = 101.6560)
    val nearBoathouse = Coordinates(latitude = 3.1220, longitude = 101.6561)

    val user = UserProfile(
        uid = "uid-amira",
        email = "amira@siswa.um.edu.my",
        name = "Amira",
        age = 22,
        bio = "Environmental science student.",
        role = UserRole.STEWARD,
        language = AppLanguage.MALAY,
        fcmToken = "token-1",
    )

    val waterBody = WaterBody(
        id = "tasik-varsiti",
        name = "Tasik Varsiti",
        type = WaterBodyType.LAKE,
        outline = listOf(boathouse, nearBoathouse, Coordinates(3.1225, 101.6555)),
    )

    val site = Site(
        id = "tv-boathouse",
        name = "Boathouse jetty",
        waterBodyId = "tasik-varsiti",
        position = boathouse,
        description = "North shore by the kayak jetty.",
    )

    val observation = Observation(
        id = "obs-0001",
        siteId = "tv-boathouse",
        uid = "uid-amira",
        colour = WaterColour.GREEN,
        clarity = WaterClarity.CLOUDY,
        smell = WaterSmell.NONE,
        litter = LitterLevel.A_LOT,
        position = nearBoathouse,
        distanceFromSiteM = 24.7,
        offSiteFlag = false,
        deviceTime = deviceTime,
        film = true,
        algae = false,
        deadFish = false,
        photoUrl = null,
        note = "Plastic bottles by the jetty",
    )

    val flag = ObservationFlag(
        observationId = "obs-0001",
        reporterUid = "uid-badrul",
        reason = FlagReason.OTHER,
        note = "This is a photo of the car park",
        status = FlagStatus.UPHELD,
        reviews = listOf(FlagDecision(FlagStatus.UPHELD, byUid = "uid-admin", at = deviceTime, note = "Agreed")),
        createdAt = serverTime,
        reviewedAt = serverTime,
    )

    val sighting = Sighting(
        id = "sgt-0001",
        siteId = "tv-boathouse",
        uid = "uid-amira",
        species = Species.LIZARD,
        count = 2,
        deviceTime = deviceTime,
        position = nearBoathouse,
    )

    val reading = StewardReading(
        id = "rdg-0001",
        siteId = "tv-boathouse",
        uid = "uid-amira",
        method = "LaMotte test strips",
        deviceTime = deviceTime,
        ph = 7.2,
        tempC = 29.5,
        turbidityNtu = null,
        doMgL = 6.1,
    )

    val incident = Incident(
        id = "inc-0001",
        type = IncidentType.DEAD_FISH,
        position = nearBoathouse,
        description = "Several dead fish near the outlet",
        reporterUid = "uid-amira",
        deviceTime = deviceTime,
        status = IncidentStatus.ASSIGNED,
        siteId = "tv-boathouse",
        assignedTo = IncidentAssignee.WATER_WARRIORS,
        history = listOf(
            IncidentHistoryEntry(IncidentStatus.NEW, byUid = "uid-amira", at = deviceTime),
            IncidentHistoryEntry(
                IncidentStatus.ASSIGNED,
                byUid = "uid-admin",
                at = Instant.parse("2026-12-05T10:00:00Z"),
                assignedTo = IncidentAssignee.WATER_WARRIORS,
            ),
        ),
        statusUpdatedAt = Instant.parse("2026-12-05T10:00:01Z"),
    )

    val event = Event(
        id = "evt-0001",
        title = "Tasik Varsiti clean-up",
        type = EventType.CLEANUP,
        siteId = "tv-boathouse",
        start = Instant.parse("2026-12-12T00:30:00Z"),
        end = Instant.parse("2026-12-12T03:30:00Z"),
        capacity = 40,
        description = "Bring a water bottle.",
        registeredCount = 12,
        outcome = EventOutcome(participants = 11, hours = 33.0, litterKg = 12.0, bags = null),
    )

    val registration = EventRegistration(
        eventId = "evt-0001",
        uid = "uid-amira",
        checkedInAt = Instant.parse("2026-12-12T00:41:00Z"),
        checkInCode = "qr-7f3a",
    )
}
