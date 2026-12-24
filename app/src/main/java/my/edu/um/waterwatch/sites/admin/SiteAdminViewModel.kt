package my.edu.um.waterwatch.sites.admin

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
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.WaterBody
import my.edu.um.waterwatch.sites.WaterBodyRepository
import javax.inject.Inject

/** One site being edited. [original] is the site as the admin opened it. */
data class SiteEdit(
    val original: Site,
    val form: SiteForm = SiteForm.of(original),
    val saving: Boolean = false,
    val error: AdminWrite? = null,
) {
    /** The site a save would store, or null when the form is invalid. */
    val result: Site? = form.applyTo(original)

    val canSave: Boolean get() = !saving && result != null && changedFields(original, result).isNotEmpty()
}

data class SiteAdminUiState(
    /** Null while loading. */
    val sites: List<Site>? = null,
    val failed: Boolean = false,
    val waterBodies: List<WaterBody> = emptyList(),
    val edit: SiteEdit? = null,
    /** The name of the site that was just saved. */
    val saved: String? = null,
)

/** The admin's list of sites and the form to edit one (FR6.1). */
@HiltViewModel
class SiteAdminViewModel @Inject constructor(
    private val repository: SiteAdminRepository,
    private val waterBodies: WaterBodyRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SiteAdminUiState())
    val uiState: StateFlow<SiteAdminUiState> = _uiState.asStateFlow()
    private var subscription: Job? = null

    init { reload() }

    fun reload() {
        subscription?.cancel()
        _uiState.update { it.copy(sites = null, failed = false) }
        subscription = viewModelScope.launch {
            launch { loadWaterBodies() }
            repository.observeSites()
                .catch { _uiState.update { it.copy(sites = null, failed = true) } }
                .collect { sites -> _uiState.update { it.copy(sites = sites.sortedBy(Site::name), failed = false) } }
        }
    }

    fun open(site: Site) = _uiState.update { it.copy(edit = SiteEdit(site), saved = null) }

    fun close() = _uiState.update { if (it.edit?.saving == true) it else it.copy(edit = null) }

    fun change(transform: SiteForm.() -> SiteForm) = _uiState.update { state ->
        val edit = state.edit
        if (edit == null || edit.saving) state
        else state.copy(edit = SiteEdit(edit.original, edit.form.transform()))
    }

    fun save() {
        val edit = _uiState.value.edit ?: return
        val site = edit.result ?: return
        if (!edit.canSave) return
        _uiState.update { it.copy(edit = edit.copy(saving = true, error = null)) }
        viewModelScope.launch {
            val outcome = try {
                repository.save(edit.original, site)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                AdminWrite.FAILED
            }
            _uiState.update {
                if (outcome == AdminWrite.SAVED) it.copy(edit = null, saved = site.name)
                else it.copy(edit = edit.copy(error = outcome))
            }
        }
    }

    // Without the list the site keeps its water body; everything else can still be edited.
    private suspend fun loadWaterBodies() {
        val bodies = try {
            waterBodies.getWaterBodies()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return
        }
        _uiState.update { it.copy(waterBodies = bodies.sortedBy(WaterBody::name)) }
    }
}
