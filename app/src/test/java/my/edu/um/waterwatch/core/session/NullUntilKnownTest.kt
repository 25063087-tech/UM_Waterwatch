package my.edu.um.waterwatch.core.session

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import my.edu.um.waterwatch.core.firebase.nullUntilKnown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** FR1.3: how screens follow a role that loads slowly, changes or cannot be read. */
@OptIn(ExperimentalCoroutinesApi::class)
class NullUntilKnownTest {
    @Test
    fun `failed or stalled role lookup gives no extra rights`() = runTest {
        assertEquals(listOf(null), flow<String?> { throw IOException("offline") }.nullUntilKnown(3_000).toList())
        assertNull(flow<String?> { awaitCancellation() }.nullUntilKnown(3_000).first())
    }

    @Test
    fun `a role that is already known comes first, without a null before it`() = runTest {
        assertEquals(listOf("admin"), flowOf("admin").nullUntilKnown(3_000).toList())
    }

    @Test
    fun `a role change and a late role both arrive`() = runTest {
        val changing = flow { emit("member"); delay(10); emit("admin") }
        assertEquals(listOf("member", "admin"), changing.nullUntilKnown(3_000).toList())
        val late = flow { delay(5_000); emit("steward") }
        assertEquals(listOf(null, "steward"), late.nullUntilKnown(3_000).toList())
    }

    @Test
    fun `losing access later takes the role away`() = runTest {
        val revoked = flow { emit("admin"); delay(10); throw IOException("denied") }
        assertEquals(listOf("admin", null), revoked.nullUntilKnown(3_000).toList())
    }

    @Test
    fun `cancelling the subscription stops the lookup`() = runTest {
        var stopped = false
        val job = launch {
            flow<String?> { awaitCancellation() }.onCompletion { stopped = true }.nullUntilKnown(3_000).toList()
        }
        runCurrent()
        job.cancel()
        runCurrent()
        assertTrue(stopped)
    }
}
