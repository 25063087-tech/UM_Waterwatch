package my.edu.um.waterwatch.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** FR1.3: what the app refuses before it asks the server. The server's own checks are in tools/rules-test. */
class RoleChangeRulesTest {
    @Test
    fun `an unknown email and the admin's own account are refused`() {
        assertEquals(RoleChangeError.NotFound, roleChangeRefusal("admin", emptyList()))
        assertEquals(RoleChangeError.OwnRole, roleChangeRefusal("admin", listOf("admin")))
        assertEquals(RoleChangeError.OwnRole, roleChangeRefusal("admin", listOf("old", "admin")))
        assertNull(roleChangeRefusal("admin", listOf("ali")))
    }

    @Test
    fun `server refusals are explained`() {
        assertEquals(RoleChangeError.PermissionDenied, roleChangeError("PERMISSION_DENIED"))
        assertEquals(RoleChangeError.Network, roleChangeError("UNAVAILABLE"))
        assertEquals(RoleChangeError.Unknown, roleChangeError(null))
    }
}
