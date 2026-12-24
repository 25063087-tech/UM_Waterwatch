package my.edu.um.waterwatch.flags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import my.edu.um.waterwatch.core.data.AdminWrite
import my.edu.um.waterwatch.core.model.FlagStatus
import my.edu.um.waterwatch.sites.SiteRepository
import javax.inject.Inject

data class FlagReviewUiState(
    /** Null while loading. */
    val reviews: List<FlagReview>? = null,
    val failed: Boolean = false,
    val siteNames: Map<String, String> = emptyMap(),
    val busy: Boolean = false,
    /** How the last decision ended, until the next one. */
    val result: AdminWrite? = null,
)

/** The admin's list of flagged observations (FR6.2). */
@HiltViewModel
class FlagReviewViewModel @Inject constructor(
    private val repository: ObservationFlagRepository,
    private val sites: SiteRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(FlagReviewUiState())
    val uiState: StateFlow<FlagReviewUiState> = _uiState.asStateFlow()
    private var subscription: Job? = null

    init { reload() }

    fun reload() {
        subscription?.cancel()
        _uiState.update { it.copy(reviews = null, failed = false, result = null) }
        subscription = viewModelScope.launch {
            launch { loadSiteNames() }
            repository.observeReviews()
                .catch { _uiState.update { it.copy(reviews = null, failed = true) } }
                .collect { reviews -> _uiState.update { it.copy(reviews = reviews, failed = false) } }
        }
    }

    fun decide(review: FlagReview, decision: FlagStatus, note: String) {
        if (_uiState.value.busy || decision !in review.choices) return
        _uiState.update { it.copy(busy = true, result = null) }
        viewModelScope.launch {
            val result = try {
                repository.decide(review, decision, note)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                AdminWrite.FAILED
            }
            _uiState.update { it.copy(busy = false, result = result) }
        }
    }

    // Names only help to recognise a site. The review works without them.
    private suspend fun loadSiteNames() {
        val names = try {
            sites.getSites().associate { it.id to it.name }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return
        }
        _uiState.update { it.copy(siteNames = names) }
    }
}
