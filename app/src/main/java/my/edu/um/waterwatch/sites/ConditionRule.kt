package my.edu.um.waterwatch.sites

import my.edu.um.waterwatch.core.model.ConditionReason
import my.edu.um.waterwatch.core.model.LitterLevel
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.SiteCondition
import java.time.Duration
import java.time.Instant

/** A site's condition, why, and how many observations it is based on (FR4.1, proposal 6.5). */
internal data class ConditionAssessment(
    val condition: SiteCondition,
    val reason: ConditionReason,
    val observationCount: Int,
)

private val CONDITION_WINDOW = Duration.ofDays(14)
private const val MIN_OBSERVATIONS = 3

internal fun conditionWindowStart(now: Instant): Instant = now - CONDITION_WINDOW

/**
 * The rule in proposal 6.3 (docs/firestore-schema.md, "Enum values"), for one site's
 * [observations]. Flagged observations and those older than 14 days are left out. An
 * observation still waiting to sync has no server time yet, so its device time is used.
 *
 * The same rule is in tools/seed/src/condition.js. That one also counts incidents, which
 * the app cannot do: members may read only their own, so two people would see different
 * conditions for one site (schema decisions 1 and 5).
 */
internal fun assessCondition(observations: List<Observation>, now: Instant): ConditionAssessment {
    val since = conditionWindowStart(now)
    val recent = observations.filter { !it.flagged && (it.createdAt ?: it.deviceTime) >= since }
    fun result(condition: SiteCondition, reason: ConditionReason) =
        ConditionAssessment(condition, reason, recent.size)

    return when {
        recent.any { it.film || it.deadFish } ->
            result(SiteCondition.CONCERN, ConditionReason.POLLUTION_SIGNS)
        recent.count { it.litter == LitterLevel.A_LOT } >= MIN_OBSERVATIONS ->
            result(SiteCondition.CONCERN, ConditionReason.HEAVY_LITTER)
        recent.count(Observation::hasWarningSign) >= MIN_OBSERVATIONS ->
            result(SiteCondition.WATCH, ConditionReason.WARNING_SIGNS)
        recent.size < MIN_OBSERVATIONS ->
            result(SiteCondition.NO_DATA, ConditionReason.TOO_FEW_OBSERVATIONS)
        else -> result(SiteCondition.GOOD, ConditionReason.NO_ISSUES)
    }
}

private fun Observation.hasWarningSign(): Boolean =
    algae || smell.bad || colour.unusual || litter == LitterLevel.SOME

/** This site with the condition worked out from its own [observations]. */
internal fun Site.assessedFrom(observations: List<Observation>, now: Instant): Site {
    val assessment = assessCondition(observations, now)
    return copy(
        condition = assessment.condition,
        conditionReason = assessment.reason,
        conditionObservationCount = assessment.observationCount,
    )
}

/** These sites with the conditions worked out from [observations] of any site. */
internal fun List<ObservationSite>.assessedFrom(observations: List<Observation>, now: Instant): List<ObservationSite> {
    val bySite = observations.groupBy { it.siteId }
    return map { it.copy(condition = assessCondition(bySite[it.id].orEmpty(), now).condition) }
}
