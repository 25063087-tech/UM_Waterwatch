package my.edu.um.waterwatch.observe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import my.edu.um.waterwatch.core.location.LocationProvider
import my.edu.um.waterwatch.core.location.nearestSite
import my.edu.um.waterwatch.core.photos.PhotoStore
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Observation
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.sites.SiteRepository
import java.time.Clock
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/**
 * State holder for the observation flow opened from the Log destination.
 *
 * The screen reports the location permission result through
 * [onLocationPermissionResult]. Everything else, including validation and
 * building the [Observation], happens here.
 */
@HiltViewModel
class ObservationViewModel @Inject constructor(
    private val locationProvider: LocationProvider,
    private val siteRepository: SiteRepository,
    private val observationRepository: ObservationRepository,
    private val photoStore: PhotoStore,
    private val clock: Clock,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ObservationUiState())
    val uiState: StateFlow<ObservationUiState> = _uiState.asStateFlow()

    private var locationJob: Job? = null
    private var photoJob: Job? = null

    /**
     * The observation whose last submission failed. Retrying while the user has
     * changed nothing sends this exact record again, with the same localId (the
     * Firestore document id) and deviceTime, so a retry can never create a second
     * document (NFR2). Cleared on success.
     */
    private var failedObservation: Observation? = null

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            refreshLocation()
        } else {
            locationJob?.cancel()
            _uiState.update {
                it.copy(
                    locationStatus = LocationStatus.PermissionDenied,
                    siteOptions = emptyList(),
                    selectedSiteId = null,
                )
            }
        }
    }

    /** Requests a new fix and re-ranks the sites. Keeps a still-valid site choice. */
    fun refreshLocation() {
        locationJob?.cancel()
        _uiState.update { it.copy(locationStatus = LocationStatus.Locating) }
        locationJob = viewModelScope.launch {
            val fix = locationProvider.currentLocation()
            if (fix == null) {
                _uiState.update {
                    it.copy(
                        locationStatus = LocationStatus.Unavailable,
                        siteOptions = emptyList(),
                        selectedSiteId = null,
                    )
                }
                return@launch
            }
            val options = rankSitesByDistance(fix, loadSites())
            _uiState.update { state ->
                val keptId = state.selectedSiteId?.takeIf { id -> options.any { it.site.id == id } }
                val nearestId = nearestSite(fix, options) { it.site.position }?.site?.id
                state.copy(
                    locationStatus = if (options.isEmpty()) {
                        LocationStatus.SiteNotFound
                    } else {
                        LocationStatus.Available(fix)
                    },
                    siteOptions = options,
                    selectedSiteId = keptId ?: nearestId,
                )
            }
        }
    }

    private suspend fun loadSites(): List<ObservationSite> = try {
        siteRepository.getSites()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    fun onSiteSelected(siteId: String) {
        _uiState.update { state ->
            if (state.siteOptions.any { it.site.id == siteId }) state.copy(selectedSiteId = siteId) else state
        }
    }

    fun onColourSelected(value: WaterColour) = updateForm { copy(colour = value) }

    fun onClaritySelected(value: WaterClarity) = updateForm { copy(clarity = value) }

    fun onSmellSelected(value: WaterSmell) = updateForm { copy(smell = value) }

    fun onLitterSelected(value: LitterAmount) = updateForm { copy(litter = value) }

    fun onOilFilmSelected(value: Presence) = updateForm { copy(oilFilm = value) }

    fun onAlgaeSelected(value: Presence) = updateForm { copy(algae = value) }

    fun onDeadFishSelected(value: Presence) = updateForm { copy(deadFish = value) }

    /**
     * [uri] is null when the user cancels the picker; the current photo is kept.
     * The photo is copied into app storage first ([PhotoStore]), so it can still be
     * read, and uploaded, after the app restarts. A photo that cannot be read is
     * not attached.
     */
    fun onPhotoPicked(uri: String?) {
        if (uri == null || _uiState.value.isSubmitting) return
        photoJob?.cancel()
        photoJob = viewModelScope.launch {
            val kept = photoStore.keep(uri) ?: return@launch
            if (_uiState.value.isSubmitting) {
                photoStore.discard(kept)
                return@launch
            }
            val replaced = _uiState.value.form.photoUri
            updateForm { copy(photoUri = kept) }
            replaced?.let { photoStore.discard(it) }
        }
    }

    fun onPhotoRemoved() {
        val removed = _uiState.value.form.photoUri ?: return
        if (_uiState.value.isSubmitting) return
        photoJob?.cancel()
        updateForm { copy(photoUri = null) }
        viewModelScope.launch { photoStore.discard(removed) }
    }

    fun onNoteChanged(note: String) = updateForm { copy(note = note.take(ObservationForm.NOTE_MAX_LENGTH)) }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        // A photo still being copied would otherwise land on the next, empty form.
        photoJob?.cancel()
        val checklist = state.form.toChecklistOrNull() ?: return
        val fix = (state.locationStatus as? LocationStatus.Available)?.coordinates ?: return
        val option = state.selectedSite ?: return

        val entered = Observation(
            localId = UUID.randomUUID().toString(),
            siteId = option.site.id,
            checklist = checklist,
            userLocation = fix,
            distanceFromSiteM = option.distanceM,
            offSiteFlag = option.isOffSite,
            deviceTime = Instant.now(clock),
            note = state.form.normalizedNote,
            photoUri = state.form.photoUri,
        )
        val observation = failedObservation?.takeIf { it.hasSameContentAs(entered) } ?: entered
        failedObservation = observation
        _uiState.update { it.copy(submission = SubmissionState.Submitting) }

        viewModelScope.launch {
            val outcome = try {
                val saved = observationRepository.submit(observation)
                SubmissionState.Success(
                    SubmissionReceipt(
                        localId = observation.localId,
                        siteName = option.site.name,
                        distanceM = observation.distanceFromSiteM,
                        offSite = observation.offSiteFlag,
                        outcome = saved,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SubmissionState.Failed
            }
            if (outcome is SubmissionState.Success) failedObservation = null
            _uiState.update {
                if (outcome is SubmissionState.Success) {
                    it.copy(form = ObservationForm(), submission = outcome)
                } else {
                    it.copy(submission = outcome)
                }
            }
        }
    }

    /** Clears a success or failure message. */
    fun onSubmissionMessageDismissed() {
        _uiState.update {
            if (it.isSubmitting) it else it.copy(submission = SubmissionState.Idle)
        }
    }

    private fun updateForm(transform: ObservationForm.() -> ObservationForm) {
        _uiState.update { state ->
            if (state.isSubmitting) state else state.copy(form = state.form.transform())
        }
    }
}

/**
 * True when both describe the same report: everything the user entered and the
 * location it was made at. The generated localId and the submit time are ignored.
 */
internal fun Observation.hasSameContentAs(other: Observation): Boolean =
    copy(localId = other.localId, deviceTime = other.deviceTime) == other
