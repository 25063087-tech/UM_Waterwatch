package my.edu.um.waterwatch.sites.page

import my.edu.um.waterwatch.core.model.CAMPUS_ZONE
import my.edu.um.waterwatch.core.model.LitterLevel
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.WaterClarity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters.previousOrSame

internal enum class TrendMetric { LITTER, CLOUDY_WATER, ALGAE }

internal data class WeekTrend(
    val start: LocalDate,
    val observations: Int,
    val litter: Int,
    val cloudyWater: Int,
    val algae: Int,
) {
    fun count(metric: TrendMetric): Int = when (metric) {
        TrendMetric.LITTER -> litter
        TrendMetric.CLOUDY_WATER -> cloudyWater
        TrendMetric.ALGAE -> algae
    }

    /** An empty week has no share to plot. A week of clean reports has a 0% share. */
    fun fraction(metric: TrendMetric): Double? =
        if (observations == 0) null else count(metric).toDouble() / observations
}

private const val TREND_WEEKS = 8

internal fun trendWindowStart(now: Instant): Instant =
    firstTrendWeek(now).atStartOfDay(CAMPUS_ZONE).toInstant()

/** Current campus week and the seven preceding weeks, in chronological order. */
internal fun weeklyTrends(observations: List<Observation>, now: Instant): List<WeekTrend> {
    val firstWeek = firstTrendWeek(now)
    val byWeek = observations.asSequence()
        .filterNot(Observation::flagged)
        .filter { (it.createdAt ?: it.deviceTime) <= now }
        .groupBy { weekOf(it.createdAt ?: it.deviceTime) }
    return List(TREND_WEEKS) { index ->
        val start = firstWeek.plusWeeks(index.toLong())
        val records = byWeek[start].orEmpty()
        WeekTrend(
            start = start,
            observations = records.size,
            litter = records.count { it.litter != LitterLevel.NONE },
            cloudyWater = records.count { it.clarity != WaterClarity.CLEAR },
            algae = records.count(Observation::algae),
        )
    }
}

private fun firstTrendWeek(now: Instant): LocalDate =
    weekOf(now).minusWeeks((TREND_WEEKS - 1).toLong())

private fun weekOf(time: Instant): LocalDate =
    time.atZone(CAMPUS_ZONE).toLocalDate().with(previousOrSame(DayOfWeek.MONDAY))
