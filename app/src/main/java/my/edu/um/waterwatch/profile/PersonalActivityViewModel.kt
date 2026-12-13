package my.edu.um.waterwatch.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import my.edu.um.waterwatch.sites.SiteRepository
import javax.inject.Inject

/**
 * State holder for the Me destination (FR2.3).
 *
 * Statistics and history are derived from [PersonalActivityRepository]. Site
 * names come from [SiteRepository]; if that fails, history still shows with
 * the site marked unknown. A failure reading the activity itself shows an
 * error with retry.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PersonalActivityViewModel @Inject constructor(
    private val activityRepository: PersonalActivityRepository,
    private val siteRepository: SiteRepository,
) : ViewModel() {
    private val loadRequests = MutableStateFlow(0)

    val uiState: StateFlow<PersonalActivityUiState> = loadRequests
        .flatMapLatest { buildState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PersonalActivityUiState.Loading)

    fun retry() {
        loadRequests.value++
    }

    private fun buildState() = flow {
        val siteNames = loadSiteNames()
        emitAll(
            activityRepository.observeActivity().map { activity ->
                PersonalActivityUiState.Ready(activity.toContent(siteNames)) as PersonalActivityUiState
            },
        )
    }
        .onStart { emit(PersonalActivityUiState.Loading) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(PersonalActivityUiState.Error)
        }

    private suspend fun loadSiteNames(): Map<String, String> = try {
        siteRepository.getSites().associate { it.id to it.name }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** Newest first. Profile stays [ProfileState.NotSignedIn] until authentication exists. */
internal fun PersonalActivity.toContent(siteNames: Map<String, String>): PersonalActivityContent =
    PersonalActivityContent(
        profile = ProfileState.NotSignedIn,
        stats = toStats(),
        observationHistory = observations
            .sortedByDescending { it.deviceTime }
            .map {
                ObservationHistoryItem(
                    localId = it.localId,
                    deviceTime = it.deviceTime,
                    siteName = siteNames[it.siteId],
                    checklist = it.checklist,
                    offSite = it.offSiteFlag,
                    photoUri = it.photoUri,
                )
            },
        wildlifeHistory = wildlifeSightings
            .sortedByDescending { it.deviceTime }
            .map {
                WildlifeHistoryItem(
                    localId = it.localId,
                    deviceTime = it.deviceTime,
                    speciesId = it.speciesId,
                    count = it.count,
                    siteName = siteNames[it.location.siteId],
                    photoUri = it.photoUri,
                )
            },
    )
