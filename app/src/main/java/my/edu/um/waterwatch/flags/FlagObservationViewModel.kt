package my.edu.um.waterwatch.flags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.model.FlagReason
import javax.inject.Inject

/** The open "Report a problem" form. */
data class FlagForm(
    val observationId: String,
    val reason: FlagReason? = null,
    val note: String = "",
    val sending: Boolean = false,
    val failed: Boolean = false,
) {
    val canSend: Boolean get() = !sending && isFlagComplete(reason, note)
}

data class FlagUiState(
    val form: FlagForm? = null,
    /** How the last flag was saved, until the next form opens. */
    val sent: SaveOutcome? = null,
)

/** Lets a member flag an observation on the site page (FR6.2). */
@HiltViewModel
class FlagObservationViewModel @Inject constructor(
    private val repository: ObservationFlagRepository,
) : ViewModel() {
    /** Observations this user has already flagged. If they cannot be read, the server still refuses a second flag. */
    val flagged: StateFlow<Set<String>> = repository.observeMine()
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())

    private val _uiState = MutableStateFlow(FlagUiState())
    val uiState: StateFlow<FlagUiState> = _uiState.asStateFlow()

    fun open(observationId: String) {
        if (_uiState.value.form?.sending == true || observationId in flagged.value) return
        _uiState.value = FlagUiState(form = FlagForm(observationId))
    }

    fun close() = _uiState.update { if (it.form?.sending == true) it else it.copy(form = null) }

    fun choose(reason: FlagReason) = edit { copy(reason = reason, failed = false) }

    fun write(note: String) = edit { copy(note = note.take(FLAG_NOTE_LIMIT), failed = false) }

    fun send() {
        val form = _uiState.value.form ?: return
        val reason = form.reason ?: return
        if (!form.canSend) return
        edit { copy(sending = true, failed = false) }
        viewModelScope.launch {
            _uiState.value = try {
                FlagUiState(sent = repository.flag(form.observationId, reason, form.note))
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                FlagUiState(form = form.copy(failed = true))
            }
        }
    }

    private fun edit(change: FlagForm.() -> FlagForm) =
        _uiState.update { if (it.form?.sending == true) it else it.copy(form = it.form?.change()) }
}
