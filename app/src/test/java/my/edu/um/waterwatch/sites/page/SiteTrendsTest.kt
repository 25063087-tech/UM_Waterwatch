package my.edu.um.waterwatch.sites.page

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.LitterLevel
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.WaterClarity
import my.edu.um.waterwatch.core.model.WaterColour
import my.edu.um.waterwatch.core.model.WaterSmell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test
    fun knownObservationsProduceEightWeeksWithSeparateMetricShares() {
        val firstWeek = trendWindowStart(now)
        val first = at(firstWeek.toString(), LitterLevel.SOME)
        val atEnd = at(now.toString(), LitterLevel.A_LOT).copy(clarity = WaterClarity.MURKY, algae = true)
        val litterAndCloudiness = at("2026-12-13T17:00:00Z", LitterLevel.SOME)
            .copy(clarity = WaterClarity.CLOUDY)
        val litterOnly = at("2026-12-13T18:00:00Z", LitterLevel.SOME)
        val cleanPreviousWeek = at("2026-12-13T15:59:59Z")
        val tooOld = first.copy(id = "too-old", deviceTime = firstWeek.minusSeconds(1))
        val flagged = atEnd.copy(id = "excluded", flagged = true)

        val observations = listOf(atEnd, first, tooOld, litterAndCloudiness, flagged, litterOnly, cleanPreviousWeek)
        val weeks = weeklyTrends(observations, now)

        assertEquals(List(8) { LocalDate.of(2026, 10, 26).plusWeeks(it.toLong()) }, weeks.map(WeekTrend::start))
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 1, 3), weeks.map(WeekTrend::observations))
        assertNull(weeks[1].fraction(TrendMetric.LITTER))
        assertEquals(0.0, checkNotNull(weeks[6].fraction(TrendMetric.LITTER)), 1e-9)
        val currentWeek = weeks.last()
        assertEquals(listOf(3, 2, 1), TrendMetric.entries.map(currentWeek::count))
        assertEquals(1.0, checkNotNull(currentWeek.fraction(TrendMetric.LITTER)), 1e-9)
        assertEquals(2.0 / 3.0, checkNotNull(currentWeek.fraction(TrendMetric.CLOUDY_WATER)), 1e-9)
        assertEquals(1.0 / 3.0, checkNotNull(currentWeek.fraction(TrendMetric.ALGAE)), 1e-9)
    }

    private fun at(time: String, litter: LitterLevel = LitterLevel.NONE) = Observation(
        id = time, siteId = "site", uid = "user",
        colour = WaterColour.CLEAR, clarity = WaterClarity.CLEAR, smell = WaterSmell.NONE,
        litter = litter, position = Coordinates(3.12, 101.65),
        distanceFromSiteM = 0.0, offSiteFlag = false, deviceTime = Instant.parse(time),
    )
}
