package my.edu.um.waterwatch.observe

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.observe.model.Observation
import javax.inject.Inject
import javax.inject.Singleton

/**
 * TEMPORARY mock. Keeps submissions in memory until Firestore is integrated.
 *
 * Nothing leaves the device and everything is lost when the process ends.
 * Submitting the same [Observation.localId] twice keeps one copy.
 */
@Singleton
class InMemoryObservationRepository @Inject constructor() : ObservationRepository {
    private val mutex = Mutex()
    private val stored = LinkedHashMap<String, Observation>()
    private val history = MutableStateFlow<List<Observation>>(emptyList())

    override suspend fun submit(observation: Observation): SaveOutcome {
        delay(SIMULATED_LATENCY_MS)
        mutex.withLock {
            stored[observation.localId] = observation
            history.value = stored.values.toList()
        }
        return SaveOutcome.DEMO_ONLY
    }

    /**
     * Every successfully stored item, oldest first, updated after each submit.
     * Failed submissions never reach [stored], so they never appear here.
     * Read-only: used by the Me tab.
     */
    fun observeSubmitted(): StateFlow<List<Observation>> = history.asStateFlow()

    suspend fun submitted(): List<Observation> = mutex.withLock { stored.values.toList() }

    private companion object {
        const val SIMULATED_LATENCY_MS = 600L
    }
}
