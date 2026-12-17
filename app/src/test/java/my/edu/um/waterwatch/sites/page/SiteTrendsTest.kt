package my.edu.um.waterwatch.sites.page

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.LitterLevel
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.WaterClarity
import my.edu.um.waterwatch.core.model.WaterColour
import my.edu.um.waterwatch.core.model.WaterSmell
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SiteTrendsTest {
    private val now = Instant.parse("2026-12-14T02:00:00Z")

    @Test
    fun malaysianMondayStartsANewWeekAndEmptyIsDistinctFromZeroReports() {
        val before = at("2026-12-13T15:59:59Z", litter = LitterLevel.SOME)
        val after = at("2026-12-13T16:00:00Z")
        val result = weeklyTrends(listOf(before, after), now)

        assertEquals(8, result.size)
        assertEquals(LocalDate.parse("2026-12-14"), result.last().start)
        assertEquals(1, result[result.lastIndex - 1].count(TrendMetric.LITTER))
        assertEquals(WeekTrend(LocalDate.parse("2026-12-14"), 1, 0, 0, 0), result.last())
        assertEquals(0, result.first().observations)
        assertEquals(Instant.parse("2026-10-25T16:00:00Z"), trendWindowStart(now))
    }

    @Test
    fun ignoresFlaggedAndFutureObservationsAndCountsEachMetricIndependently() {
        val current = at("2026-12-14T01:00:00Z", litter = LitterLevel.A_LOT)
            .copy(clarity = WaterClarity.MURKY, algae = true)
        val flagged = current.copy(flagged = true, id = "flagged")
        val future = current.copy(deviceTime = now.plusSeconds(60), id = "future")
        val clean = at("2026-12-14T01:30:00Z")
        val result = weeklyTrends(listOf(current, flagged, future, clean), now).last()

        assertEquals(2, result.observations)
        TrendMetric.entries.forEach { assertEquals(1, result.count(it)) }
    }

    @Test
    fun serverTimestampTakesPrecedenceOverDeviceClock() {
        val record = at("2026-11-25T08:00:00Z").copy(createdAt = now)
        assertEquals(1, weeklyTrends(listOf(record), now).last().observations)
    }

    private fun at(time: String, litter: LitterLevel = LitterLevel.NONE) = Observation(
        id = time, siteId = "site", uid = "user",
        colour = WaterColour.CLEAR, clarity = WaterClarity.CLEAR, smell = WaterSmell.NONE,
        litter = litter, position = Coordinates(3.12, 101.65),
        distanceFromSiteM = 0.0, offSiteFlag = false, deviceTime = Instant.parse(time),
    )
}
