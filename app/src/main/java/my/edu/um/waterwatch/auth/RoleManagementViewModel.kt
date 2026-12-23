package my.edu.um.waterwatch.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import my.edu.um.waterwatch.core.model.UmEmail
import my.edu.um.waterwatch.core.model.UserRole
import javax.inject.Inject

/** The roles an admin can give. Admin itself is not handed out from the app. */
val ASSIGNABLE_ROLES: List<UserRole> = listOf(UserRole.STEWARD, UserRole.MEMBER)

sealed interface RoleManagementResult {
    data class Changed(val email: String, val role: UserRole) : RoleManagementResult
    data class Failed(val error: RoleChangeError) : RoleManagementResult
}

data class RoleManagementUiState(
    val email: String = "",
    val emailError: EmailError? = null,
    val newRole: UserRole = UserRole.STEWARD,
    val isSubmitting: Boolean = false,
    val result: RoleManagementResult? = null,
)

/**
 * The admin's "Promote to steward" screen (FR1.3). The email gets the same UM-domain
 * check as login before it is sent; whether the caller really is an admin is decided
 * by the server, not here.
 */
@HiltViewModel
class RoleManagementViewModel @Inject constructor(
    private val service: RoleAdminService,
) : ViewModel() {
    private val _uiState = MutableStateFlow(RoleManagementUiState())
    val uiState: StateFlow<RoleManagementUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, result = null) }
    }

    fun onRoleChange(role: UserRole) {
        if (role !in ASSIGNABLE_ROLES) return
        _uiState.update { it.copy(newRole = role, result = null) }
    }

    fun submit() {
        val current = _uiState.value
        if (current.isSubmitting) return
        val emailError = AuthValidation.validateEmail(current.email)
        if (emailError != null) {
            _uiState.update { it.copy(emailError = emailError) }
            return
        }
        val email = UmEmail.normalize(current.email)
        val role = current.newRole
        _uiState.update { it.copy(isSubmitting = true, result = null) }
        viewModelScope.launch {
            val outcome = service.setRole(email, role)
            _uiState.update {
                when (outcome) {
                    RoleChangeResult.Success ->
                        it.copy(isSubmitting = false, result = RoleManagementResult.Changed(email, role))
                    is RoleChangeResult.Failure ->
                        it.copy(isSubmitting = false, result = RoleManagementResult.Failed(outcome.error))
                }
            }
        }
    }
}
