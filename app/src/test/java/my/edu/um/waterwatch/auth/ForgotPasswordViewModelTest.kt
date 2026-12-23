package my.edu.um.waterwatch.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** FR1.2 / TC-13: the password reset form. */
@OptIn(ExperimentalCoroutinesApi::class)
class ForgotPasswordViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `non-UM email is refused without contacting Firebase`() {
        val repo = ResetFakeAuth()
        val vm = ForgotPasswordViewModel(repo)
        vm.onEmailChange("ali@gmail.com")
        vm.submit()
        assertEquals(EmailError.NotUmEmail, vm.uiState.value.emailError)
        assertTrue(repo.resetCalls.isEmpty())
    }

    @Test
    fun `look-alike domain is refused`() {
        val repo = ResetFakeAuth()
        val vm = ForgotPasswordViewModel(repo)
        vm.onEmailChange("ali@um.edu.my.evil.com")
        vm.submit()
        assertEquals(EmailError.NotUmEmail, vm.uiState.value.emailError)
        assertTrue(repo.resetCalls.isEmpty())
    }

    @Test
    fun `empty email shows a field error`() {
        val repo = ResetFakeAuth()
        val vm = ForgotPasswordViewModel(repo)
        vm.submit()
        assertEquals(EmailError.Empty, vm.uiState.value.emailError)
        assertTrue(repo.resetCalls.isEmpty())
    }

    @Test
    fun `UM email is trimmed and lower-cased, then the link is requested`() {
        val repo = ResetFakeAuth()
        val vm = ForgotPasswordViewModel(repo)
        vm.onEmailChange("  Ali@SISWA.um.edu.my ")
        vm.submit()
        assertEquals(listOf("ali@siswa.um.edu.my"), repo.resetCalls)
        assertEquals("ali@siswa.um.edu.my", vm.uiState.value.sentTo)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `unknown account is reported`() {
        val repo = ResetFakeAuth(AuthResult.Failure(AuthError.InvalidCredentials))
        val vm = ForgotPasswordViewModel(repo)
        vm.onEmailChange("nobody@siswa.um.edu.my")
        vm.submit()
        assertTrue(vm.uiState.value.noAccount)
        assertNull(vm.uiState.value.sentTo)
    }

    @Test
    fun `network failure is reported and editing clears it`() {
        val repo = ResetFakeAuth(AuthResult.Failure(AuthError.Network))
        val vm = ForgotPasswordViewModel(repo)
        vm.onEmailChange("ali@siswa.um.edu.my")
        vm.submit()
        assertEquals(AuthError.Network, vm.uiState.value.error)
        vm.onEmailChange("ali@siswa.um.edu.my ")
        assertNull(vm.uiState.value.error)
    }
}

private class ResetFakeAuth(
    private val result: AuthResult<Unit> = AuthResult.Success(Unit),
) : AuthRepository {
    val resetCalls = mutableListOf<String>()

    override val authState: Flow<AuthState> = flowOf(AuthState.SignedOut)

    override suspend fun signIn(email: String, password: String): AuthResult<Unit> =
        AuthResult.Failure(AuthError.Unknown)

    override suspend fun createAccount(email: String, password: String): AuthResult<NewAccount> =
        AuthResult.Failure(AuthError.Unknown)

    override suspend fun sendVerificationEmail(): AuthResult<Unit> = AuthResult.Failure(AuthError.Unknown)

    override suspend fun refreshVerification(): Boolean = false

    override fun signOut() = Unit

    override suspend fun sendPasswordReset(email: String): AuthResult<Unit> {
        resetCalls += email
        return result
    }
}
