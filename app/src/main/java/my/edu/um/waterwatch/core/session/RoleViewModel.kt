package my.edu.um.waterwatch.core.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import my.edu.um.waterwatch.core.model.UserRole
import javax.inject.Inject

/**
 * The role of the current user, for any screen that shows or hides something by role.
 *
 * [role] is null until it is known, so a screen can wait instead of flashing the
 * member view to an admin. Most screens should use [RequireRole] instead of this.
 */
@HiltViewModel
class RoleViewModel @Inject constructor(
    private val provider: RoleProvider,
) : ViewModel() {
    val role: StateFlow<UserRole?> = provider.role
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        // Pick up a role that an admin changed while the app was open.
        viewModelScope.launch { provider.refresh() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
