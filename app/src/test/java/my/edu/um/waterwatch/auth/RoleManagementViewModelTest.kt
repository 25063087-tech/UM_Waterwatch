package my.edu.um.waterwatch.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import my.edu.um.waterwatch.core.model.UserRole
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** FR1.3: the admin's role management form. */
@OptIn(ExperimentalCoroutinesApi::class)
class RoleManagementViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `steward is chosen by default`() {
        assertEquals(UserRole.STEWARD, RoleManagementViewModel(RecordingRoleService()).uiState.value.newRole)
    }

    @Test
    fun `non-UM email is refused without calling the service`() {
        val service = RecordingRoleService()
        val vm = RoleManagementViewModel(service)
        vm.onEmailChange("ali@gmail.com")
        vm.submit()
        assertEquals(EmailError.NotUmEmail, vm.uiState.value.emailError)
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `email is trimmed and lower-cased, then the role is sent`() {
        val service = RecordingRoleService()
        val vm = RoleManagementViewModel(service)
        vm.onEmailChange("  Ali@SISWA.um.edu.my ")
        vm.submit()
        assertEquals(listOf("ali@siswa.um.edu.my" to UserRole.STEWARD), service.calls)
        assertEquals(
            RoleManagementResult.Changed("ali@siswa.um.edu.my", UserRole.STEWARD),
            vm.uiState.value.result,
        )
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `a user can be returned to member`() {
        val service = RecordingRoleService()
        val vm = RoleManagementViewModel(service)
        vm.onEmailChange("ali@siswa.um.edu.my")
        vm.onRoleChange(UserRole.MEMBER)
        vm.submit()
        assertEquals(listOf("ali@siswa.um.edu.my" to UserRole.MEMBER), service.calls)
    }

    @Test
    fun `admin cannot be handed out from the app`() {
        val vm = RoleManagementViewModel(RecordingRoleService())
        vm.onRoleChange(UserRole.ADMIN)
        assertEquals(UserRole.STEWARD, vm.uiState.value.newRole)
    }

    @Test
    fun `server errors are reported`() {
        listOf(
            RoleChangeError.NotFound,
            RoleChangeError.PermissionDenied,
            RoleChangeError.Network,
            RoleChangeError.NotAvailable,
        ).forEach { error ->
            val vm = RoleManagementViewModel(RecordingRoleService(RoleChangeResult.Failure(error)))
            vm.onEmailChange("ali@siswa.um.edu.my")
            vm.submit()
            assertEquals(RoleManagementResult.Failed(error), vm.uiState.value.result)
        }
    }

    @Test
    fun `the placeholder service never reports a promotion`() {
        val vm = RoleManagementViewModel(StubRoleAdminService())
        vm.onEmailChange("ali@siswa.um.edu.my")
        vm.submit()
        assertEquals(RoleManagementResult.Failed(RoleChangeError.NotAvailable), vm.uiState.value.result)
    }

    @Test
    fun `editing the form clears the previous result`() {
        val vm = RoleManagementViewModel(RecordingRoleService())
        vm.onEmailChange("ali@siswa.um.edu.my")
        vm.submit()
        vm.onEmailChange("ali@siswa.um.edu.my ")
        assertEquals(null, vm.uiState.value.result)
    }
}

private class RecordingRoleService(
    private val result: RoleChangeResult = RoleChangeResult.Success,
) : RoleAdminService {
    val calls = mutableListOf<Pair<String, UserRole>>()

    override suspend fun setRole(email: String, role: UserRole): RoleChangeResult {
        calls += email to role
        return result
    }
}
