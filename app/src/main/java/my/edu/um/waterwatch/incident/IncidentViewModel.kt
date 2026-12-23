package my.edu.um.waterwatch.incident

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.location.LocationProvider
import my.edu.um.waterwatch.core.model.Incident
import my.edu.um.waterwatch.core.model.IncidentAssignee
import javax.inject.Inject

internal data class IncidentState(
    val uid: String?,
    val admin: Boolean = false,
    val form: IncidentForm = IncidentForm(),
    val locationMessage: Int? = null,
    val feed: IncidentFeed? = null,
    val loadFailed: Boolean = false,
    val busy: Boolean = false,
    val message: Int? = null,
    val reportsOpen: Boolean = false,
    val waitingFor: String? = null,
)

@HiltViewModel
internal class IncidentViewModel @Inject constructor(
    private val session: FirebaseSession,
    private val repository: IncidentRepository,
    private val locations: LocationProvider,
) : ViewModel() {
    private val mutable = MutableStateFlow(IncidentState(session.writerUid))
    val state = mutable.asStateFlow()
    private var observer: Job? = null

    init { refresh() }

    fun refresh() {
        observer?.cancel()
        observer = viewModelScope.launch {
            (session.observeUser() ?: flowOf(null)).collectLatest {
                val uid = session.writerUid
                mutable.update { old ->
                    if (old.uid == uid) old.copy(loadFailed = false) else IncidentState(uid)
                }
                val admin = try {
                    if (uid == null) session.auth == null
                    else isIncidentAdmin(withTimeoutOrNull(3_000L) { session.readingRole(uid) })
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    false
                }
                if (session.writerUid != uid) return@collectLatest
                mutable.update { it.copy(admin = admin, feed = if (it.admin == admin) it.feed else null) }
                repository.reports(uid, admin)
                    .catch { mutable.update { it.copy(feed = null, admin = false, loadFailed = true) } }
                    .collect { feed ->
                        mutable.update { state ->
                            val waiting = state.waitingFor
                            if (waiting == null || feed.cached || waiting in feed.pending) {
                                state.copy(feed = feed)
                            } else {
                                val result = if (feed.reports.any { it.id == waiting }) {
                                    R.string.incident_confirmed
                                } else {
                                    R.string.incident_rejected
                                }
                                state.copy(feed = feed, waitingFor = null, message = result)
                            }
                        }
                    }
            }
        }
    }

    fun showReports(show: Boolean) {
        mutable.update { it.copy(reportsOpen = show, message = null) }
    }

    fun edit(change: IncidentForm.() -> IncidentForm) {
        mutable.update { if (it.busy) it else it.copy(form = it.form.change(), message = null) }
    }

    fun locate(granted: Boolean) {
        val id = state.value.form.id
        edit { copy(position = null) }
        mutable.update {
            it.copy(locationMessage = if (granted) R.string.location_locating else R.string.location_permission_denied_title)
        }
        if (!granted) return
        viewModelScope.launch {
            val fix = try {
                locations.currentLocation()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            mutable.update {
                if (it.form.id != id) it else it.copy(
                    form = it.form.copy(position = fix),
                    locationMessage = if (fix == null) R.string.location_unavailable_body else null,
                )
            }
        }
    }

    fun submit() {
        val current = state.value
        if (!current.form.ready || current.busy) return
        perform(current, R.string.incident_submit_failed) {
            val receipt = repository.submit(current.form, current.uid)
            val message = when (receipt) {
                Receipt.CONFIRMED -> R.string.incident_confirmed
                Receipt.QUEUED -> R.string.incident_queued
                Receipt.DEMO -> R.string.incident_demo
                Receipt.CONFIRMED_WITHOUT_PHOTO -> R.string.incident_photo_not_queued
                Receipt.QUEUED_WITHOUT_PHOTO -> R.string.incident_queued_without_photo
            }
            mutable.update {
                if (it.uid != current.uid) it else it.copy(
                    form = IncidentForm(), reportsOpen = true, message = message, locationMessage = null,
                    waitingFor = if (receipt.pending) current.form.id else null,
                )
            }
        }
    }

    fun advance(report: Incident, team: IncidentAssignee) {
        val current = state.value
        if (!current.admin || current.busy || current.feed?.cached != false) return
        perform(current, R.string.incident_update_failed) { repository.advance(current.uid, report, team) }
    }

    private fun perform(current: IncidentState, failure: Int, action: suspend () -> Unit) {
        mutable.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (state.value.uid == current.uid) mutable.update { it.copy(message = failure) }
            } finally {
                if (state.value.uid == current.uid) mutable.update { it.copy(busy = false) }
            }
        }
    }
}
