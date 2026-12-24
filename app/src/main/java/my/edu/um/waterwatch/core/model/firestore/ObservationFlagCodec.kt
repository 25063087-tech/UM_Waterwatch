package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.FlagDecision
import my.edu.um.waterwatch.core.model.ObservationFlag

/** `observationFlags/{observationId}_{reporterUid}`. */
object ObservationFlagCodec : DocumentDecoder<ObservationFlag> {
    /** @param serverTimestamp FieldValue.serverTimestamp(), stored as createdAt. */
    fun encode(flag: ObservationFlag, serverTimestamp: Any): Map<String, Any?> =
        with(ObservationFlagFields) {
            mapOf(
                OBSERVATION_ID to flag.observationId,
                REPORTER_UID to flag.reporterUid,
                REASON to flag.reason.wire,
                NOTE to flag.note,
                STATUS to flag.status.wire,
                REVIEWS to flag.reviews.map(::encodeDecision),
                CREATED_AT to serverTimestamp,
                REVIEWED_AT to flag.reviewedAt?.let(FirestoreTime::toFirestore),
                DEMO to flag.demo,
            )
        }

    /** One entry of `reviews`, for FieldValue.arrayUnion(). */
    fun encodeDecision(decision: FlagDecision): Map<String, Any?> =
        with(FlagDecisionFields) {
            mapOf(
                STATUS to decision.status.wire,
                BY_UID to decision.byUid,
                AT to FirestoreTime.toFirestore(decision.at),
                NOTE to decision.note,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): ObservationFlag =
        with(ObservationFlagFields) {
            val doc = DocReader(data, "${FirestoreCollections.OBSERVATION_FLAGS}/$id")
            ObservationFlag(
                observationId = doc.requireString(OBSERVATION_ID),
                reporterUid = doc.requireString(REPORTER_UID),
                reason = doc.requireEnum(REASON),
                note = doc.string(NOTE),
                status = doc.requireEnum(STATUS),
                reviews = doc.children(REVIEWS).map(::decodeDecision),
                createdAt = doc.instant(CREATED_AT),
                reviewedAt = doc.instant(REVIEWED_AT),
                demo = doc.boolean(DEMO),
            )
        }

    private fun decodeDecision(entry: DocReader): FlagDecision =
        with(FlagDecisionFields) {
            FlagDecision(
                status = entry.requireEnum(STATUS),
                byUid = entry.requireString(BY_UID),
                at = entry.requireInstant(AT),
                note = entry.string(NOTE),
            )
        }
}
