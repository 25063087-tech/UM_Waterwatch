package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.Incident
import my.edu.um.waterwatch.core.model.IncidentHistoryEntry

/** `incidents/{id}`. */
object IncidentCodec : DocumentDecoder<Incident> {
    /**
     * Fields for a new incident report. Write them with set() on a document id
     * generated on the device (NFR2).
     *
     * @param serverTimestamp FieldValue.serverTimestamp(), stored as createdAt.
     */
    fun encode(incident: Incident, serverTimestamp: Any): Map<String, Any?> =
        with(IncidentFields) {
            mapOf(
                TYPE to incident.type.wire,
                LAT to incident.position.latitude,
                LNG to incident.position.longitude,
                SITE_ID to incident.siteId,
                PHOTO_URL to incident.photoUrl,
                DESCRIPTION to incident.description,
                REPORTER_UID to incident.reporterUid,
                STATUS to incident.status.wire,
                ASSIGNED_TO to incident.assignedTo?.wire,
                HISTORY to incident.history.map(::encodeHistoryEntry),
                CREATED_AT to serverTimestamp,
                DEVICE_TIME to FirestoreTime.toFirestore(incident.deviceTime),
                STATUS_UPDATED_AT to incident.statusUpdatedAt?.let(FirestoreTime::toFirestore),
                DEMO to incident.demo,
            )
        }

    /** One history entry, for FieldValue.arrayUnion() when an admin changes the status. */
    fun encodeHistoryEntry(entry: IncidentHistoryEntry): Map<String, Any?> =
        with(IncidentHistoryFields) {
            mapOf(
                STATUS to entry.status.wire,
                BY_UID to entry.byUid,
                AT to FirestoreTime.toFirestore(entry.at),
                ASSIGNED_TO to entry.assignedTo?.wire,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): Incident =
        with(IncidentFields) {
            val doc = DocReader(data, "${FirestoreCollections.INCIDENTS}/$id")
            Incident(
                id = id,
                type = doc.requireEnum(TYPE),
                position = doc.requirePosition(LAT, LNG),
                description = doc.string(DESCRIPTION).orEmpty(),
                reporterUid = doc.requireString(REPORTER_UID),
                deviceTime = doc.requireInstant(DEVICE_TIME),
                status = doc.requireEnum(STATUS),
                siteId = doc.string(SITE_ID),
                photoUrl = doc.string(PHOTO_URL),
                assignedTo = doc.enum(ASSIGNED_TO),
                history = doc.children(HISTORY).map(::decodeHistoryEntry),
                createdAt = doc.instant(CREATED_AT),
                statusUpdatedAt = doc.instant(STATUS_UPDATED_AT),
                demo = doc.boolean(DEMO),
            )
        }

    private fun decodeHistoryEntry(entry: DocReader): IncidentHistoryEntry =
        with(IncidentHistoryFields) {
            IncidentHistoryEntry(
                status = entry.requireEnum(STATUS),
                byUid = entry.requireString(BY_UID),
                at = entry.requireInstant(AT),
                assignedTo = entry.enum(ASSIGNED_TO),
            )
        }
}
