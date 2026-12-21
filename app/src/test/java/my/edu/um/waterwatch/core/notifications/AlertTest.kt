package my.edu.um.waterwatch.core.notifications

import org.junit.Assert.*
import org.junit.Test

class AlertTest {
    @Test fun onlyVerifiedSessionsReceiveEventAlerts() {
        val event = mapOf("type" to "event_new")
        assertNull(Alert.forUser(event, null, false))
        assertEquals(Alert.EVENT, Alert.forUser(event, "member-a", false))
    }

    @Test fun oldTokensCannotShowAnotherReportersResult() {
        val notice = mapOf("type" to "incident_resolved", "recipientUid" to "reporter")
        assertNull(Alert.forUser(notice, "next-user", true))
        assertNull(Alert.forUser(notice - "recipientUid", "reporter", true))
        assertEquals(Alert.RESOLVED, Alert.forUser(notice, "reporter", false))
    }

    @Test fun unknownPayloadsAndRolesFailClosed() {
        assertNull(Alert.forUser(mapOf("route" to "incident/list"), "member", true))
        val data = mapOf("type" to "incident_new")
        for (role in listOf(null, "other", "member")) {
            assertNull(Alert.forUser(data, "member", isResponder(role)))
        }
        for (role in listOf("admin", "steward")) {
            assertEquals(Alert.INCIDENT, Alert.forUser(data, "responder", isResponder(role)))
        }
    }
}
