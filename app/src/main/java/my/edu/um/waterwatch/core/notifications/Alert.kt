package my.edu.um.waterwatch.core.notifications

/** Proposed data-only FCM contract for Track 2. Never use remote text or a URI for navigation. */
internal enum class Alert(val wire: String) {
    EVENT("event_new"),
    INCIDENT("incident_new"),
    RESOLVED("incident_resolved");

    companion object {
        fun forUser(data: Map<String, String>, uid: String?, respondsToIncidents: Boolean): Alert? {
            if (uid == null) return null
            return when (data["type"]) {
                EVENT.wire -> EVENT
                INCIDENT.wire -> INCIDENT.takeIf { respondsToIncidents }
                RESOLVED.wire -> RESOLVED.takeIf { data["recipientUid"] == uid }
                else -> null
            }
        }
    }
}

internal const val EVENT_TOPIC = "waterwatch_events"
internal const val INCIDENT_TOPIC = "waterwatch_responders"

internal fun isResponder(role: String?): Boolean = role == "admin" || role == "steward"
