package my.edu.um.waterwatch.core.model

import java.time.Instant

/**
 * A volunteer event (FR5.1). Stored at `events/{id}`.
 *
 * [registeredCount] is incremented in the same transaction that creates a
 * registration, because a client transaction cannot count a subcollection (FR5.2).
 * [outcome] is null until the organiser records it (FR5.3).
 *
 * The check-in secret is not stored here: every member can read this document.
 * See [EventCheckInSecret].
 */
data class Event(
    val id: String,
    val title: String,
    val type: EventType,
    val siteId: String,
    val start: Instant,
    val end: Instant,
    val capacity: Int,
    val description: String = "",
    val registeredCount: Int = 0,
    val outcome: EventOutcome? = null,
    val demo: Boolean = false,
)

enum class EventType(override val wire: String) : WireEnum {
    CLEANUP("cleanup"),
    MONITORING("monitoring"),
    TALK("talk"),
}

/** What an event achieved. [hours] is the total volunteer hours. */
data class EventOutcome(
    val participants: Int,
    val hours: Double,
    val litterKg: Double? = null,
    val bags: Int? = null,
)

/**
 * A user's registration. Stored at `events/{eventId}/registrations/{uid}`, so one
 * user has at most one registration per event.
 *
 * [eventId] and [uid] are also stored as fields so a collection-group query can find
 * all of one user's registrations for the Me tab (FR2.3). At check-in the app writes
 * the scanned code to [checkInCode], and security rules compare it with
 * [EventCheckInSecret.secret].
 */
data class EventRegistration(
    val eventId: String,
    val uid: String,
    val registeredAt: Instant? = null,
    val checkedInAt: Instant? = null,
    val checkInCode: String? = null,
    val demo: Boolean = false,
)

/**
 * The secret in an event's check-in QR code. Stored at
 * `events/{eventId}/private/checkin`, which only admins can read.
 */
data class EventCheckInSecret(
    val eventId: String,
    val secret: String,
)
