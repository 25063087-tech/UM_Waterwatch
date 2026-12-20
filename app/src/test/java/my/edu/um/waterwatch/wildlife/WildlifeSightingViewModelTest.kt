package my.edu.um.waterwatch.wildlife

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.photos.FakePhotoStore
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.PI

@OptIn(ExperimentalCoroutinesApi::class)
class WildlifeSightingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val fixedNow = Instant.parse("2026-12-13T02:30:00Z")
    private val clock = Clock.fixed(fixedNow, ZoneOffset.UTC)

    private val origin = Coordinates(0.0, 0.0)
    private val nearSite = siteNorthOf("near", metres = 40.0)
    private val farSite = siteNorthOf("far", metres = 450.0)

    private val onSite = SharedLocation.Located(nearSite, origin, 40.0)
    private val offSite = SharedLocation.Located(farSite, origin, 450.0)
    private val sightings = FakeSightingRepository()
    private val photos = FakePhotoStore()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** A view model whose location was imported from an observation page within 100 m. */
    private fun viewModel(location: SharedLocation = onSite) =
        WildlifeSightingViewModel(sightings, photos, clock).apply { onSharedLocationChanged(location) }

    // Species selection

    @Test
    fun selectingSpecies_replacesPreviousChoice_unknownIdIsIgnored() {
        val vm = viewModel()
        vm.onSpeciesSelected("demo_bird")
        vm.onSpeciesSelected("demo_turtle")
        assertEquals("demo_turtle", vm.uiState.value.form.speciesId)

        vm.onSpeciesSelected("invented_species")
        assertEquals("demo_turtle", vm.uiState.value.form.speciesId)
    }

    @Test
    fun withoutSpecies_submitIsBlocked() = runTest(dispatcher) {
        val vm = viewModel()
        assertFalse(vm.uiState.value.canSubmit)

        vm.submit()
        advanceUntilIdle()

        assertEquals(0, sightings.calls)
        assertEquals(WildlifeSubmissionState.Idle, vm.uiState.value.submission)
    }

    // Count

    @Test
    fun count_defaultsToOne() {
        assertEquals("1", viewModel().uiState.value.form.countText)
    }

    @Test
    fun invalidCount_blocksSubmission() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onSpeciesSelected("demo_fish")

        listOf("", "0", "000").forEach { text ->
            vm.onCountChanged(text)
            assertFalse("count \"$text\" should block", vm.uiState.value.canSubmit)
            assertTrue(WildlifeField.Count in vm.uiState.value.form.missingFields)
        }
        vm.submit()
        advanceUntilIdle()
        assertEquals(0, sightings.calls)
    }

    @Test
    fun countInput_dropsNonDigits_soNegativeAndDecimalCannotBeEntered() {
        val vm = viewModel()
        vm.onCountChanged("-5")
        assertEquals("5", vm.uiState.value.form.countText)
        vm.onCountChanged("2.5")
        assertEquals("25", vm.uiState.value.form.countText)
        vm.onCountChanged("123456")
        assertEquals("1234", vm.uiState.value.form.countText)
    }

    @Test
    fun stepper_staysWithinRange_andRecoversFromInvalidText() {
        val vm = viewModel()
        vm.onCountDecremented()
        assertEquals("1", vm.uiState.value.form.countText)
        vm.onCountIncremented()
        vm.onCountIncremented()
        assertEquals("3", vm.uiState.value.form.countText)

        vm.onCountChanged("9999")
        vm.onCountIncremented()
        assertEquals("9999", vm.uiState.value.form.countText)

        vm.onCountChanged("")
        vm.onCountIncremented()
        assertEquals("1", vm.uiState.value.form.countText)
    }

    // Photo

    @Test
    fun photo_isOptional_pickReplaceCancelAndRemove() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onSpeciesSelected("demo_frog")
        assertTrue(vm.uiState.value.canSubmit)
        val first = FakePhotoStore.keptLinkFor("content://photo/1")
        val second = FakePhotoStore.keptLinkFor("content://photo/2")

        vm.onPhotoPicked("content://photo/1")
        advanceUntilIdle()
        vm.onPhotoPicked("content://photo/2")
        advanceUntilIdle()
        assertEquals(second, vm.uiState.value.form.photoUri)

        vm.onPhotoPicked(null) // Picker cancelled.
        assertEquals(second, vm.uiState.value.form.photoUri)

        vm.onPhotoRemoved()
        advanceUntilIdle()
        assertNull(vm.uiState.value.form.photoUri)
        assertTrue(vm.uiState.value.canSubmit)
        // The replaced and the removed copy are both deleted from app storage.
        assertEquals(listOf(first, second), photos.discarded)
    }

    // Location shared with the observation page

    @Test
    fun beforeAnyLocationIsImported_submitIsBlocked() {
        val vm = WildlifeSightingViewModel(sightings, photos, clock)
        vm.onSpeciesSelected("demo_bird")
        assertEquals(SharedLocation.Locating, vm.uiState.value.location)
        assertFalse(vm.uiState.value.canSubmit)
    }

    @Test
    fun missingObservationLocation_blocksSubmission() = runTest(dispatcher) {
        val vm = viewModel(SharedLocation.Missing)
        vm.onSpeciesSelected("demo_bird")

        assertFalse(vm.uiState.value.canSubmit)
        vm.submit()
        advanceUntilIdle()
        assertEquals(0, sightings.calls)
    }

    @Test
    fun verifiedObservationLocation_isUsedAsIs_andPassesVerification() = runTest(dispatcher) {
        val vm = viewModel(onSite)
        vm.onSpeciesSelected("demo_bird")
        vm.submit()
        advanceUntilIdle()

        val attached = sightings.submitted.single().location
        assertEquals("near", attached.siteId)
        assertEquals(origin, attached.userLocation)
        assertEquals(40.0, attached.distanceFromSiteM, 0.0)
        assertFalse(attached.offSiteFlag)
        assertFalse((vm.uiState.value.submission as WildlifeSubmissionState.Success).receipt.offSite)
    }

    @Test
    fun offSiteObservationLocation_isAllowedButFlagged() = runTest(dispatcher) {
        val vm = viewModel(offSite)
        vm.onSpeciesSelected("demo_bird")
        assertTrue(vm.uiState.value.canSubmit)
        vm.submit()
        advanceUntilIdle()

        assertTrue(sightings.submitted.single().location.offSiteFlag)
        assertTrue((vm.uiState.value.submission as WildlifeSubmissionState.Success).receipt.offSite)
    }

    @Test
    fun locationChangedOnObservationPage_isFollowed() = runTest(dispatcher) {
        val vm = viewModel(SharedLocation.Missing)
        vm.onSpeciesSelected("demo_bird")
        vm.onSharedLocationChanged(offSite)
        vm.submit()
        advanceUntilIdle()

        assertEquals("far", sightings.submitted.single().location.siteId)
    }

    // Submission

    @Test
    fun successfulSubmit_buildsSighting_showsReceipt_andResetsForm() = runTest(dispatcher) {
        val vm = viewModel(offSite)
        vm.onSpeciesSelected("demo_turtle")
        vm.onCountChanged("3")
        vm.onPhotoPicked("content://photo/9")
        advanceUntilIdle()

        vm.submit()
        assertTrue(vm.uiState.value.isSubmitting)
        advanceUntilIdle()

        val sighting = sightings.submitted.single()
        assertEquals("demo_turtle", sighting.speciesId)
        assertEquals(3, sighting.count)
        assertEquals(FakePhotoStore.keptLinkFor("content://photo/9"), sighting.photoUri)
        assertEquals(fixedNow, sighting.deviceTime)
        val attached = sighting.location
        assertEquals("far", attached.siteId)
        assertEquals(origin, attached.userLocation)
        assertEquals(450.0, attached.distanceFromSiteM, 0.5)
        assertTrue(attached.offSiteFlag)

        val state = vm.uiState.value
        val receipt = (state.submission as WildlifeSubmissionState.Success).receipt
        assertEquals(R.string.species_demo_turtle, receipt.speciesNameRes)
        assertEquals(3, receipt.count)
        assertEquals("Site far", receipt.siteName)
        assertTrue(receipt.offSite)
        assertEquals(WildlifeSightingForm(), state.form)
        assertEquals(offSite, state.location) // Location is kept for the next sighting.

        vm.onSubmissionMessageDismissed()
        assertEquals(WildlifeSubmissionState.Idle, vm.uiState.value.submission)
    }

    @Test
    fun receipt_saysWhereTheSightingEndedUp() = runTest(dispatcher) {
        SaveOutcome.entries.forEach { expected ->
            sightings.outcome = expected
            val vm = viewModel(onSite)
            vm.onSpeciesSelected("demo_frog")

            vm.submit()
            advanceUntilIdle()

            val receipt = (vm.uiState.value.submission as WildlifeSubmissionState.Success).receipt
            assertEquals(expected, receipt.outcome)
        }
    }

    @Test
    fun repeatedTaps_submitOnce_andFormIsLockedWhileSubmitting() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        sightings.gate = gate
        val vm = viewModel()
        vm.onSpeciesSelected("demo_snake")

        vm.submit()
        vm.submit()
        vm.submit()
        runCurrent()

        assertTrue(vm.uiState.value.isSubmitting)
        assertFalse(vm.uiState.value.canSubmit)
        vm.onSpeciesSelected("demo_bird")
        vm.onCountChanged("8")
        vm.onPhotoPicked("content://photo/x")
        assertEquals("demo_snake", vm.uiState.value.form.speciesId)
        assertEquals("1", vm.uiState.value.form.countText)
        assertNull(vm.uiState.value.form.photoUri)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, sightings.calls)
        assertEquals(1, sightings.submitted.size)
    }

    @Test
    fun failedSubmit_keepsForm_andRetryReusesTheSameId() = runTest(dispatcher) {
        sightings.failure = IllegalStateException("offline")
        val vm = viewModel()
        vm.onSpeciesSelected("demo_insect")
        vm.onCountChanged("12")

        vm.submit()
        advanceUntilIdle()

        assertEquals(WildlifeSubmissionState.Failed, vm.uiState.value.submission)
        assertEquals("demo_insect", vm.uiState.value.form.speciesId)
        assertEquals("12", vm.uiState.value.form.countText)
        assertTrue(vm.uiState.value.canSubmit)
        val failedId = sightings.attemptedIds.single()

        sightings.failure = null
        vm.submit()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.submission is WildlifeSubmissionState.Success)
        assertEquals(failedId, sightings.submitted.single().localId)
    }

    @Test
    fun locationChangeWhileSubmitting_doesNotAlterTheSighting() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        sightings.gate = gate
        val vm = viewModel(onSite)
        vm.onSpeciesSelected("demo_bird")
        vm.submit()
        runCurrent()

        vm.onSharedLocationChanged(offSite)
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals("near", sightings.submitted.single().location.siteId)
        assertEquals(onSite, vm.uiState.value.location)
    }

    @Test
    fun changingTheFormAfterFailure_getsANewId() = runTest(dispatcher) {
        sightings.failure = IllegalStateException("offline")
        val vm = viewModel()
        vm.onSpeciesSelected("demo_insect")
        vm.submit()
        advanceUntilIdle()

        vm.onCountChanged("4")
        sightings.failure = null
        vm.submit()
        advanceUntilIdle()

        assertNotEquals(sightings.attemptedIds[0], sightings.attemptedIds[1])
    }

    @Test
    fun nextSubmissionAfterSuccess_getsANewId() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onSpeciesSelected("demo_bird")
        vm.submit()
        advanceUntilIdle()
        vm.onSubmissionMessageDismissed()
        vm.onSpeciesSelected("demo_bird")
        vm.submit()
        advanceUntilIdle()

        assertEquals(2, sightings.submitted.map { it.localId }.toSet().size)
    }
}

private const val METRES_PER_DEGREE_LAT = 6_371_000.0 * PI / 180

private fun siteNorthOf(id: String, metres: Double) = ObservationSite(
    id = id,
    name = "Site $id",
    position = Coordinates(metres / METRES_PER_DEGREE_LAT, 0.0),
)

private class FakeSightingRepository : WildlifeSightingRepository {
    val submitted = mutableListOf<WildlifeSighting>()
    val attemptedIds = mutableListOf<String>()
    var calls = 0
    var failure: Exception? = null
    var gate: CompletableDeferred<Unit>? = null
    var outcome = SaveOutcome.SAVED_TO_SERVER

    override suspend fun submit(sighting: WildlifeSighting): SaveOutcome {
        calls++
        attemptedIds += sighting.localId
        gate?.await()
        failure?.let { throw it }
        submitted += sighting
        return outcome
    }
}
