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
import javax.inject.Inject

/**
 * The "Forgot password?" form (FR1.2).
 *
 * @property sentTo The address the reset link was requested for, once Firebase accepted it.
 * @property noAccount Firebase reported that no account has this email (see
 *   [AuthRepository.sendPasswordReset] for when it does).
 * @property error Any other failure, such as no connection or too many requests.
 */
data class ForgotPasswordUiState(
    val email: String = "",
    val emailError: EmailError? = null,
    val isSubmitting: Boolean = false,
    val sentTo: String? = null,
    val noAccount: Boolean = false,
    val error: AuthError? = null,
)

/**
 * Checks the email with the same UM-domain rule as login and sign-up, so a non-UM
 * address is refused before Firebase is contacted, then asks for a reset link.
 */
@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update {
            it.copy(email = value, emailError = null, sentTo = null, noAccount = false, error = null)
        }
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
        _uiState.update { it.copy(isSubmitting = true, sentTo = null, noAccount = false, error = null) }
        viewModelScope.launch {
            val result = auth.sendPasswordReset(email)
            _uiState.update {
                when {
                    result is AuthResult.Success -> it.copy(isSubmitting = false, sentTo = email)
                    result is AuthResult.Failure && result.error == AuthError.InvalidCredentials ->
                        it.copy(isSubmitting = false, noAccount = true)
                    result is AuthResult.Failure -> it.copy(isSubmitting = false, error = result.error)
                    else -> it.copy(isSubmitting = false)
                }
            }
        }
    }
}
