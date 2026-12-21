package my.edu.um.waterwatch.events

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.sites.DemoSiteRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class EventsViewModelTest {
    private val time = Clock.fixed(Instant.parse("2026-12-21T05:30:00Z"), ZoneOffset.UTC)
    private lateinit var vm: EventsViewModel
    private val data get() = checkNotNull(vm.uiState.value.data)

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = EventsViewModel(DemoEventRepository(time), DemoSiteRepository(), time)
    }

    @After fun tearDown() {
        vm.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test fun aWrongDemoCodeAllowsRetryWithTheCorrectCode() {
        val id = "demo-cleanup"
        vm.register(id)
        vm.checkIn(id, "waterwatch-demo/demo-talk")
        assertEquals(R.string.event_checkin_error, vm.uiState.value.message)
        assertNull(data.registrations.getValue(id).checkedInAt)
        assertFalse(vm.uiState.value.busy)
        vm.checkIn(id, "waterwatch-demo/demo-cleanup")
        assertEquals(R.string.event_checked_in, vm.uiState.value.message)
        assertEquals(time.instant(), data.registrations.getValue(id).checkedInAt)
    }

    @Test fun editsToAnOutcomeReplaceThePreviousContributionAtThisSite() {
        val past = data.events.single { it.end < time.instant() }
        vm.edit(EventEditor.Outcome(past.id))
        vm.record(past.id, EventOutcome(participants = 8, hours = 5.0))
        assertNull(vm.uiState.value.editor)
        vm.edit(EventEditor.Outcome(past.id))
        vm.record(past.id, EventOutcome(participants = 7, hours = 4.5))
        assertEquals(7, data.siteTotals(past.siteId).participants)
        assertEquals(4.5, data.siteTotals(past.siteId).hours, 0.0)
    }

    @Test fun anInvalidCreateKeepsTheFormOpenAndAddsNothing() {
        val original = data.events
        vm.edit(EventEditor.Create)
        vm.create(original.first().copy(capacity = 0))
        assertEquals(original, data.events)
        assertEquals(EventEditor.Create, vm.uiState.value.editor)
        assertEquals(R.string.event_write_error, vm.uiState.value.message)
        assertFalse(vm.uiState.value.busy)
    }
}
