package my.edu.um.waterwatch.events

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.Event
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.sites.SiteRepository
import java.time.Clock
import javax.inject.Inject

internal sealed interface EventEditor {
    data object Create : EventEditor
    data class Outcome(val eventId: String) : EventEditor
}

internal data class EventsUiState(
    val data: EventsData? = null,
    val sites: List<ObservationSite> = emptyList(),
    val loadingSites: Boolean = false,
    val failed: Boolean = false,
    val busy: Boolean = false,
    val editor: EventEditor? = null,
    @StringRes val message: Int? = null,
)

@HiltViewModel
class EventsViewModel @Inject constructor(
    private val repository: EventRepository,
    private val sites: SiteRepository,
    private val clock: Clock,
) : ViewModel() {
    private val state = MutableStateFlow(EventsUiState())
    internal val uiState = state.asStateFlow()
    private var subscription: Job? = null
    private var write: Job? = null

    init { reload() }

    internal fun now() = clock.instant()

    internal fun reload() {
        if (state.value.busy) return
        subscription?.cancel()
        state.value = EventsUiState()
        subscription = viewModelScope.launch {
            var siteLoad: Job? = null
            try {
                repository.observe().collect { data ->
                    val previous = state.value.data
                    if (previous == null || previous.uid != data.uid || previous.isDemo != data.isDemo ||
                        previous.signedIn != data.signedIn
                    ) {
                        write?.cancel()
                        siteLoad?.cancel()
                        state.value = EventsUiState(data = data, loadingSites = data.signedIn)
                        if (data.signedIn) siteLoad = launch {
                            val list = try {
                                sites.getSites().sortedBy { it.name }
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                emptyList()
                            }
                            state.update { it.copy(sites = list, loadingSites = false) }
                        }
                    } else {
                        state.update { it.copy(data = data, editor = it.editor.takeIf { data.isAdmin }) }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                siteLoad?.cancel()
                write?.cancel()
                state.value = EventsUiState(failed = true)
            }
        }
    }

    internal fun edit(editor: EventEditor?) {
        if (!state.value.busy && state.value.data?.isAdmin == true) {
            state.update { it.copy(editor = editor, message = null) }
        }
    }

    internal fun clearMessage() = state.update { it.copy(message = null) }

    internal fun register(id: String) = submit(R.string.event_joined, R.string.event_join_error) {
        repository.register(id)
    }

    internal fun cancel(id: String) = submit(R.string.event_cancelled) { repository.cancel(id) }

    internal fun checkIn(id: String, code: String) =
        submit(R.string.event_checked_in, R.string.event_checkin_error) { repository.checkIn(id, code) }

    internal fun create(event: Event) {
        if (state.value.data?.isAdmin == true) submit(R.string.event_created) { repository.create(event) }
    }

    internal fun record(id: String, outcome: EventOutcome) {
        if (state.value.data?.isAdmin == true) submit(R.string.event_recorded) {
            repository.recordOutcome(id, outcome)
        }
    }

    // The secret lives only in the organiser dialog, never in saved UI state.
    internal suspend fun qrCode(id: String): String {
        check(state.value.data?.isAdmin == true)
        return repository.qrCode(id)
    }

    private fun submit(
        @StringRes success: Int,
        @StringRes failure: Int = R.string.event_write_error,
        operation: suspend () -> Unit,
    ) {
        if (state.value.busy || state.value.data?.signedIn != true) return
        state.update { it.copy(busy = true, message = null) }
        write = viewModelScope.launch {
            try {
                operation()
                state.update { it.copy(busy = false, editor = null, message = success) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                state.update { it.copy(busy = false, message = failure) }
            }
        }
    }
}
