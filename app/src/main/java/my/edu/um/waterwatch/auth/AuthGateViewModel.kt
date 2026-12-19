package my.edu.um.waterwatch.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Which part of the app to show. */
sealed interface GateState {
    /** Waiting for Firebase to restore the saved session. */
    data object Loading : GateState

    /** Login and sign-up. */
    data object Authentication : GateState

    data class VerifyEmail(val email: String) : GateState

    data class NotUmAccount(val email: String) : GateState

    /**
     * The four tabs.
     *
     * @property signedIn True for a verified UM user, whose data is in Firestore.
     *   False in demo mode and in builds without Firebase, which use on-device data.
     */
    data class Main(val signedIn: Boolean) : GateState
}

enum class ResendStatus { Idle, Sending, Sent, Failed, TooManyRequests }

data class VerificationUiState(
    val isChecking: Boolean = false,
    /** Set when the user asked to check and the email is still unverified. */
    val stillUnverified: Boolean = false,
    val resend: ResendStatus = ResendStatus.Idle,
)

/**
 * Decides between the login flow, the verification screen and the main tabs from
 * [AuthRepository.authState], so signing in, verifying and signing out need no
 * explicit navigation.
 *
 * Signed-out users may choose demo mode, which keeps the in-memory behaviour the
 * app had before sign-in existed. It lasts until they ask to sign in, or the app
 * process ends.
 */
@HiltViewModel
class AuthGateViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val demoMode = savedState.getStateFlow(DEMO_MODE_KEY, false)

    val gateState: StateFlow<GateState> = combine(auth.authState, demoMode, ::toGateState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, GateState.Loading)

    private val _verification = MutableStateFlow(VerificationUiState())
    val verification: StateFlow<VerificationUiState> = _verification.asStateFlow()

    /** Use the app with on-device demo data, without an account. */
    fun enterDemoMode() {
        savedState[DEMO_MODE_KEY] = true
    }

    /** From demo mode: show the login screen. */
    fun requestSignIn() {
        savedState[DEMO_MODE_KEY] = false
    }

    /**
     * Asks Firebase whether the email has been verified. Called when the user taps
     * "I've verified" ([userInitiated]) and whenever the app returns to the foreground.
     */
    fun checkVerification(userInitiated: Boolean = true) {
        if (_verification.value.isChecking) return
        _verification.update { it.copy(isChecking = true, stillUnverified = false) }
        viewModelScope.launch {
            val verified = auth.refreshVerification()
            _verification.update { it.copy(isChecking = false, stillUnverified = userInitiated && !verified) }
        }
    }

    fun resendVerificationEmail() {
        if (_verification.value.resend == ResendStatus.Sending) return
        _verification.update { it.copy(resend = ResendStatus.Sending) }
        viewModelScope.launch {
            val status = when (val result = auth.sendVerificationEmail()) {
                is AuthResult.Success -> ResendStatus.Sent
                is AuthResult.Failure ->
                    if (result.error == AuthError.TooManyRequests) ResendStatus.TooManyRequests else ResendStatus.Failed
            }
            _verification.update { it.copy(resend = status) }
        }
    }

    /** Signs out and returns to the login screen, not to demo mode. */
    fun signOut() {
        savedState[DEMO_MODE_KEY] = false
        _verification.value = VerificationUiState()
        auth.signOut()
    }

    private companion object {
        const val DEMO_MODE_KEY = "demoMode"
    }
}

internal fun toGateState(auth: AuthState, demoMode: Boolean): GateState = when (auth) {
    AuthState.Loading -> GateState.Loading
    AuthState.Unavailable -> GateState.Main(signedIn = false)
    AuthState.SignedOut -> if (demoMode) GateState.Main(signedIn = false) else GateState.Authentication
    is AuthState.NeedsVerification -> GateState.VerifyEmail(auth.email)
    is AuthState.NotUmAccount -> GateState.NotUmAccount(auth.email)
    is AuthState.SignedIn -> GateState.Main(signedIn = true)
}
