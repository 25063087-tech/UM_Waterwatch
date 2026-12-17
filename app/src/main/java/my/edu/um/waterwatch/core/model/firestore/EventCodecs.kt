package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.Event
import my.edu.um.waterwatch.core.model.EventCheckInSecret
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.core.model.EventRegistration

/** `events/{id}`. */
object EventCodec : DocumentDecoder<Event> {
    fun encode(event: Event): Map<String, Any?> =
        with(EventFields) {
            mapOf(
                TITLE to event.title,
                TYPE to event.type.wire,
                SITE_ID to event.siteId,
                START to FirestoreTime.toFirestore(event.start),
                END to FirestoreTime.toFirestore(event.end),
                CAPACITY to event.capacity,
                REGISTERED_COUNT to event.registeredCount,
                DESCRIPTION to event.description,
                OUTCOME to event.outcome?.let(::encodeOutcome),
                DEMO to event.demo,
            )
        }

    /** The outcome map, for update(EventFields.OUTCOME, ...) when the organiser records it (FR5.3). */
    fun encodeOutcome(outcome: EventOutcome): Map<String, Any?> =
        with(EventOutcomeFields) {
            mapOf(
                PARTICIPANTS to outcome.participants,
                HOURS to outcome.hours,
                LITTER_KG to outcome.litterKg,
                BAGS to outcome.bags,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): Event =
        with(EventFields) {
            val doc = DocReader(data, "${FirestoreCollections.EVENTS}/$id")
            Event(
                id = id,
                title = doc.requireString(TITLE),
                type = doc.requireEnum(TYPE),
                siteId = doc.requireString(SITE_ID),
                start = doc.requireInstant(START),
                end = doc.requireInstant(END),
                capacity = doc.requireInt(CAPACITY),
                description = doc.string(DESCRIPTION).orEmpty(),
                registeredCount = doc.int(REGISTERED_COUNT) ?: 0,
                outcome = doc.child(OUTCOME)?.let(::decodeOutcome),
                demo = doc.boolean(DEMO),
            )
        }

    private fun decodeOutcome(outcome: DocReader): EventOutcome =
        with(EventOutcomeFields) {
            EventOutcome(
                participants = outcome.requireInt(PARTICIPANTS),
                hours = outcome.requireDouble(HOURS),
                litterKg = outcome.double(LITTER_KG),
                bags = outcome.int(BAGS),
            )
        }
}

/** `events/{eventId}/registrations/{uid}`. */
object RegistrationCodec : DocumentDecoder<EventRegistration> {
    /**
     * Fields for a new registration, written in the same transaction that increments
     * the event's registeredCount.
     *
     * @param serverTimestamp FieldValue.serverTimestamp(), stored as registeredAt.
     */
    fun encode(registration: EventRegistration, serverTimestamp: Any): Map<String, Any?> =
        with(RegistrationFields) {
            mapOf(
                EVENT_ID to registration.eventId,
                UID to registration.uid,
                REGISTERED_AT to serverTimestamp,
                CHECKED_IN_AT to registration.checkedInAt?.let(FirestoreTime::toFirestore),
                CHECK_IN_CODE to registration.checkInCode,
                DEMO to registration.demo,
            )
        }

    /** [id] is the document id, which is the registered user's uid. */
    override fun decode(id: String, data: Map<String, Any?>): EventRegistration =
        with(RegistrationFields) {
            val path = "${FirestoreCollections.REGISTRATIONS}/$id"
            val doc = DocReader(data, path)
            val uid = doc.requireString(UID)
            if (uid != id) throw SchemaViolation("$path: uid is $uid but the document id is $id")
            EventRegistration(
                eventId = doc.requireString(EVENT_ID),
                uid = uid,
                registeredAt = doc.instant(REGISTERED_AT),
                checkedInAt = doc.instant(CHECKED_IN_AT),
                checkInCode = doc.string(CHECK_IN_CODE),
                demo = doc.boolean(DEMO),
            )
        }
}

/** `events/{eventId}/private/checkin`. Only admins can read or write it. */
object CheckInSecretCodec {
    fun encode(secret: EventCheckInSecret): Map<String, Any?> =
        mapOf(CheckInSecretFields.SECRET to secret.secret)

    fun decode(eventId: String, data: Map<String, Any?>): EventCheckInSecret {
        val doc = DocReader(
            data,
            "${FirestoreCollections.EVENTS}/$eventId/${FirestoreCollections.EVENT_PRIVATE}/" +
                FirestoreCollections.CHECK_IN_DOC,
        )
        return EventCheckInSecret(eventId = eventId, secret = doc.requireString(CheckInSecretFields.SECRET))
    }
}
