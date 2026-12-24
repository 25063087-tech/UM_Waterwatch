package my.edu.um.waterwatch.core.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminWriteTest {
    @Test
    fun `each Firestore refusal has its own result`() {
        val expected = mapOf(
            "PERMISSION_DENIED" to AdminWrite.DENIED,
            "UNAVAILABLE" to AdminWrite.OFFLINE,
            "DEADLINE_EXCEEDED" to AdminWrite.OFFLINE,
            "ABORTED" to AdminWrite.CHANGED,
            "INTERNAL" to AdminWrite.FAILED,
            null to AdminWrite.FAILED,
        )
        expected.forEach { (code, result) -> assertEquals(code, result, adminWriteFailure(code)) }
    }

    @Test
    fun `an unexpected error is a failure, not a crash`() = runTest {
        assertEquals(AdminWrite.FAILED, adminWrite { error("broken") })
        assertEquals(AdminWrite.SAVED, adminWrite { AdminWrite.SAVED })
    }

    @Test
    fun `leaving the screen still cancels the write`() = runTest {
        val thrown = runCatching { adminWrite { throw CancellationException("left") } }.exceptionOrNull()
        assertTrue(thrown is CancellationException)
    }
}
