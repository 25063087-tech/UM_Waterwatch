package my.edu.um.waterwatch.profile

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.sites.SiteRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PersonalActivityViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val sites = FakeSiteRepository(
        listOf(
            ObservationSite("site-a", "Test site A", Coordinates(0.0, 0.0)),
            ObservationSite("site-b", "Test site B", Coordinates(0.0, 0.0)),
        ),
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Collects uiState as the screen would, so WhileSubscribed starts. */
    private fun TestScope.subscribe(viewModel: PersonalActivityViewModel) {
        backgroundScope.launch(dispatcher) { viewModel.uiState.collect {} }
    }

    private fun ready(viewModel: PersonalActivityViewModel): PersonalActivityContent =
        (viewModel.uiState.value as PersonalActivityUiState.Ready).content

    @Test
    fun `starts in loading until activity arrives`() = runTest(dispatcher) {
        val gate = CompletableDeferred<PersonalActivity>()
        val viewModel = PersonalActivityViewModel(
            FakeActivityRepository(flow { emit(gate.await()) }),
            sites,
        )
        subscribe(viewModel)
        advanceUntilIdle()

        assertSame(PersonalActivityUiState.Loading, viewModel.uiState.value)

        gate.complete(PersonalActivity(emptyList(), emptyList(), null))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is PersonalActivityUiState.Ready)
    }

    @Test
    fun `empty activity shows empty history, zero counts, unavailable clean-ups and no profile`() = runTest(dispatcher) {
        val viewModel = PersonalActivityViewModel(
            FakeActivityRepository(MutableStateFlow(PersonalActivity(emptyList(), emptyList(), null))),
            sites,
        )
        subscribe(viewModel)
        advanceUntilIdle()

        val content = ready(viewModel)
        assertSame(ProfileState.NotSignedIn, content.profile)
        assertEquals(ActivityStats(0, 0, null), content.stats)
        assertTrue(content.observationHistory.isEmpty())
        assertTrue(content.wildlifeHistory.isEmpty())
    }

    @Test
    fun `history is newest first with site names resolved`() = runTest(dispatcher) {
        val activity = PersonalActivity(
            observations = listOf(
                observation("old", "site-a", 100),
                observation("newest", "site-b", 300, photoUri = "content://photo"),
                observation("middle", "site-a", 200),
            ),
            wildlifeSightings = listOf(sighting("w-old", "site-a", 50), sighting("w-new", "site-b", 500)),
            cleanUpsJoined = null,
        )
        val viewModel = PersonalActivityViewModel(FakeActivityRepository(MutableStateFlow(activity)), sites)
        subscribe(viewModel)
        advanceUntilIdle()

        val content = ready(viewModel)
        assertEquals(listOf("newest", "middle", "old"), content.observationHistory.map { it.localId })
        assertEquals("Test site B", content.observationHistory.first().siteName)
        assertEquals("content://photo", content.observationHistory.first().photoUri)
        assertEquals(listOf("w-new", "w-old"), content.wildlifeHistory.map { it.localId })
        assertEquals(ActivityStats(observationCount = 3, uniqueSitesVisited = 2, cleanUpsJoined = null), content.stats)
    }

    @Test
    fun `updates when a new observation is stored`() = runTest(dispatcher) {
        val source = MutableStateFlow(PersonalActivity(emptyList(), emptyList(), null))
        val viewModel = PersonalActivityViewModel(FakeActivityRepository(source), sites)
        subscribe(viewModel)
        advanceUntilIdle()

        source.value = PersonalActivity(listOf(observation("1", "site-a", 1)), emptyList(), null)
        advanceUntilIdle()

        assertEquals(1, ready(viewModel).stats.observationCount)
        assertEquals(1, ready(viewModel).stats.uniqueSitesVisited)
    }

    @Test
    fun `unknown site id shows no name instead of an invented one`() = runTest(dispatcher) {
        val activity = PersonalActivity(listOf(observation("1", "removed-site", 1)), emptyList(), null)
        val viewModel = PersonalActivityViewModel(FakeActivityRepository(MutableStateFlow(activity)), sites)
        subscribe(viewModel)
        advanceUntilIdle()

        assertNull(ready(viewModel).observationHistory.single().siteName)
    }

    @Test
    fun `site list failure still shows history`() = runTest(dispatcher) {
        val activity = PersonalActivity(listOf(observation("1", "site-a", 1)), emptyList(), null)
        val viewModel = PersonalActivityViewModel(
            FakeActivityRepository(MutableStateFlow(activity)),
            FakeSiteRepository(failure = IllegalStateException("offline")),
        )
        subscribe(viewModel)
        advanceUntilIdle()

        val item = ready(viewModel).observationHistory.single()
        assertEquals("1", item.localId)
        assertNull(item.siteName)
    }

    @Test
    fun `activity failure shows error and retry recovers`() = runTest(dispatcher) {
        val repository = FakeActivityRepository(flow { throw IllegalStateException("broken") })
        val viewModel = PersonalActivityViewModel(repository, sites)
        subscribe(viewModel)
        advanceUntilIdle()

        assertSame(PersonalActivityUiState.Error, viewModel.uiState.value)

        repository.source = MutableStateFlow(PersonalActivity(emptyList(), emptyList(), null))
        viewModel.retry()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is PersonalActivityUiState.Ready)
    }
}

private class FakeActivityRepository(var source: Flow<PersonalActivity>) : PersonalActivityRepository {
    override fun observeActivity(): Flow<PersonalActivity> = source
}

private class FakeSiteRepository(
    private val sites: List<ObservationSite> = emptyList(),
    private val failure: Exception? = null,
) : SiteRepository {
    override suspend fun getSites(): List<ObservationSite> {
        failure?.let { throw it }
        return sites
    }
}
