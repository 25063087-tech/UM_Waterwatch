package my.edu.um.waterwatch.observe

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.location.LocationProvider
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.photos.FakePhotoStore
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Observation
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.sites.SiteRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.PI

@OptIn(ExperimentalCoroutinesApi::class)
class ObservationViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val fixedNow = Instant.parse("2026-12-13T02:30:00Z")
    private val clock = Clock.fixed(fixedNow, ZoneOffset.UTC)

    private val origin = Coordinates(0.0, 0.0)
    private val nearSite = siteNorthOf("near", metres = 40.0)
    private val farSite = siteNorthOf("far", metres = 450.0)

    private val location = FakeLocationProvider(origin)
    private val sites = FakeSiteRepository(listOf(farSite, nearSite))
    private val observations = FakeObservationRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val photos = FakePhotoStore()

    private fun viewModel() = ObservationViewModel(location, sites, observations, photos, clock)

    private fun ObservationViewModel.fillChecklist() {
        onColourSelected(WaterColour.Brown)
        onClaritySelected(WaterClarity.Murky)
        onSmellSelected(WaterSmell.Sewage)
        onLitterSelected(LitterAmount.ALot)
        onOilFilmSelected(Presence.Present)
        onAlgaeSelected(Presence.Absent)
        onDeadFishSelected(Presence.Absent)
    }

    // Location and site selection

    @Test
    fun permissionDenied_showsDeniedState_andBlocksSubmission() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillChecklist()

        vm.onLocationPermissionResult(granted = false)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(LocationStatus.PermissionDenied, state.locationStatus)
        assertNull(state.selectedSite)
        assertFalse(state.canSubmit)
        assertEquals(0, location.calls)
    }

    @Test
    fun grantedButNoFix_isUnavailable_andNoLocationIsInvented() = runTest(dispatcher) {
        location.fix = null
        val vm = viewModel()

        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()

        assertEquals(LocationStatus.Unavailable, vm.uiState.value.locationStatus)
        assertTrue(vm.uiState.value.siteOptions.isEmpty())
        assertFalse(vm.uiState.value.hasLocatedSite)
    }

    @Test
    fun noSites_isSiteNotFound() = runTest(dispatcher) {
        sites.sites = emptyList()
        val vm = viewModel()

        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()

        assertEquals(LocationStatus.SiteNotFound, vm.uiState.value.locationStatus)
        assertNull(vm.uiState.value.selectedSite)
    }

    @Test
    fun siteRepositoryFailure_isSiteNotFound() = runTest(dispatcher) {
        sites.failure = IllegalStateException("offline")
        val vm = viewModel()

        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()

        assertEquals(LocationStatus.SiteNotFound, vm.uiState.value.locationStatus)
    }

    @Test
    fun withFix_preselectsNearestSite_andComputesDistance() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(LocationStatus.Available(origin), state.locationStatus)
        assertEquals("near", state.selectedSite?.site?.id)
        assertEquals(40.0, state.selectedSite!!.distanceM, 0.5)
        assertFalse(state.selectedSite!!.isOffSite)
    }

    @Test
    fun retryAfterDenial_recoversWhenPermissionIsGranted() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = false)
        advanceUntilIdle()

        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.hasLocatedSite)
    }

    @Test
    fun selectingAnotherSite_updatesDistanceAndOffSiteStatus_unknownIdIsIgnored() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()

        vm.onSiteSelected("far")
        assertEquals(450.0, vm.uiState.value.selectedSite!!.distanceM, 0.5)
        assertTrue(vm.uiState.value.selectedSite!!.isOffSite)

        vm.onSiteSelected("does-not-exist")
        assertEquals("far", vm.uiState.value.selectedSite!!.site.id)
    }

    @Test
    fun refresh_keepsTheUsersSiteChoice() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.onSiteSelected("far")

        vm.refreshLocation()
        advanceUntilIdle()

        assertEquals("far", vm.uiState.value.selectedSite!!.site.id)
        assertEquals(2, location.calls)
    }

    // Validation

    @Test
    fun missingRequiredFields_blockSubmission() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.onColourSelected(WaterColour.Green)
        vm.onPhotoPicked("content://photo/1")
        vm.onNoteChanged("note")

        assertFalse(vm.uiState.value.canSubmit)
        vm.submit()
        advanceUntilIdle()

        assertTrue(observations.submitted.isEmpty())
        assertEquals(SubmissionState.Idle, vm.uiState.value.submission)
        assertEquals(6, vm.uiState.value.form.missingFields.size)
    }

    @Test
    fun changingASelection_replacesThePreviousValue() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onLitterSelected(LitterAmount.None)
        vm.onLitterSelected(LitterAmount.Some)
        vm.onDeadFishSelected(Presence.Present)
        vm.onDeadFishSelected(Presence.Absent)

        assertEquals(LitterAmount.Some, vm.uiState.value.form.litter)
        assertEquals(Presence.Absent, vm.uiState.value.form.deadFish)
    }

    // Submission

    @Test
    fun submitWithoutPhotoOrNote_storesACompleteObservation() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()

        assertTrue(vm.uiState.value.canSubmit)
        vm.submit()
        assertEquals(SubmissionState.Submitting, vm.uiState.value.submission)
        advanceUntilIdle()

        val stored = observations.submitted.single()
        assertTrue(stored.localId.isNotBlank())
        assertEquals("near", stored.siteId)
        assertEquals(origin, stored.userLocation)
        assertEquals(40.0, stored.distanceFromSiteM, 0.5)
        assertFalse(stored.offSiteFlag)
        assertEquals(fixedNow, stored.deviceTime)
        assertNull(stored.note)
        assertNull(stored.photoUri)
        with(stored.checklist) {
            assertEquals(WaterColour.Brown, colour)
            assertEquals(WaterClarity.Murky, clarity)
            assertEquals(WaterSmell.Sewage, smell)
            assertEquals(LitterAmount.ALot, litter)
            assertEquals(Presence.Present, oilFilm)
            assertEquals(Presence.Absent, algae)
            assertEquals(Presence.Absent, deadFish)
        }
    }

    @Test
    fun submitWithPhotoAndNote_includesThem_noteTrimmed() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()
        vm.onPhotoPicked("content://photo/7")
        advanceUntilIdle()
        vm.onNoteChanged("  Oily sheen near drain  ")

        vm.submit()
        advanceUntilIdle()

        val stored = observations.submitted.single()
        // The app's own copy is stored, not the picker's temporary link.
        assertEquals(FakePhotoStore.keptLinkFor("content://photo/7"), stored.photoUri)
        assertEquals("Oily sheen near drain", stored.note)
    }

    @Test
    fun success_resetsTheForm_keepsLocation_andReportsReceipt() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()
        vm.onPhotoPicked("content://photo/7")
        vm.onNoteChanged("note")

        vm.submit()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(ObservationForm(), state.form)
        assertTrue(state.hasLocatedSite)
        val success = state.submission as SubmissionState.Success
        assertEquals(observations.submitted.single().localId, success.receipt.localId)
        assertEquals(nearSite.name, success.receipt.siteName)
        assertFalse(success.receipt.offSite)

        vm.onSubmissionMessageDismissed()
        assertEquals(SubmissionState.Idle, vm.uiState.value.submission)
        assertFalse(vm.uiState.value.canSubmit)
    }

    @Test
    fun eachSuccessfulSubmission_isANewRecordWithItsOwnLocalId() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()

        repeat(3) {
            vm.fillChecklist()
            vm.submit()
            advanceUntilIdle()
        }

        assertEquals(3, observations.submitted.map { it.localId }.toSet().size)
    }

    @Test
    fun repeatedTaps_whileSubmitting_submitOnce_andFormIsLocked() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        observations.gate = gate
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()

        vm.submit()
        vm.submit()
        advanceUntilIdle()
        vm.submit()
        vm.onColourSelected(WaterColour.Clear)
        assertFalse(vm.uiState.value.canSubmit)
        assertEquals(WaterColour.Brown, vm.uiState.value.form.colour)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, observations.calls)
        assertTrue(vm.uiState.value.submission is SubmissionState.Success)
    }

    @Test
    fun repositoryFailure_keepsTheForm_andAllowsRetry() = runTest(dispatcher) {
        observations.failure = IllegalStateException("network")
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()

        vm.submit()
        advanceUntilIdle()

        assertEquals(SubmissionState.Failed, vm.uiState.value.submission)
        assertEquals(WaterColour.Brown, vm.uiState.value.form.colour)
        assertTrue(vm.uiState.value.canSubmit)

        observations.failure = null
        vm.submit()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.submission is SubmissionState.Success)
        assertEquals(1, observations.submitted.size)
    }

    // NFR2: say whether the server has the report

    @Test
    fun receipt_saysTheServerHasIt_whenTheServerConfirmed() = runTest(dispatcher) {
        assertEquals(SaveOutcome.SAVED_TO_SERVER, submitOnceAndGetReceipt().outcome)
    }

    @Test
    fun receipt_saysWaitingToSync_whenTheWriteIsOnlyQueuedOnThePhone() = runTest(dispatcher) {
        observations.outcome = SaveOutcome.WAITING_TO_SYNC

        assertEquals(SaveOutcome.WAITING_TO_SYNC, submitOnceAndGetReceipt().outcome)
    }

    @Test
    fun receipt_saysDemoOnly_inDemoMode() = runTest(dispatcher) {
        observations.outcome = SaveOutcome.DEMO_ONLY

        assertEquals(SaveOutcome.DEMO_ONLY, submitOnceAndGetReceipt().outcome)
    }

    private fun TestScope.submitOnceAndGetReceipt(): SubmissionReceipt {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()
        vm.submit()
        advanceUntilIdle()
        return (vm.uiState.value.submission as SubmissionState.Success).receipt
    }

    // NFR2: a retry must never create a second record

    @Test
    fun retryAfterFailure_withNoChanges_resendsTheSameIdAndDeviceTime() = runTest(dispatcher) {
        val clock = MutableClock(fixedNow)
        observations.failure = IllegalStateException("network")
        val vm = ObservationViewModel(location, sites, observations, photos, clock)
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()

        vm.submit()
        advanceUntilIdle()
        clock.now = fixedNow.plusSeconds(90)
        observations.failure = null
        vm.submit()
        advanceUntilIdle()

        assertEquals(2, observations.attempts.size)
        assertEquals(observations.attempts[0], observations.attempts[1])
        assertEquals(fixedNow, observations.submitted.single().deviceTime)
    }

    @Test
    fun retryAfterFailure_afterChangingAnAnswer_isANewRecord() = runTest(dispatcher) {
        observations.failure = IllegalStateException("network")
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()
        vm.submit()
        advanceUntilIdle()

        vm.onColourSelected(WaterColour.Green)
        observations.failure = null
        vm.submit()
        advanceUntilIdle()

        val (failed, sent) = observations.attempts
        assertTrue(failed.localId != sent.localId)
        assertEquals(WaterColour.Green, sent.checklist.colour)
    }

    @Test
    fun retryAfterFailure_afterChangingTheSite_isANewRecord() = runTest(dispatcher) {
        observations.failure = IllegalStateException("network")
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()
        vm.submit()
        advanceUntilIdle()

        vm.onSiteSelected("far")
        observations.failure = null
        vm.submit()
        advanceUntilIdle()

        val (failed, sent) = observations.attempts
        assertTrue(failed.localId != sent.localId)
        assertEquals("far", sent.siteId)
    }

    @Test
    fun afterASuccessfulRetry_theNextObservationGetsANewId() = runTest(dispatcher) {
        observations.failure = IllegalStateException("network")
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()
        vm.submit()
        advanceUntilIdle()
        observations.failure = null
        vm.submit()
        advanceUntilIdle()

        vm.fillChecklist()
        vm.submit()
        advanceUntilIdle()

        assertEquals(2, observations.submitted.map { it.localId }.toSet().size)
    }

    // Off-site boundary through the whole flow

    @Test
    fun observationJustInsideOneHundredMetres_isOnSite() = runTest(dispatcher) {
        val stored = submitAgainstSiteAt(metres = 99.9)

        assertTrue(stored.distanceFromSiteM <= 100.0)
        assertFalse(stored.offSiteFlag)
    }

    @Test
    fun observationJustBeyondOneHundredMetres_isFlaggedOffSite() = runTest(dispatcher) {
        val stored = submitAgainstSiteAt(metres = 100.1)

        assertTrue(stored.distanceFromSiteM > 100.0)
        assertTrue(stored.offSiteFlag)
    }

    private fun TestScope.submitAgainstSiteAt(metres: Double): Observation {
        sites.sites = listOf(siteNorthOf("only", metres))
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()
        vm.submit()
        advanceUntilIdle()
        return observations.submitted.single()
    }

    // Photo

    @Test
    fun cancellingThePicker_keepsTheCurrentPhoto_andRemoveClearsIt() = runTest(dispatcher) {
        val vm = viewModel()
        val kept = FakePhotoStore.keptLinkFor("content://photo/1")

        vm.onPhotoPicked(null)
        assertNull(vm.uiState.value.form.photoUri)

        vm.onPhotoPicked("content://photo/1")
        advanceUntilIdle()
        vm.onPhotoPicked(null)
        assertEquals(kept, vm.uiState.value.form.photoUri)

        vm.onPhotoRemoved()
        advanceUntilIdle()
        assertNull(vm.uiState.value.form.photoUri)
        assertEquals(listOf(kept), photos.discarded)
    }

    @Test
    fun replacingThePhoto_deletesTheOldCopy() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onPhotoPicked("content://photo/1")
        advanceUntilIdle()
        vm.onPhotoPicked("content://photo/2")
        advanceUntilIdle()

        assertEquals(FakePhotoStore.keptLinkFor("content://photo/2"), vm.uiState.value.form.photoUri)
        assertEquals(listOf(FakePhotoStore.keptLinkFor("content://photo/1")), photos.discarded)
    }

    @Test
    fun aPhotoThatCannotBeRead_isNotAttached() = runTest(dispatcher) {
        photos.unreadable += "content://photo/gone"
        val vm = viewModel()

        vm.onPhotoPicked("content://photo/gone")
        advanceUntilIdle()

        assertNull(vm.uiState.value.form.photoUri)
    }

    @Test
    fun aSubmittedPhoto_isKept_forTheUploadQueue() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onLocationPermissionResult(granted = true)
        advanceUntilIdle()
        vm.fillChecklist()
        vm.onPhotoPicked("content://photo/3")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(FakePhotoStore.keptLinkFor("content://photo/3"), observations.submitted.single().photoUri)
        assertTrue(photos.discarded.isEmpty())
        assertNull(vm.uiState.value.form.photoUri) // The next form starts without it.
    }

    @Test
    fun noteIsCappedAtTheMaximumLength() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onNoteChanged("a".repeat(ObservationForm.NOTE_MAX_LENGTH + 50))

        assertEquals(ObservationForm.NOTE_MAX_LENGTH, vm.uiState.value.form.note.length)
    }

    private fun siteNorthOf(id: String, metres: Double): ObservationSite {
        val degrees = metres / 6_371_000.0 * (180.0 / PI)
        return ObservationSite(id = id, name = "Test site $id", position = Coordinates(degrees, 0.0))
    }
}

private class FakeLocationProvider(var fix: Coordinates?) : LocationProvider {
    var calls = 0

    override suspend fun currentLocation(): Coordinates? {
        calls++
        return fix
    }
}

private class FakeSiteRepository(var sites: List<ObservationSite>) : SiteRepository {
    var failure: Exception? = null

    override suspend fun getSites(): List<ObservationSite> {
        failure?.let { throw it }
        return sites
    }
}

private class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneOffset = ZoneOffset.UTC

    override fun withZone(zone: java.time.ZoneId?): Clock = this

    override fun instant(): Instant = now
}

private class FakeObservationRepository : ObservationRepository {
    val submitted = mutableListOf<Observation>()

    /** Every observation handed to [submit], including ones that then failed. */
    val attempts = mutableListOf<Observation>()
    var calls = 0
    var failure: Exception? = null
    var gate: CompletableDeferred<Unit>? = null
    var outcome = SaveOutcome.SAVED_TO_SERVER

    override suspend fun submit(observation: Observation): SaveOutcome {
        calls++
        attempts += observation
        gate?.await()
        failure?.let { throw it }
        submitted += observation
        return outcome
    }
}
