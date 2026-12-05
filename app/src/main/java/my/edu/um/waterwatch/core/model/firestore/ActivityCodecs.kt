package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.Sighting
import my.edu.um.waterwatch.core.model.StewardReading

/** `observations/{id}`. */
object ObservationCodec : DocumentDecoder<Observation> {
    /**
     * Fields for a new observation. Write them with set() on a document id generated
     * on the device, so a retry overwrites instead of duplicating (NFR2).
     *
     * @param serverTimestamp FieldValue.serverTimestamp(), stored as createdAt.
     */
    fun encode(observation: Observation, serverTimestamp: Any): Map<String, Any?> =
        with(ObservationFields) {
            mapOf(
                SITE_ID to observation.siteId,
                UID to observation.uid,
                COLOUR to observation.colour.wire,
                CLARITY to observation.clarity.wire,
                SMELL to observation.smell.wire,
                LITTER to observation.litter.wire,
                FILM to observation.film,
                ALGAE to observation.algae,
                DEAD_FISH to observation.deadFish,
                PHOTO_URL to observation.photoUrl,
                NOTE to observation.note,
                LAT to observation.position.latitude,
                LNG to observation.position.longitude,
                DISTANCE_FROM_SITE_M to observation.distanceFromSiteM,
                OFF_SITE_FLAG to observation.offSiteFlag,
                CREATED_AT to serverTimestamp,
                DEVICE_TIME to FirestoreTime.toFirestore(observation.deviceTime),
                FLAGGED to observation.flagged,
                FLAG_REASON to observation.flagReason,
                DEMO to observation.demo,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): Observation =
        with(ObservationFields) {
            val doc = DocReader(data, "${FirestoreCollections.OBSERVATIONS}/$id")
            Observation(
                id = id,
                siteId = doc.requireString(SITE_ID),
                uid = doc.requireString(UID),
                colour = doc.requireEnum(COLOUR),
                clarity = doc.requireEnum(CLARITY),
                smell = doc.requireEnum(SMELL),
                litter = doc.requireEnum(LITTER),
                position = doc.requirePosition(LAT, LNG),
                distanceFromSiteM = doc.requireDouble(DISTANCE_FROM_SITE_M),
                offSiteFlag = doc.boolean(OFF_SITE_FLAG),
                deviceTime = doc.requireInstant(DEVICE_TIME),
                film = doc.boolean(FILM),
                algae = doc.boolean(ALGAE),
                deadFish = doc.boolean(DEAD_FISH),
                photoUrl = doc.string(PHOTO_URL),
                note = doc.string(NOTE),
                createdAt = doc.instant(CREATED_AT),
                flagged = doc.boolean(FLAGGED),
                flagReason = doc.string(FLAG_REASON),
                demo = doc.boolean(DEMO),
            )
        }
}

/** `sightings/{id}`. */
object SightingCodec : DocumentDecoder<Sighting> {
    /** @param serverTimestamp FieldValue.serverTimestamp(), stored as createdAt. */
    fun encode(sighting: Sighting, serverTimestamp: Any): Map<String, Any?> =
        with(SightingFields) {
            mapOf(
                SITE_ID to sighting.siteId,
                UID to sighting.uid,
                SPECIES to sighting.species.wire,
                COUNT to sighting.count,
                PHOTO_URL to sighting.photoUrl,
                LAT to sighting.position?.latitude,
                LNG to sighting.position?.longitude,
                CREATED_AT to serverTimestamp,
                DEVICE_TIME to FirestoreTime.toFirestore(sighting.deviceTime),
                DEMO to sighting.demo,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): Sighting =
        with(SightingFields) {
            val doc = DocReader(data, "${FirestoreCollections.SIGHTINGS}/$id")
            Sighting(
                id = id,
                siteId = doc.requireString(SITE_ID),
                uid = doc.requireString(UID),
                species = doc.requireEnum(SPECIES),
                count = doc.requireInt(COUNT),
                deviceTime = doc.requireInstant(DEVICE_TIME),
                position = doc.position(LAT, LNG),
                photoUrl = doc.string(PHOTO_URL),
                createdAt = doc.instant(CREATED_AT),
                demo = doc.boolean(DEMO),
            )
        }
}

/** `stewardReadings/{id}`. */
object StewardReadingCodec : DocumentDecoder<StewardReading> {
    /** @param serverTimestamp FieldValue.serverTimestamp(), stored as createdAt. */
    fun encode(reading: StewardReading, serverTimestamp: Any): Map<String, Any?> =
        with(StewardReadingFields) {
            mapOf(
                SITE_ID to reading.siteId,
                UID to reading.uid,
                PH to reading.ph,
                TEMP_C to reading.tempC,
                TURBIDITY_NTU to reading.turbidityNtu,
                DO_MG_L to reading.doMgL,
                METHOD to reading.method,
                CREATED_AT to serverTimestamp,
                DEVICE_TIME to FirestoreTime.toFirestore(reading.deviceTime),
                DEMO to reading.demo,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): StewardReading =
        with(StewardReadingFields) {
            val doc = DocReader(data, "${FirestoreCollections.STEWARD_READINGS}/$id")
            StewardReading(
                id = id,
                siteId = doc.requireString(SITE_ID),
                uid = doc.requireString(UID),
                method = doc.requireString(METHOD),
                deviceTime = doc.requireInstant(DEVICE_TIME),
                ph = doc.double(PH),
                tempC = doc.double(TEMP_C),
                turbidityNtu = doc.double(TURBIDITY_NTU),
                doMgL = doc.double(DO_MG_L),
                createdAt = doc.instant(CREATED_AT),
                demo = doc.boolean(DEMO),
            )
        }
}
