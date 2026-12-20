package my.edu.um.waterwatch.sites

import my.edu.um.waterwatch.core.model.ConditionReason
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.core.model.firestore.SiteCodec
import my.edu.um.waterwatch.core.model.firestore.SiteFields
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR4.1: the condition the condition function stores reaches the map's site list. */
class SiteConditionMappingTest {
    private val site = Site(
        id = "tv-north",
        name = "Tasik Varsiti - north bank",
        waterBodyId = "tasik-varsiti",
        position = Coordinates(3.1223, 101.6540),
    )

    @Test
    fun everyConditionIsCarriedThrough() {
        SiteCondition.entries.forEach { condition ->
            val mapped = site.copy(condition = condition).toObservationSite()

            assertEquals(condition, mapped.condition)
            assertEquals(site.id, mapped.id)
            assertEquals(site.name, mapped.name)
            assertEquals(site.position, mapped.position)
        }
    }

    @Test
    fun storedConditionDecodesAndReachesTheMap() {
        val stored = mapOf<String, Any?>(
            SiteFields.NAME to site.name,
            SiteFields.WATER_BODY_ID to site.waterBodyId,
            SiteFields.LAT to site.position.latitude,
            SiteFields.LNG to site.position.longitude,
            SiteFields.CONDITION to "concern",
            SiteFields.CONDITION_REASON to ConditionReason.POLLUTION_SIGNS.wire,
        )

        val mapped = SiteCodec.decode(site.id, stored).toObservationSite()

        assertEquals(SiteCondition.CONCERN, mapped.condition)
    }

    @Test
    fun seededDemoSite_isMarkedDemo_andARealSiteIsNot() {
        assertEquals(true, site.copy(demo = true).toObservationSite().demo)
        assertEquals(false, site.copy(demo = false).toObservationSite().demo)
    }

    @Test
    fun builtInDemoSites_areAllMarkedDemo() {
        assertEquals(true, DemoSiteRepository.DEMO_SITES.all { it.demo })
    }

    @Test
    fun aSiteTheFunctionHasNotScoredYet_readsAsNoData() {
        val stored = mapOf<String, Any?>(
            SiteFields.NAME to site.name,
            SiteFields.WATER_BODY_ID to site.waterBodyId,
            SiteFields.LAT to site.position.latitude,
            SiteFields.LNG to site.position.longitude,
        )

        assertEquals(SiteCondition.NO_DATA, SiteCodec.decode(site.id, stored).toObservationSite().condition)
    }
}
