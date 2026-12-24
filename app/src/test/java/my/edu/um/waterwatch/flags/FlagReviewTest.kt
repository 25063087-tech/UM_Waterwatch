package my.edu.um.waterwatch.flags

import my.edu.um.waterwatch.core.model.FlagDecision
import my.edu.um.waterwatch.core.model.FlagReason
import my.edu.um.waterwatch.core.model.FlagStatus
import my.edu.um.waterwatch.core.model.ObservationFlag
import my.edu.um.waterwatch.core.model.SchemaFixtures
import my.edu.um.waterwatch.core.model.ServerTimestampSentinel
import my.edu.um.waterwatch.core.model.firestore.ObservationFlagCodec
import my.edu.um.waterwatch.core.model.storedByServerAt
import my.edu.um.waterwatch.flags.ui.toHistoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** FR6.2: the rules for flagging and reviewing, without Firebase. */
class FlagReviewTest {
    private val start: Instant = SchemaFixtures.serverTime
    private val observation = SchemaFixtures.observation

    private fun flag(
        by: String, minute: Long, observationId: String = observation.id, vararg decisions: FlagStatus,
        reason: FlagReason = FlagReason.INCORRECT,
    ) = ObservationFlag(
        observationId, by, reason, createdAt = start.plusSeconds(minute * 60),
        status = decisions.lastOrNull() ?: FlagStatus.OPEN,
        reviews = decisions.mapIndexed { i, status -> FlagDecision(status, "admin", start.plusSeconds(3600L + minute + i)) },
    )

    private fun review(vararg flags: ObservationFlag, exists: Boolean = true) =
        groupFlags(flags.toList(), mapOf(observation.id to observation.takeIf { exists })).single()

    @Test
    fun `a flag survives being stored and read back`() {
        val stored = ObservationFlagCodec.encode(SchemaFixtures.flag, ServerTimestampSentinel)
            .storedByServerAt(SchemaFixtures.serverTime)
        assertEquals(SchemaFixtures.flag, ObservationFlagCodec.decode(SchemaFixtures.flag.id, stored))
    }

    @Test
    fun `the same person flagging again gets the same id, another person does not`() {
        assertEquals(flag("ali", 0).id, flag("ali", 9, reason = FlagReason.OTHER).id)
        assertFalse(flag("ali", 0).id == flag("siti", 0).id)
    }

    @Test
    fun `a flag needs a reason, and other needs an explanation`() {
        assertFalse(isFlagComplete(null, "text"))
        assertTrue(isFlagComplete(FlagReason.INCORRECT, ""))
        assertFalse(isFlagComplete(FlagReason.OTHER, "   "))
        assertTrue(isFlagComplete(FlagReason.OTHER, "Wrong lake"))
        assertFalse(isFlagComplete(FlagReason.INCORRECT, "x".repeat(FLAG_NOTE_LIMIT + 1)))
    }

    @Test
    fun `flags on one observation are reviewed together, once each`() {
        val ali = flag("ali", 1)
        val review = review(flag("siti", 2), ali, ali)
        assertEquals(listOf("ali", "siti"), review.flags.map { it.reporterUid })
        assertEquals(FlagStatus.OPEN, review.status)
    }

    @Test
    fun `open observations come first, then the most recently flagged`() {
        val done = FlagStatus.DISMISSED
        val ids = groupFlags(
            listOf(flag("a", 1, "old-done", done), flag("a", 9, "new-done", done), flag("a", 2, "old-open"), flag("a", 3, "new-open")),
            emptyMap(),
        ).map { it.observationId }
        assertEquals(listOf("new-open", "old-open", "new-done", "old-done"), ids)
    }

    @Test
    fun `a new flag reopens a reviewed observation`() {
        assertEquals(FlagStatus.OPEN, review(flag("ali", 1, observation.id, FlagStatus.DISMISSED), flag("siti", 2)).status)
    }

    @Test
    fun `the latest decision counts and can only be reversed`() {
        val review = review(flag("ali", 1, observation.id, FlagStatus.UPHELD, FlagStatus.DISMISSED))
        assertEquals(FlagStatus.DISMISSED, review.status)
        assertEquals(listOf(FlagStatus.UPHELD), review.choices)
    }

    @Test
    fun `flags on an observation that is gone can only be dismissed`() {
        assertEquals(listOf(FlagStatus.DISMISSED), review(flag("ali", 1), exists = false).choices)
    }

    @Test
    fun `the stored reason is the admin's note, or what was reported`() {
        val review = review(flag("ali", 1), flag("siti", 2), flag("bob", 3, reason = FlagReason.WRONG_PLACE))
        assertEquals("Car park", storedFlagReason(review, " Car park "))
        assertEquals("incorrect, wrong_place", storedFlagReason(review, ""))
    }

    @Test
    fun `a decision by another admin is noticed`() {
        val shown = flag("ali", 1)
        assertTrue(shown.isUnchangedSince(shown))
        assertFalse(flag("ali", 1, observation.id, FlagStatus.UPHELD).isUnchangedSince(shown))
        // Decided twice since: the status matches again, the record does not.
        val once = flag("ali", 1, observation.id, FlagStatus.UPHELD)
        val thrice = flag("ali", 1, observation.id, FlagStatus.UPHELD, FlagStatus.DISMISSED, FlagStatus.UPHELD)
        assertFalse(thrice.isUnchangedSince(once))
    }

    @Test
    fun `only a photo service link is shown`() {
        val link = "https://drive.google.com/thumbnail?id=abc_1-2&sz=w1600"
        assertEquals(link, observation.copy(photoUrl = link).toHistoryItem("Jetty").photoUri)
        assertNull(observation.copy(photoUrl = "https://example.com/1.jpg").toHistoryItem("Jetty").photoUri)
        assertNull(observation.copy(photoUrl = "file:///data/secret").toHistoryItem("Jetty").photoUri)
    }
}
