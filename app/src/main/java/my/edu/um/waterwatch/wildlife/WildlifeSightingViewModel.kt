package my.edu.um.waterwatch.wildlife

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
import my.edu.um.waterwatch.core.photos.PhotoStore
import my.edu.um.waterwatch.wildlife.model.SightingLocation
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import my.edu.um.waterwatch.wildlife.model.WildlifeSpeciesCatalog
import java.time.Clock
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/**
 * State holder for the wildlife sighting form (FR2.2).
 *
 * The sighting does not fetch its own location. The screen passes in the
 * observation page's location through [onSharedLocationChanged], so the user
 * sets it once and both reports get the same 100 m verification result.
 */
@HiltViewModel
class WildlifeSightingViewModel @Inject constructor(
    private val sightingRepository: WildlifeSightingRepository,
    private val photoStore: PhotoStore,
    private val clock: Clock,
) : ViewModel() {
    private val _uiState = MutableStateFlow(WildlifeSightingUiState())
    val uiState: StateFlow<WildlifeSightingUiState> = _uiState.asStateFlow()

    private var photoJob: Job? = null

    /** Id of a sighting whose submission failed, reused on retry while nothing changes. */
    private var pendingLocalId: String? = null

    /** Ignored while submitting: the location in flight is the one already captured. */
    fun onSharedLocationChanged(location: SharedLocation) {
        _uiState.update { state ->
            if (state.isSubmitting || state.location == location) {
                state
            } else {
                pendingLocalId = null
                state.copy(location = location)
            }
        }
    }

    /** Ignores ids that are not in [WildlifeSpeciesCatalog]. */
    fun onSpeciesSelected(speciesId: String) {
        if (WildlifeSpeciesCatalog.byId(speciesId) != null) updateForm { copy(speciesId = speciesId) }
    }

    /** Non-digits are dropped, so pasted or typed symbols never reach the form. */
    fun onCountChanged(text: String) =
        updateForm { copy(countText = WildlifeSightingForm.sanitizeCountInput(text)) }

    fun onCountIncremented() = updateForm {
        val next = count?.let { (it + 1).coerceAtMost(WildlifeSightingForm.MAX_COUNT) } ?: WildlifeSightingForm.DEFAULT_COUNT
        copy(countText = next.toString())
    }

    fun onCountDecremented() = updateForm {
        val next = count?.let { (it - 1).coerceAtLeast(1) } ?: WildlifeSightingForm.DEFAULT_COUNT
        copy(countText = next.toString())
    }

    /**
     * [uri] is null when the user cancels the picker; the current photo is kept.
     * The photo is copied into app storage first, as in the observation form.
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

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        // A photo still being copied would otherwise land on the next, empty form.
        photoJob?.cancel()
        val species = state.form.species ?: return
        val count = state.form.count ?: return
        val location = state.location as? SharedLocation.Located ?: return

        val localId = pendingLocalId ?: UUID.randomUUID().toString()
        pendingLocalId = localId
        val sighting = WildlifeSighting(
            localId = localId,
            speciesId = species.id,
            count = count,
            photoUri = state.form.photoUri,
            location = SightingLocation(
                siteId = location.site.id,
                userLocation = location.userLocation,
                distanceFromSiteM = location.distanceM,
                offSiteFlag = location.isOffSite,
            ),
            deviceTime = Instant.now(clock),
        )
        _uiState.update { it.copy(submission = WildlifeSubmissionState.Submitting) }

        viewModelScope.launch {
            val outcome = try {
                val saved = sightingRepository.submit(sighting)
                WildlifeSubmissionState.Success(
                    SightingReceipt(
                        localId = sighting.localId,
                        speciesNameRes = species.nameRes,
                        count = sighting.count,
                        siteName = location.site.name,
                        distanceM = location.distanceM,
                        offSite = location.isOffSite,
                        outcome = saved,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                WildlifeSubmissionState.Failed
            }
            if (outcome is WildlifeSubmissionState.Success) pendingLocalId = null
            _uiState.update {
                if (outcome is WildlifeSubmissionState.Success) {
                    it.copy(form = WildlifeSightingForm(), submission = outcome)
                } else {
                    it.copy(submission = outcome)
                }
            }
        }
    }

    /** Clears a success or failure message. */
    fun onSubmissionMessageDismissed() {
        _uiState.update {
            if (it.isSubmitting) it else it.copy(submission = WildlifeSubmissionState.Idle)
        }
    }

    private fun updateForm(transform: WildlifeSightingForm.() -> WildlifeSightingForm) {
        _uiState.update { state ->
            if (state.isSubmitting) {
                state
            } else {
                val form = state.form.transform()
                if (form != state.form) pendingLocalId = null
                state.copy(form = form)
            }
        }
    }
}
