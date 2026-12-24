package my.edu.um.waterwatch.sites

import my.edu.um.waterwatch.core.model.ConditionReason
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.LitterLevel
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.core.model.WaterClarity
import my.edu.um.waterwatch.core.model.WaterColour
import my.edu.um.waterwatch.core.model.WaterSmell
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** FR4.1. The cases match tools/seed/test/condition.test.js, except the ones about incidents. */
class ConditionRuleTest {
    private val now = Instant.parse("2026-12-13T04:00:00Z")
    private val clean = Observation(
        id = "o", siteId = "a", uid = "u",
        colour = WaterColour.CLEAR, clarity = WaterClarity.CLEAR, smell = WaterSmell.NONE, litter = LitterLevel.NONE,
        film = false, algae = false, deadFish = false,
        position = Coordinates(3.12, 101.65), distanceFromSiteM = 5.0, offSiteFlag = false,
        deviceTime = now.minus(Duration.ofDays(1)), createdAt = now.minus(Duration.ofDays(1)),
    )

    private fun assess(vararg observations: Observation) = assessCondition(observations.toList(), now)

    @Test
    fun `no data with fewer than three observations (TC-07)`() {
        assertEquals(ConditionAssessment(SiteCondition.NO_DATA, ConditionReason.TOO_FEW_OBSERVATIONS, 0), assess())
        assertEquals(ConditionAssessment(SiteCondition.NO_DATA, ConditionReason.TOO_FEW_OBSERVATIONS, 2), assess(clean, clean))
    }

    @Test
    fun `good with three clean observations`() {
        assertEquals(ConditionAssessment(SiteCondition.GOOD, ConditionReason.NO_ISSUES, 3), assess(clean, clean, clean))
    }

    @Test
    fun `concern with three reports of a lot of litter (TC-06), but not with two`() {
        val littered = clean.copy(litter = LitterLevel.A_LOT)
        assertEquals(
            ConditionAssessment(SiteCondition.CONCERN, ConditionReason.HEAVY_LITTER, 3),
            assess(littered, littered, littered),
        )
        assertEquals(SiteCondition.GOOD, assess(littered, littered, clean).condition)
    }

    @Test
    fun `one film or dead fish report is enough for concern`() {
        listOf(clean.copy(film = true), clean.copy(deadFish = true)).forEach {
            assertEquals(ConditionAssessment(SiteCondition.CONCERN, ConditionReason.POLLUTION_SIGNS, 1), assess(it))
        }
    }

    @Test
    fun `watch with three warning signs of any kind`() {
        val signs = listOf(
            clean.copy(algae = true), clean.copy(smell = WaterSmell.SEWAGE), clean.copy(smell = WaterSmell.CHEMICAL),
            clean.copy(colour = WaterColour.GREY), clean.copy(litter = LitterLevel.SOME),
        )
        signs.forEach { sign ->
            assertEquals(
                ConditionAssessment(SiteCondition.WATCH, ConditionReason.WARNING_SIGNS, 3), assess(sign, sign, sign),
            )
        }
        assertEquals(SiteCondition.WATCH, assess(signs[0], signs[1], signs[3]).condition)
        assertEquals(SiteCondition.GOOD, assess(signs[0], signs[1], clean).condition)
    }

    @Test
    fun `green or brown water and an earthy smell are not warning signs`() {
        val result = assess(
            clean.copy(colour = WaterColour.GREEN), clean.copy(colour = WaterColour.BROWN),
            clean.copy(smell = WaterSmell.EARTHY),
        )
        assertEquals(SiteCondition.GOOD, result.condition)
    }

    @Test
    fun `flagged observations and those older than fourteen days are left out`() {
        val edge = now.minus(Duration.ofDays(14))
        val result = assess(
            clean.copy(film = true, flagged = true),
            clean.copy(film = true, createdAt = edge.minusMillis(1)),
            clean.copy(createdAt = edge), clean, clean,
        )
        assertEquals(ConditionAssessment(SiteCondition.GOOD, ConditionReason.NO_ISSUES, 3), result)
    }

    @Test
    fun `server time decides, and device time stands in until a report syncs`() {
        val old = now.minus(Duration.ofDays(20))
        assertEquals(1, assess(clean.copy(deviceTime = old)).observationCount)
        assertEquals(1, assess(clean.copy(createdAt = null)).observationCount)
        assertEquals(0, assess(clean.copy(createdAt = null, deviceTime = old)).observationCount)
    }

    @Test
    fun `the map and the site page give a site the same condition, from its own observations`() {
        val position = Coordinates(3.12, 101.65)
        val all = listOf(clean, clean, clean, clean.copy(siteId = "b", film = true))
        // A stored condition is replaced: it may be from an old seed run.
        val pins = listOf("a", "b", "c").map { ObservationSite(it, it, position, SiteCondition.WATCH) }.assessedFrom(all, now)
        assertEquals(listOf(SiteCondition.GOOD, SiteCondition.CONCERN, SiteCondition.NO_DATA), pins.map { it.condition })
        pins.forEach { pin ->
            val page = Site(pin.id, pin.id, "w", position, condition = SiteCondition.WATCH)
                .assessedFrom(all.filter { it.siteId == pin.id }, now)
            assertEquals(pin.condition, page.condition)
        }
    }
}
