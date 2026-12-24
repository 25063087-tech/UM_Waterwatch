package my.edu.um.waterwatch.core.model

import java.time.Instant

/**
 * A lake or stream. Stored at `waterBodies/{id}`.
 *
 * Reference data: the outline is traced on Google Maps and drawn on the map (FR4.1).
 */
data class WaterBody(
    val id: String,
    val name: String,
    val type: WaterBodyType,
    val outline: List<Coordinates> = emptyList(),
    val demo: Boolean = false,
)

enum class WaterBodyType(override val wire: String) : WireEnum {
    LAKE("lake"),
    STREAM("stream"),
}

/**
 * A fixed observation point on a water body. Stored at `sites/{siteId}`.
 *
 * Admins edit the descriptive fields (FR6.1). The stored condition fields come
 * from the seed script only; the app works out the current condition from observations
 * (FR4.1, sites/ConditionRule.kt).
 */
data class Site(
    val id: String,
    val name: String,
    val waterBodyId: String,
    val position: Coordinates,
    val description: String = "",
    val active: Boolean = true,
    val condition: SiteCondition = SiteCondition.NO_DATA,
    val conditionReason: ConditionReason? = null,
    val conditionObservationCount: Int = 0,
    val conditionUpdatedAt: Instant? = null,
    val demo: Boolean = false,
)

enum class SiteCondition(override val wire: String) : WireEnum {
    GOOD("good"),
    WATCH("watch"),
    CONCERN("concern"),
    NO_DATA("no_data"),
}

/**
 * Why a site has its condition, following the rule in proposal section 6.3.
 *
 * Stored as a code rather than a sentence so the site page can explain it in
 * English or Malay, together with [Site.conditionObservationCount].
 */
enum class ConditionReason(override val wire: String) : WireEnum {
    /** Concern: oil or chemical film, discharge or dead fish in the last 14 days. */
    POLLUTION_SIGNS("pollution_signs"),

    /** Concern: at least 3 "a lot of litter" observations in the last 14 days. */
    HEAVY_LITTER("heavy_litter"),

    /** Watch: at least 3 observations of algae, bad smell, unusual colour or some litter. */
    WARNING_SIGNS("warning_signs"),

    /** Good: at least 3 observations in the last 14 days and none of the above. */
    NO_ISSUES("no_issues"),

    /** No data: fewer than 3 observations in the last 14 days. */
    TOO_FEW_OBSERVATIONS("too_few_observations"),
}
