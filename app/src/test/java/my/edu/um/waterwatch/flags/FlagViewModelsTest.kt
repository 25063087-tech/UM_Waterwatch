package my.edu.um.waterwatch.flags

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import my.edu.um.waterwatch.core.data.AdminWrite
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.model.FlagReason
import my.edu.um.waterwatch.core.model.FlagStatus
import my.edu.um.waterwatch.core.model.ObservationFlag
import my.edu.um.waterwatch.core.model.SchemaFixtures
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.sites.SiteRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** FR6.2: the member's form and the admin's review list. */
@OptIn(ExperimentalCoroutinesApi::class)
class FlagViewModelsTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val review = FlagReview(
        "obs-0001", SchemaFixtures.observation, listOf(ObservationFlag("obs-0001", "ali", FlagReason.INCORRECT)),
    )

    @Test
    fun `a flag is sent once with its reason and note`() {
        val repository = FakeFlags().apply { gate = CompletableDeferred() }
        val vm = FlagObservationViewModel(repository)
        vm.open("obs-0001")
        vm.send() // No reason yet.
        assertTrue(repository.sent.isEmpty())
        vm.choose(FlagReason.WRONG_PLACE)
        vm.write("By the road")
        vm.send()
        vm.send() // A second tap while the first is on its way.
        vm.close() // Cannot be closed while sending.
        assertTrue(vm.uiState.value.form!!.sending)
        repository.gate!!.complete(Unit)
        assertEquals(listOf(Triple("obs-0001", FlagReason.WRONG_PLACE, "By the road")), repository.sent)
        assertEquals(FlagUiState(sent = SaveOutcome.SAVED_TO_SERVER), vm.uiState.value)
    }

    @Test
    fun `an offline flag is reported as waiting, not as sent`() {
        val vm = FlagObservationViewModel(FakeFlags().apply { outcome = SaveOutcome.WAITING_TO_SYNC })
        vm.open("obs-0001")
        vm.choose(FlagReason.INCORRECT)
        vm.send()
        assertEquals(SaveOutcome.WAITING_TO_SYNC, vm.uiState.value.sent)
    }

    @Test
    fun `a refused flag keeps the form so it can be sent again`() {
        val repository = FakeFlags().apply { fail = true }
        val vm = FlagObservationViewModel(repository)
        vm.open("obs-0001")
        vm.choose(FlagReason.INCORRECT)
        vm.write("note")
        vm.send()
        val form = vm.uiState.value.form!!
        assertTrue(form.failed && form.canSend)
        assertEquals("note", form.note)
        assertNull(vm.uiState.value.sent)
    }

    @Test
    fun `an observation the user already flagged cannot be flagged again`() = runTest {
        val vm = FlagObservationViewModel(FakeFlags().apply { mine.value = setOf("obs-0001") })
        vm.flagged.first { it.isNotEmpty() }
        vm.open("obs-0001")
        assertNull(vm.uiState.value.form)
    }

    @Test
    fun `flags that cannot be read do not break the page`() = runTest {
        val vm = FlagObservationViewModel(FakeFlags().apply { fail = true })
        assertEquals(emptySet<String>(), vm.flagged.first())
    }

    @Test
    fun `the admin sees the reviews and site names, live`() {
        val repository = FakeFlags()
        val vm = FlagReviewViewModel(repository, FakeSites())
        assertEquals(emptyList<FlagReview>(), vm.uiState.value.reviews)
        repository.reviews.value = listOf(review)
        assertEquals(listOf(review), vm.uiState.value.reviews)
        assertEquals("Jetty", vm.uiState.value.siteNames["tv-boathouse"])
    }

    @Test
    fun `a list that cannot be loaded says so and can be retried`() {
        val repository = FakeFlags().apply { fail = true }
        val vm = FlagReviewViewModel(repository, FakeSites())
        assertTrue(vm.uiState.value.failed)
        repository.fail = false
        vm.reload()
        assertFalse(vm.uiState.value.failed)
        assertEquals(emptyList<FlagReview>(), vm.uiState.value.reviews)
    }

    @Test
    fun `a decision is sent once and its result shown`() {
        val repository = FakeFlags().apply { gate = CompletableDeferred(); write = AdminWrite.CHANGED }
        val vm = FlagReviewViewModel(repository, FakeSites())
        vm.decide(review, FlagStatus.UPHELD, "Agreed")
        vm.decide(review, FlagStatus.DISMISSED, "") // While the first is on its way.
        assertTrue(vm.uiState.value.busy)
        repository.gate!!.complete(Unit)
        assertEquals(listOf(FlagStatus.UPHELD to "Agreed"), repository.decisions)
        assertEquals(AdminWrite.CHANGED, vm.uiState.value.result)
        assertFalse(vm.uiState.value.busy)
    }

    @Test
    fun `a decision that is not offered is ignored`() {
        val repository = FakeFlags()
        FlagReviewViewModel(repository, FakeSites()).decide(review, FlagStatus.OPEN, "")
        assertTrue(repository.decisions.isEmpty())
    }

    private class FakeSites : SiteRepository {
        override suspend fun getSites() =
            listOf(ObservationSite("tv-boathouse", "Jetty", SchemaFixtures.boathouse))
    }

    private class FakeFlags : ObservationFlagRepository {
        val mine = MutableStateFlow(emptySet<String>())
        val reviews = MutableStateFlow(emptyList<FlagReview>())
        val sent = mutableListOf<Triple<String, FlagReason, String>>()
        val decisions = mutableListOf<Pair<FlagStatus, String>>()
        var outcome = SaveOutcome.SAVED_TO_SERVER
        var write = AdminWrite.SAVED
        var fail = false
        var gate: CompletableDeferred<Unit>? = null

        override fun observeMine(): Flow<Set<String>> = if (fail) flow { error("refused") } else mine

        override suspend fun flag(observationId: String, reason: FlagReason, note: String): SaveOutcome {
            if (fail) error("refused")
            sent += Triple(observationId, reason, note)
            gate?.await()
            return outcome
        }

        override fun observeReviews(): Flow<List<FlagReview>> = if (fail) flow { error("refused") } else reviews

        override suspend fun decide(review: FlagReview, decision: FlagStatus, note: String): AdminWrite {
            decisions += decision to note
            gate?.await()
            return write
        }
    }
}
