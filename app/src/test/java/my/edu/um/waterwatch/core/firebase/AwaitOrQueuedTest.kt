package my.edu.um.waterwatch.core.firebase

import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.test.runTest
import my.edu.um.waterwatch.core.data.SaveOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/**
 * NFR2: a write the server confirms is SAVED_TO_SERVER; one still unanswered after
 * [SERVER_ACK_TIMEOUT_MS] is WAITING_TO_SYNC; a refusal is thrown, never hidden.
 * runTest skips the timeout in virtual time, so these tests do not wait 5 seconds.
 */
class AwaitOrQueuedTest {
    @Test
    fun serverConfirmed_isSavedToServer() = runTest {
        assertEquals(SaveOutcome.SAVED_TO_SERVER, Tasks.forResult<Void>(null).awaitOrQueued())
    }

    @Test
    fun noAnswerBeforeTheTimeout_isWaitingToSync() = runTest {
        val neverAnswered = TaskCompletionSource<Void>().task

        assertEquals(SaveOutcome.WAITING_TO_SYNC, neverAnswered.awaitOrQueued())
    }

    @Test
    fun refusal_isThrown() = runTest {
        val refusal = IllegalStateException("refused")

        try {
            Tasks.forException<Void>(refusal).awaitOrQueued()
            fail("A refused write must not count as saved")
        } catch (thrown: IllegalStateException) {
            // Coroutines may rethrow a copy of the exception with a fuller stack trace.
            assertEquals(refusal.message, thrown.message)
        }
    }
}
