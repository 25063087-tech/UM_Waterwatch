package my.edu.um.waterwatch.auth

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---------- Gate: which part of the app is shown ----------

    @Test
    fun `gate follows the authentication state`() {
        assertEquals(GateState.Loading, toGateState(AuthState.Loading, demoMode = false))
        assertEquals(GateState.Authentication, toGateState(AuthState.SignedOut, demoMode = false))
        assertEquals(GateState.VerifyEmail("a@um.edu.my"), toGateState(AuthState.NeedsVerification("a@um.edu.my"), false))
        assertEquals(GateState.NotUmAccount("a@gmail.com"), toGateState(AuthState.NotUmAccount("a@gmail.com"), false))
        assertEquals(GateState.Main(signedIn = true), toGateState(AuthState.SignedIn("u", "a@um.edu.my"), false))
    }

    @Test
    fun `builds without Firebase go straight to the demo tabs`() {
        assertEquals(GateState.Main(signedIn = false), toGateState(AuthState.Unavailable, demoMode = false))
    }

    @Test
    fun `demo mode opens the tabs only while signed out, never past verification`() {
        assertEquals(GateState.Main(signedIn = false), toGateState(AuthState.SignedOut, demoMode = true))
        assertEquals(GateState.VerifyEmail("a@um.edu.my"), toGateState(AuthState.NeedsVerification("a@um.edu.my"), true))
        assertEquals(GateState.Main(signedIn = true), toGateState(AuthState.SignedIn("u", "a@um.edu.my"), true))
    }

    @Test
    fun `entering and leaving demo mode`() = runTest(dispatcher) {
        val gate = AuthGateViewModel(FakeAuthRepository(AuthState.SignedOut), SavedStateHandle())
        advanceUntilIdle()
        assertEquals(GateState.Authentication, gate.gateState.value)

        gate.enterDemoMode()
        advanceUntilIdle()
        assertEquals(GateState.Main(signedIn = false), gate.gateState.value)

        gate.requestSignIn()
        advanceUntilIdle()
        assertEquals(GateState.Authentication, gate.gateState.value)
    }

    @Test
    fun `a remembered session opens the tabs without the login screen`() = runTest(dispatcher) {
        val gate = AuthGateViewModel(FakeAuthRepository(AuthState.SignedIn("u1", "a@um.edu.my")), SavedStateHandle())
        advanceUntilIdle()
        assertEquals(GateState.Main(signedIn = true), gate.gateState.value)
    }

    @Test
    fun `signing out returns to the login screen, not demo mode`() = runTest(dispatcher) {
        val auth = FakeAuthRepository(AuthState.SignedOut)
        val gate = AuthGateViewModel(auth, SavedStateHandle())
        gate.enterDemoMode()
        auth.state.value = AuthState.SignedIn("u1", "a@um.edu.my")
        advanceUntilIdle()
        assertEquals(GateState.Main(signedIn = true), gate.gateState.value)

        gate.signOut()
        advanceUntilIdle()

        assertEquals(1, auth.signOutCalls)
        assertEquals(GateState.Authentication, gate.gateState.value)
    }

    @Test
    fun `an unverified user can sign out from the verification screen`() = runTest(dispatcher) {
        val auth = FakeAuthRepository(AuthState.NeedsVerification("a@um.edu.my"))
        val gate = AuthGateViewModel(auth, SavedStateHandle())
        advanceUntilIdle()
        gate.signOut()
        advanceUntilIdle()
        assertEquals(GateState.Authentication, gate.gateState.value)
    }

    @Test
    fun `checking verification before the link is opened keeps the user on the verification screen`() =
        runTest(dispatcher) {
            val auth = FakeAuthRepository(AuthState.NeedsVerification("a@um.edu.my"))
            val gate = AuthGateViewModel(auth, SavedStateHandle())

            gate.checkVerification(userInitiated = true)
            advanceUntilIdle()

            assertEquals(GateState.VerifyEmail("a@um.edu.my"), gate.gateState.value)
            assertTrue(gate.verification.value.stillUnverified)
            assertFalse(gate.verification.value.isChecking)
        }

    @Test
    fun `automatic checks on returning to the app do not show the not-yet message`() = runTest(dispatcher) {
        val gate = AuthGateViewModel(FakeAuthRepository(AuthState.NeedsVerification("a@um.edu.my")), SavedStateHandle())
        gate.checkVerification(userInitiated = false)
        advanceUntilIdle()
        assertFalse(gate.verification.value.stillUnverified)
    }

    @Test
    fun `after verifying, the refreshed status opens the tabs`() = runTest(dispatcher) {
        val auth = FakeAuthRepository(AuthState.NeedsVerification("a@um.edu.my"))
        val gate = AuthGateViewModel(auth, SavedStateHandle())
        auth.verifiedOnServer = true

        gate.checkVerification(userInitiated = true)
        advanceUntilIdle()

        assertEquals(GateState.Main(signedIn = true), gate.gateState.value)
        assertFalse(gate.verification.value.stillUnverified)
    }

    @Test
    fun `resending the verification email reports the outcome`() = runTest(dispatcher) {
        val auth = FakeAuthRepository(AuthState.NeedsVerification("a@um.edu.my"))
        val gate = AuthGateViewModel(auth, SavedStateHandle())

        gate.resendVerificationEmail()
        advanceUntilIdle()
        assertEquals(ResendStatus.Sent, gate.verification.value.resend)
        assertEquals(1, auth.verificationEmailsSent)

        auth.sendVerificationResult = AuthResult.Failure(AuthError.TooManyRequests)
        gate.resendVerificationEmail()
        advanceUntilIdle()
        assertEquals(ResendStatus.TooManyRequests, gate.verification.value.resend)

        auth.sendVerificationResult = AuthResult.Failure(AuthError.Network)
        gate.resendVerificationEmail()
        advanceUntilIdle()
        assertEquals(ResendStatus.Failed, gate.verification.value.resend)
    }

    // ---------- Login ----------

    @Test
    fun `login shows field errors only after the first attempt and does not call Firebase`() = runTest(dispatcher) {
        val auth = FakeAuthRepository()
        val login = LoginViewModel(auth)
        assertNull(login.uiState.value.emailError)

        login.submit()
        advanceUntilIdle()

        assertEquals(EmailError.Empty, login.uiState.value.emailError)
        assertTrue(login.uiState.value.passwordMissing)
        assertTrue(auth.signInCalls.isEmpty())
    }

    @Test
    fun `login refuses a non-UM email before contacting Firebase`() = runTest(dispatcher) {
        val auth = FakeAuthRepository()
        val login = LoginViewModel(auth)
        login.onEmailChange("ali@gmail.com")
        login.onPasswordChange("whatever1!")
        login.submit()
        advanceUntilIdle()

        assertEquals(EmailError.NotUmEmail, login.uiState.value.emailError)
        assertTrue(auth.signInCalls.isEmpty())
    }

    @Test
    fun `login sends the credentials and shows Firebase errors`() = runTest(dispatcher) {
        val auth = FakeAuthRepository().apply { signInResult = AuthResult.Failure(AuthError.InvalidCredentials) }
        val login = LoginViewModel(auth)
        login.onEmailChange("ali@siswa.um.edu.my")
        login.onPasswordChange("Wrong-pass1")

        login.submit()
        assertTrue(login.uiState.value.isSubmitting)
        advanceUntilIdle()

        assertEquals(listOf("ali@siswa.um.edu.my" to "Wrong-pass1"), auth.signInCalls)
        assertFalse(login.uiState.value.isSubmitting)
        assertEquals(AuthError.InvalidCredentials, login.uiState.value.error)

        login.onPasswordChange("Right-pass1")
        assertNull("typing clears the error", login.uiState.value.error)
    }

    @Test
    fun `password visibility toggles`() {
        val login = LoginViewModel(FakeAuthRepository())
        assertFalse(login.uiState.value.passwordVisible)
        login.onTogglePasswordVisibility()
        assertTrue(login.uiState.value.passwordVisible)
    }

    // ---------- Sign-up ----------

    private fun filledSignUp(registration: AccountRegistration) = SignUpViewModel(registration).apply {
        onNameChange(" Aisyah ")
        onAgeChange("21")
        onEmailChange("Aisyah@Siswa.UM.edu.my")
        onPasswordChange("Water2026!")
        onConfirmPasswordChange("Water2026!")
    }

    @Test
    fun `sign-up with valid details creates the account, the profile and sends the verification email`() =
        runTest(dispatcher) {
            val auth = FakeAuthRepository()
            val profiles = FakeUserProfileRepository()
            val signUp = filledSignUp(AccountRegistration(auth, profiles))

            signUp.submit()
            advanceUntilIdle()

            assertEquals(listOf("Aisyah@Siswa.UM.edu.my" to "Water2026!"), auth.createAccountCalls)
            val (uid, email, details) = profiles.createCalls.single()
            assertEquals("new-uid", uid)
            assertEquals("aisyah@siswa.um.edu.my", email)
            assertEquals("Aisyah", details.name)
            assertEquals(21, details.age)
            assertNull(details.bio)
            assertEquals(1, auth.verificationEmailsSent)
            assertEquals(AuthState.NeedsVerification("aisyah@siswa.um.edu.my"), auth.state.value)
            assertNull(signUp.uiState.value.error)
        }

    @Test
    fun `sign-up rejects a non-UM email without creating an account`() = runTest(dispatcher) {
        val auth = FakeAuthRepository()
        val signUp = filledSignUp(AccountRegistration(auth, FakeUserProfileRepository()))
        signUp.onEmailChange("aisyah@gmail.com")

        signUp.submit()
        advanceUntilIdle()

        assertEquals(EmailError.NotUmEmail, signUp.uiState.value.emailError)
        assertTrue(auth.createAccountCalls.isEmpty())
    }

    @Test
    fun `sign-up rejects a weak password and lists what is missing`() = runTest(dispatcher) {
        val auth = FakeAuthRepository()
        val signUp = filledSignUp(AccountRegistration(auth, FakeUserProfileRepository()))
        signUp.onPasswordChange("water")
        signUp.onConfirmPasswordChange("water")

        signUp.submit()
        advanceUntilIdle()

        assertTrue(signUp.uiState.value.passwordInvalid)
        assertEquals(
            setOf(PasswordRule.MinLength, PasswordRule.Digit, PasswordRule.Special),
            signUp.uiState.value.unmetPasswordRules,
        )
        assertTrue(auth.createAccountCalls.isEmpty())
    }

    @Test
    fun `sign-up rejects mismatched passwords`() = runTest(dispatcher) {
        val auth = FakeAuthRepository()
        val signUp = filledSignUp(AccountRegistration(auth, FakeUserProfileRepository()))
        signUp.onConfirmPasswordChange("Water2026?")
        assertTrue("shown while typing", signUp.uiState.value.confirmMismatch)

        signUp.submit()
        advanceUntilIdle()

        assertTrue(auth.createAccountCalls.isEmpty())
        signUp.onConfirmPasswordChange("Water2026!")
        assertFalse(signUp.uiState.value.confirmMismatch)
    }

    @Test
    fun `sign-up checks name and age`() = runTest(dispatcher) {
        val auth = FakeAuthRepository()
        val signUp = filledSignUp(AccountRegistration(auth, FakeUserProfileRepository()))
        signUp.onNameChange("  ")
        signUp.onAgeChange("9")

        signUp.submit()
        advanceUntilIdle()

        assertEquals(NameError.Empty, signUp.uiState.value.nameError)
        assertEquals(AgeError.OutOfRange, signUp.uiState.value.ageError)
        assertTrue(auth.createAccountCalls.isEmpty())
    }

    @Test
    fun `age field keeps digits only`() {
        val signUp = SignUpViewModel(AccountRegistration(FakeAuthRepository(), FakeUserProfileRepository()))
        signUp.onAgeChange("2a1.5")
        assertEquals("215", signUp.uiState.value.age)
    }

    @Test
    fun `sign-up shows an account that already exists`() = runTest(dispatcher) {
        val auth = FakeAuthRepository().apply { createAccountResult = AuthResult.Failure(AuthError.EmailAlreadyInUse) }
        val profiles = FakeUserProfileRepository()
        val signUp = filledSignUp(AccountRegistration(auth, profiles))

        signUp.submit()
        advanceUntilIdle()

        assertEquals(AuthError.EmailAlreadyInUse, signUp.uiState.value.error)
        assertTrue(profiles.createCalls.isEmpty())
        assertEquals(0, auth.verificationEmailsSent)
    }

    @Test
    fun `a failed profile write does not block registration or the verification email`() = runTest(dispatcher) {
        val auth = FakeAuthRepository()
        val profiles = FakeUserProfileRepository().apply { failWrites = true }

        val outcome = AccountRegistration(auth, profiles).register(SignUpRequest("Aisyah", 21, "a@um.edu.my", "Water2026!"))

        assertEquals(RegistrationOutcome.Registered(profileSaved = false, verificationEmailSent = true), outcome)
        assertEquals(1, auth.verificationEmailsSent)
    }

    @Test
    fun `a failed verification email is reported so the user can resend it`() = runTest(dispatcher) {
        val auth = FakeAuthRepository().apply { sendVerificationResult = AuthResult.Failure(AuthError.Network) }

        val outcome = AccountRegistration(auth, FakeUserProfileRepository())
            .register(SignUpRequest("Aisyah", 21, "a@um.edu.my", "Water2026!"))

        assertEquals(RegistrationOutcome.Registered(profileSaved = true, verificationEmailSent = false), outcome)
    }
}
