package my.edu.um.waterwatch.sites.page

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.sites.readings.ReadingForm
import my.edu.um.waterwatch.sites.readings.canRecordReadings
import javax.inject.Inject

internal const val SITE_ID_ARG = "siteId"

internal sealed interface SitePageState {
    data object Loading : SitePageState
    data object Missing : SitePageState
    data object Failed : SitePageState
    data class Ready(val data: SitePageData) : SitePageState
}

internal enum class ReadingStatus { IDLE, SAVING, SAVED, QUEUED, DENIED, FAILED }

@HiltViewModel
internal class SitePageViewModel @Inject constructor(
    savedState: SavedStateHandle,
    session: FirebaseSession,
    private val repository: SitePageRepository,
) : ViewModel() {
    private val siteId = checkNotNull(savedState.get<String>(SITE_ID_ARG))
    private val _page = MutableStateFlow<SitePageState>(SitePageState.Loading)
    val page = _page.asStateFlow()
    private val _reading = MutableStateFlow(ReadingStatus.IDLE)
    val reading = _reading.asStateFlow()
    private val _hasReadingRole = MutableStateFlow(false)
    val hasReadingRole = _hasReadingRole.asStateFlow()
    private var loadJob: Job? = null
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            session.observeWriterUid().collectLatest { uid ->
                _hasReadingRole.value = false
                saveJob?.cancel()
                _reading.value = ReadingStatus.IDLE
                reload()
                if (uid != null) {
                    session.observeRole(uid).collect { role ->
                        _hasReadingRole.value = canRecordReadings(role)
                    }
                }
            }
        }
    }

    /** Updates a page that is already on screen. The first load is started by init. */
    fun refreshShownPage() {
        if (_page.value is SitePageState.Ready) reload(showLoading = false)
    }

    fun reload(showLoading: Boolean = true) {
        loadJob?.cancel()
        if (showLoading) _page.value = SitePageState.Loading
        loadJob = viewModelScope.launch {
            _page.value = try {
                repository.load(siteId)?.let { SitePageState.Ready(it) } ?: SitePageState.Missing
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // A quiet refresh that fails keeps the page, and any form open on it.
                _page.value.takeIf { !showLoading && it is SitePageState.Ready } ?: SitePageState.Failed
            }
        }
    }

    fun clearReadingStatus() {
        if (_reading.value != ReadingStatus.SAVING) _reading.value = ReadingStatus.IDLE
    }

    fun record(form: ReadingForm) {
        val data = (_page.value as? SitePageState.Ready)?.data ?: return
        if (!_hasReadingRole.value || data.site.demo || _reading.value == ReadingStatus.SAVING) return
        _reading.value = ReadingStatus.SAVING
        saveJob = viewModelScope.launch {
            _reading.value = try {
                when (repository.save(data.site, form)) {
                    ReadingWrite.SAVED -> ReadingStatus.SAVED
                    ReadingWrite.QUEUED -> ReadingStatus.QUEUED
                    ReadingWrite.DENIED -> ReadingStatus.DENIED
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ReadingStatus.FAILED
            }
            if (_reading.value == ReadingStatus.SAVED || _reading.value == ReadingStatus.QUEUED) {
                reload(showLoading = false)
            }
        }
    }
}
