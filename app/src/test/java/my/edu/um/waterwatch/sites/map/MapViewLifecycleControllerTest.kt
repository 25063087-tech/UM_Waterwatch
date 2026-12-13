package my.edu.um.waterwatch.sites.map

import androidx.lifecycle.Lifecycle.State
import org.junit.Assert.assertEquals
import org.junit.Test

class MapViewLifecycleControllerTest {
    private val calls = mutableListOf<String>()
    private val controller = MapViewLifecycleController(
        object : MapViewLifecycleController.Callbacks {
            override fun onStart() { calls += "start" }

            override fun onResume() { calls += "resume" }

            override fun onPause() { calls += "pause" }

            override fun onStop() { calls += "stop" }

            override fun onDestroy() { calls += "destroy" }
        },
    )

    @Test
    fun joiningAResumedHost_startsThenResumes() {
        controller.moveTo(State.RESUMED)

        assertEquals(listOf("start", "resume"), calls)
    }

    @Test
    fun backgroundAndForeground_pauseStopThenStartResume() {
        controller.moveTo(State.RESUMED)
        calls.clear()

        controller.moveTo(State.STARTED)
        controller.moveTo(State.CREATED)
        controller.moveTo(State.STARTED)
        controller.moveTo(State.RESUMED)

        assertEquals(listOf("pause", "stop", "start", "resume"), calls)
    }

    @Test
    fun leavingTheTabWhileResumed_tearsDownInOrder() {
        controller.moveTo(State.RESUMED)
        calls.clear()

        controller.moveTo(State.DESTROYED)

        assertEquals(listOf("pause", "stop", "destroy"), calls)
        assertEquals(State.DESTROYED, controller.state)
    }

    @Test
    fun destroyFromHostAndFromDispose_destroysOnlyOnce() {
        controller.moveTo(State.RESUMED)
        controller.moveTo(State.DESTROYED)
        calls.clear()

        controller.moveTo(State.DESTROYED)
        controller.moveTo(State.RESUMED)

        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun repeatedStates_doNotRepeatCallbacks() {
        controller.moveTo(State.RESUMED)
        controller.moveTo(State.RESUMED)
        controller.moveTo(State.INITIALIZED)
        controller.moveTo(State.CREATED)

        assertEquals(listOf("start", "resume", "pause", "stop"), calls)
    }
}
