package my.edu.um.waterwatch.events

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import my.edu.um.waterwatch.core.model.Event
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.core.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class EventRepositoryTest {
    private val now = Instant.parse("2026-05-01T02:00:00Z")
    private val repository = DemoEventRepository(Clock.fixed(now, ZoneOffset.UTC))
    private val event = Event(
        "sample", "Lakeside clean-up", EventType.CLEANUP, "demo-a",
        now.plusSeconds(600), now.plusSeconds(4200), 1,
    )

    @Test
    fun `registration and cancellation change both the count and the personal record`() = runBlocking {
        val id = repository.create(event)
        repository.register(id)
        assertTrue(runCatching { repository.register(id) }.isFailure)
        val joined = repository.observe().first()
        assertEquals(1, joined.events.single { it.id == id }.registeredCount)
        assertEquals(joined.uid, joined.registrations.getValue(id).uid)
        repository.cancel(id)
        val left = repository.observe().first()
        assertFalse(id in left.registrations)
        assertEquals(0, left.events.single { it.id == id }.registeredCount)
    }

    @Test
    fun `registration closes at capacity or at start time`() {
        assertThrows(IllegalStateException::class.java) {
            event.copy(registeredCount = 1).requireRegistrationOpen(false, now)
        }
        assertThrows(IllegalStateException::class.java) {
            event.requireRegistrationOpen(false, event.start)
        }
    }

    @Test
    fun `check-in requires registration and the right code and cannot be repeated or cancelled`() = runBlocking {
        val id = repository.create(event)
        val code = repository.qrCode(id)
        assertTrue(runCatching { repository.checkIn(id, code) }.isFailure)
        repository.register(id)
        assertTrue(runCatching { repository.checkIn(id, "wrong") }.isFailure)
        assertNull(repository.observe().first().registrations.getValue(id).checkedInAt)
        repository.checkIn(id, code)
        val checked = repository.observe().first().registrations.getValue(id)
        assertEquals(now, checked.checkedInAt)
        assertNull(checked.checkInCode)
        assertTrue(runCatching { repository.checkIn(id, code) }.isFailure)
        assertTrue(runCatching { repository.cancel(id) }.isFailure)
    }

    @Test
    fun `two unconfigured devices can use the same sample QR with independent attendance`() = runBlocking {
        val organiser = DemoEventRepository(Clock.fixed(now, ZoneOffset.UTC))
        val id = "demo-cleanup"
        repository.register(id)
        repository.checkIn(id, organiser.qrCode(id))
        assertEquals(now, repository.observe().first().registrations.getValue(id).checkedInAt)
        assertFalse(id in organiser.observe().first().registrations)
    }

    @Test
    fun `one hour grace period is inclusive but cannot cross campus midnight`() {
        assertFalse(event.canCheckIn(event.start.minusSeconds(3601)))
        assertTrue(event.canCheckIn(event.start.minusSeconds(3600)))
        assertTrue(event.canCheckIn(event.end.plusSeconds(3600)))
        assertFalse(event.canCheckIn(event.end.plusSeconds(3601)))
        val midnight = Instant.parse("2026-05-01T16:00:00Z")
        val lateEvent = event.copy(start = midnight.minusSeconds(3600), end = midnight.minusSeconds(60))
        assertFalse(lateEvent.canCheckIn(midnight))
        val earlyEvent = event.copy(start = midnight, end = midnight.plusSeconds(600))
        assertFalse(earlyEvent.canCheckIn(midnight.minusSeconds(1)))
    }

    @Test
    fun `only finished events accept valid results and edits replace previous totals`() = runBlocking {
        val result = EventOutcome(3, 4.5, litterKg = 12.0, bags = 2)
        val upcoming = repository.create(event)
        assertTrue(runCatching { repository.recordOutcome(upcoming, result) }.isFailure)
        val past = event.copy(start = now.minusSeconds(3600), end = now)
        val first = repository.create(past)
        val second = repository.create(past.copy(type = EventType.MONITORING))
        val other = repository.create(past.copy(siteId = "demo-b"))
        assertTrue(runCatching { repository.recordOutcome(first, result.copy(hours = Double.NaN)) }.isFailure)
        assertTrue(runCatching { repository.recordOutcome(first, result.copy(bags = -1)) }.isFailure)
        repository.recordOutcome(first, result)
        repository.recordOutcome(first, result.copy(bags = 4))
        repository.recordOutcome(second, EventOutcome(2, 1.0))
        repository.recordOutcome(other, result)
        assertEquals(EventOutcome(5, 5.5, 12.0, 4), repository.observe().first().siteTotals("demo-a"))
    }

    @Test
    fun `a new event needs a title, a site, places and an end after its start`() {
        listOf(
            event.copy(title = "  "), event.copy(title = "x".repeat(201)), event.copy(siteId = ""),
            event.copy(capacity = 0), event.copy(end = event.start),
        ).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { invalid.asNew("id", demo = false) }
        }
        val draft = event.copy(title = " Talk ", registeredCount = 9, outcome = EventOutcome(1, 1.0))
        assertEquals(
            event.copy(id = "id", title = "Talk", registeredCount = 0, outcome = null, demo = false),
            draft.asNew("id", demo = false),
        )
    }

    @Test
    fun `clean-ups, monitoring sessions and talks all appear in the list once created`() = runBlocking {
        val ids = EventType.entries.associateWith { repository.create(event.copy(type = it)) }
        val listed = repository.observe().first().events.associateBy { it.id }
        ids.forEach { (type, id) -> assertEquals(type, listed.getValue(id).type) }
    }
}
