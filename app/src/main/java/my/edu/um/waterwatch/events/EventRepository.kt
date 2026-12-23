package my.edu.um.waterwatch.events

import kotlinx.coroutines.flow.Flow
import my.edu.um.waterwatch.core.model.Event
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.core.model.EventRegistration
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

interface EventRepository {
    fun observe(): Flow<EventsData>
    suspend fun create(event: Event): String
    suspend fun register(eventId: String)
    suspend fun cancel(eventId: String)
    suspend fun qrCode(eventId: String): String
    suspend fun checkIn(eventId: String, code: String)
    suspend fun recordOutcome(eventId: String, outcome: EventOutcome)
}

/** Only this user's registrations, keyed by event ID, with check-in codes removed. */
data class EventsData(
    val events: List<Event> = emptyList(),
    val registrations: Map<String, EventRegistration> = emptyMap(),
    val isAdmin: Boolean = false,
    val isDemo: Boolean = false,
    val signedIn: Boolean = false,
    val uid: String? = null,
) {
    fun siteTotals(siteId: String): EventOutcome {
        val outcomes = events.filter { it.siteId == siteId }.mapNotNull { it.outcome }
        return EventOutcome(
            participants = outcomes.sumOf { it.participants },
            hours = outcomes.sumOf { it.hours },
            litterKg = outcomes.mapNotNull { it.litterKg }.takeIf { it.isNotEmpty() }?.sum(),
            bags = outcomes.mapNotNull { it.bags }.takeIf { it.isNotEmpty() }?.sum(),
        )
    }
}

// FR5.2 uses the campus calendar day even when the phone is set to another zone.
private val campusZone = ZoneId.of("Asia/Kuala_Lumpur")

fun Event.canCheckIn(now: Instant): Boolean =
    now.atZone(campusZone).toLocalDate() == start.atZone(campusZone).toLocalDate() &&
        now >= start.minusSeconds(3600) && now <= end.plusSeconds(3600)

internal fun Event.asNew(id: String, demo: Boolean): Event {
    require(title.isNotBlank() && title.trim().length <= 200) { "Enter a title of up to 200 characters." }
    require(siteId.isNotBlank()) { "Choose a site." }
    require(end > start) { "The event must end after it starts." }
    require(capacity > 0) { "Enter a positive capacity." }
    return copy(
        id = id, title = title.trim(), description = description.trim(),
        registeredCount = 0, outcome = null, demo = demo,
    )
}

internal fun Event.validateOutcome(outcome: EventOutcome, now: Instant) {
    require(now >= end) { "Record results after the event ends." }
    require(outcome.participants >= 0 && outcome.hours.isFinite() && outcome.hours >= 0) {
        "Participants and hours must be non-negative."
    }
    require(outcome.bags == null || outcome.bags >= 0) { "Enter a non-negative bag count." }
    require(outcome.litterKg == null || outcome.litterKg in 0.0..100000.0) {
        "Enter a weight between 0 and 100,000 kg."
    }
}

internal fun Event.requireRegistrationOpen(registered: Boolean, now: Instant) {
    check(now < start) { "Registration has closed." }
    check(!registered) { "Already registered." }
    check(registeredCount < capacity) { "This event is full." }
}

internal fun Event.requireCancellationOpen(registration: EventRegistration?, now: Instant) {
    check(registration != null && registration.checkedInAt == null && registeredCount > 0 && now < start) {
        "Only an unchecked registration can be cancelled before the start."
    }
}

internal fun Event.requireCheckInOpen(registration: EventRegistration?, now: Instant) {
    check(registration != null) { "Register before checking in." }
    check(registration.checkedInAt == null) { "Already checked in." }
    check(canCheckIn(now)) { "Check-in is closed." }
}

internal fun newCheckInCode(): String = UUID.randomUUID().toString().replace("-", "")
