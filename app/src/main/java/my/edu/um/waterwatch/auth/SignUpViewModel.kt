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

data class SignUpUiState(
    val name: String = "",
    val age: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val passwordVisible: Boolean = false,
    val confirmPasswordVisible: Boolean = false,
    /** Field errors are shown only after the first attempt; the password checklist is always shown. */
    val submitAttempted: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: AuthError? = null,
) {
    val unmetPasswordRules: Set<PasswordRule> get() = AuthValidation.unmetPasswordRules(password)

    val nameError: NameError? get() = if (submitAttempted) AuthValidation.validateName(name) else null

    val ageError: AgeError? get() =
        if (submitAttempted) (AuthValidation.parseAge(age) as? AgeResult.Invalid)?.error else null

    val emailError: EmailError? get() = if (submitAttempted) AuthValidation.validateEmail(email) else null

    val passwordInvalid: Boolean get() = submitAttempted && unmetPasswordRules.isNotEmpty()

    /** Shown as soon as the confirmation is typed, so a typo is caught early. */
    val confirmMismatch: Boolean get() =
        (submitAttempted || confirmPassword.isNotEmpty()) &&
            !AuthValidation.passwordsMatch(password, confirmPassword)

    /** The checked form, or null while anything is wrong. */
    fun toRequest(): SignUpRequest? {
        val age = (AuthValidation.parseAge(age) as? AgeResult.Valid)?.age ?: return null
        val valid = AuthValidation.validateName(name) == null &&
            AuthValidation.validateEmail(email) == null &&
            unmetPasswordRules.isEmpty() &&
            AuthValidation.passwordsMatch(password, confirmPassword)
        if (!valid) return null
        return SignUpRequest(name = name.trim(), age = age, email = email, password = password)
    }
}

/**
 * The sign-up form. Everything is checked here before Firebase is contacted;
 * the security rules check the email domain again on the server.
 *
 * On success the app follows [AuthRepository.authState] to the verification screen.
 */
@HiltViewModel
class SignUpViewModel @Inject constructor(
    private val registration: AccountRegistration,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SignUpUiState())
    val uiState: StateFlow<SignUpUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, error = null) }

    /** Digits only, at most three. */
    fun onAgeChange(value: String) = _uiState.update {
        it.copy(age = value.filter(Char::isDigit).take(3), error = null)
    }

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, error = null) }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, error = null) }

    fun onConfirmPasswordChange(value: String) = _uiState.update { it.copy(confirmPassword = value, error = null) }

    fun onTogglePasswordVisibility() = _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun onToggleConfirmPasswordVisibility() =
        _uiState.update { it.copy(confirmPasswordVisible = !it.confirmPasswordVisible) }

    fun submit() {
        val state = _uiState.updateAndGet { it.copy(submitAttempted = true, error = null) }
        if (state.isSubmitting) return
        val request = state.toRequest() ?: return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val outcome = registration.register(request)
            _uiState.update {
                it.copy(isSubmitting = false, error = (outcome as? RegistrationOutcome.Failed)?.error)
            }
        }
    }
}
