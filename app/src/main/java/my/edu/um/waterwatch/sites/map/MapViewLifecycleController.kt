package my.edu.um.waterwatch.sites.map

import androidx.lifecycle.Lifecycle

/**
 * Drives a MapView through its lifecycle one step at a time.
 *
 * Calls always happen in order (start before resume, pause before stop, stop
 * before destroy) and never twice. That matters because the map is torn down
 * from two places: the host lifecycle reaching DESTROYED, and Compose disposing
 * the map when the user leaves the Map tab. Whichever comes first wins; the
 * second is ignored.
 *
 * The MapView's onCreate is called when the view is built, so this starts at CREATED.
 */
class MapViewLifecycleController(private val callbacks: Callbacks) {
    interface Callbacks {
        fun onStart()

        fun onResume()

        fun onPause()

        fun onStop()

        fun onDestroy()
    }

    var state: Lifecycle.State = Lifecycle.State.CREATED
        private set

    fun moveTo(target: Lifecycle.State) {
        if (state == Lifecycle.State.DESTROYED) return
        val desired = if (target == Lifecycle.State.INITIALIZED) Lifecycle.State.CREATED else target

        while (state != desired && state != Lifecycle.State.DESTROYED) {
            state = when {
                state == Lifecycle.State.CREATED && desired == Lifecycle.State.DESTROYED -> {
                    callbacks.onDestroy()
                    Lifecycle.State.DESTROYED
                }
                state < desired && state == Lifecycle.State.CREATED -> {
                    callbacks.onStart()
                    Lifecycle.State.STARTED
                }
                state < desired && state == Lifecycle.State.STARTED -> {
                    callbacks.onResume()
                    Lifecycle.State.RESUMED
                }
                state == Lifecycle.State.RESUMED -> {
                    callbacks.onPause()
                    Lifecycle.State.STARTED
                }
                else -> {
                    callbacks.onStop()
                    Lifecycle.State.CREATED
                }
            }
        }
    }
}
