package my.edu.um.waterwatch.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    /** Field errors are shown only after the first attempt, not while typing. */
    val submitAttempted: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: AuthError? = null,
) {
    val emailError: EmailError? get() = if (submitAttempted) AuthValidation.validateEmail(email) else null
    val passwordMissing: Boolean get() = submitAttempted && password.isEmpty()
}

/**
 * The login form. A successful sign-in needs no navigation: the app follows
 * [AuthRepository.authState] to the verification screen or the main tabs.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, error = null) }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, error = null) }

    fun onTogglePasswordVisibility() = _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val state = _uiState.updateAndGet { it.copy(submitAttempted = true, error = null) }
        if (state.isSubmitting || state.emailError != null || state.passwordMissing) return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result = auth.signIn(state.email, state.password)
            _uiState.update {
                it.copy(isSubmitting = false, error = (result as? AuthResult.Failure)?.error)
            }
        }
    }
}
