package my.edu.um.waterwatch.events

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import my.edu.um.waterwatch.core.model.Event
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.core.model.EventRegistration
import my.edu.um.waterwatch.core.model.EventType
import java.time.Clock
import java.util.UUID

/** One simulated organiser who can also join. Used only in builds without Firebase. */
internal class DemoEventRepository(private val clock: Clock) : EventRepository {
    private val uid = "demo-organiser"
    private val now = clock.instant()
    private val samples = listOf(
        Event(
            "demo-walk", "Water monitoring walk", EventType.MONITORING, "demo-a",
            now.minusSeconds(90000), now.minusSeconds(86400), 12,
            "Review the readings from our last walk.", demo = true,
        ),
        Event(
            "demo-cleanup", "Stream clean-up", EventType.CLEANUP, "demo-a",
            now.plusSeconds(1200), now.plusSeconds(4800), 15,
            "Meet at the stream bank. Gloves and bags provided.", demo = true,
        ),
        Event(
            "demo-talk", "Life in the lake", EventType.TALK, "demo-b",
            now.plusSeconds(86400), now.plusSeconds(90000), 30,
            "Learn how to spot common freshwater species.", demo = true,
        ),
    )
    // Only the bundled fixtures share codes so two unconfigured devices can demo a scan.
    private val secrets = samples.associate { it.id to "waterwatch-demo/${it.id}" }.toMutableMap()
    private val data = MutableStateFlow(
        EventsData(events = samples, isAdmin = true, isDemo = true, signedIn = true, uid = uid),
    )

    override fun observe(): Flow<EventsData> = data

    override suspend fun create(event: Event): String {
        val item = event.asNew(UUID.randomUUID().toString(), demo = true)
        secrets[item.id] = newCheckInCode()
        data.update { it.copy(events = (it.events + item).sortedBy(Event::start)) }
        return item.id
    }

    override suspend fun qrCode(eventId: String): String = secrets.getValue(eventId)

    private fun EventsData.replace(event: Event): EventsData =
        copy(events = events.map { if (it.id == event.id) event else it })

    override suspend fun register(eventId: String) {
        data.update { state ->
            val event = state.events.first { it.id == eventId }
            val time = clock.instant()
            event.requireRegistrationOpen(eventId in state.registrations, time)
            val mine = EventRegistration(eventId, uid, registeredAt = time, demo = true)
            state.replace(event.copy(registeredCount = event.registeredCount + 1))
                .copy(registrations = state.registrations + (eventId to mine))
        }
    }

    override suspend fun cancel(eventId: String) {
        data.update { state ->
            val event = state.events.first { it.id == eventId }
            event.requireCancellationOpen(state.registrations[eventId], clock.instant())
            state.replace(event.copy(registeredCount = event.registeredCount - 1))
                .copy(registrations = state.registrations - eventId)
        }
    }

    override suspend fun checkIn(eventId: String, code: String) {
        data.update { state ->
            val event = state.events.first { it.id == eventId }
            val time = clock.instant()
            val mine = state.registrations[eventId]
            event.requireCheckInOpen(mine, time)
            require(code == secrets[eventId]) { "This code does not match the event." }
            val checkedIn = checkNotNull(mine).copy(checkedInAt = time)
            state.copy(registrations = state.registrations + (eventId to checkedIn))
        }
    }

    override suspend fun recordOutcome(eventId: String, outcome: EventOutcome) {
        data.update { state ->
            val event = state.events.first { it.id == eventId }
            event.validateOutcome(outcome, clock.instant())
            state.replace(event.copy(outcome = outcome))
        }
    }
}
