package my.edu.um.waterwatch.core.session

import my.edu.um.waterwatch.core.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR1.3 / TC-14: what each role may see. */
class RoleAccessTest {
    @Test
    fun `member cannot act as steward or admin`() {
        assertTrue(UserRole.MEMBER.canActAs(UserRole.MEMBER))
        assertFalse(UserRole.MEMBER.canActAs(UserRole.STEWARD))
        assertFalse(UserRole.MEMBER.canActAs(UserRole.ADMIN))
    }

    @Test
    fun `steward can act as member and steward but not admin`() {
        assertTrue(UserRole.STEWARD.canActAs(UserRole.MEMBER))
        assertTrue(UserRole.STEWARD.canActAs(UserRole.STEWARD))
        assertFalse(UserRole.STEWARD.canActAs(UserRole.ADMIN))
    }

    @Test
    fun `admin can act as every role`() {
        UserRole.entries.forEach { assertTrue(UserRole.ADMIN.canActAs(it)) }
    }

    @Test
    fun `stored values map to roles`() {
        assertEquals(UserRole.ADMIN, roleFromStored("admin"))
        assertEquals(UserRole.STEWARD, roleFromStored("steward"))
        assertEquals(UserRole.MEMBER, roleFromStored("member"))
    }

    @Test
    fun `missing or unknown role counts as member`() {
        assertEquals(UserRole.MEMBER, roleFromStored(null))
        assertEquals(UserRole.MEMBER, roleFromStored(""))
        assertEquals(UserRole.MEMBER, roleFromStored("superuser"))
        assertEquals(UserRole.MEMBER, roleFromStored("Admin"))
    }
}
