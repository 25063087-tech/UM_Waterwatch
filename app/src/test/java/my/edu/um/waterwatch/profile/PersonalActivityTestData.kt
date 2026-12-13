package my.edu.um.waterwatch.profile

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Observation
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterChecklist
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell
import my.edu.um.waterwatch.wildlife.model.SightingLocation
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import java.time.Instant

/** Test fixtures only. Site ids match nothing real. */
internal val CLEAN_CHECKLIST = WaterChecklist(
    WaterColour.Clear,
    WaterClarity.Clear,
    WaterSmell.None,
    LitterAmount.None,
    Presence.Absent,
    Presence.Absent,
    Presence.Absent,
)

internal fun observation(id: String, siteId: String, epochSecond: Long, photoUri: String? = null) = Observation(
    localId = id,
    siteId = siteId,
    checklist = CLEAN_CHECKLIST,
    userLocation = Coordinates(0.0, 0.0),
    distanceFromSiteM = 10.0,
    offSiteFlag = false,
    deviceTime = Instant.ofEpochSecond(epochSecond),
    note = null,
    photoUri = photoUri,
)

internal fun sighting(id: String, siteId: String, epochSecond: Long) = WildlifeSighting(
    localId = id,
    speciesId = "demo_bird",
    count = 2,
    photoUri = null,
    location = SightingLocation(siteId, Coordinates(0.0, 0.0), 10.0, false),
    deviceTime = Instant.ofEpochSecond(epochSecond),
)
