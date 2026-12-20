package my.edu.um.waterwatch.core.data

/**
 * Where a report ended up after the user tapped Submit (NFR2).
 *
 * The app must never claim a report reached the server when it is only waiting on
 * the phone, so the screens show a different message for each value.
 */
enum class SaveOutcome {
    /** The server confirmed the write. */
    SAVED_TO_SERVER,

    /**
     * Firestore kept the write on the phone because the server did not answer in
     * time (usually offline). The SDK sends it automatically, even after the app
     * restarts.
     */
    WAITING_TO_SYNC,

    /** Demo mode or a build without Firebase: kept in memory only and never sent. */
    DEMO_ONLY,
}
