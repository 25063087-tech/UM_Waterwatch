package my.edu.um.waterwatch.sites

import my.edu.um.waterwatch.core.model.Coordinates
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DEMO DATA ONLY. Replace with the Firestore site repository.
 *
 * These are not real UM observation sites. The positions are arbitrary points
 * near the campus so the nearest-site and off-site logic can be demonstrated.
 * Every name starts with "Demo" so they cannot be mistaken for real sites.
 */
@Singleton
class DemoSiteRepository @Inject constructor() : SiteRepository {
    override suspend fun getSites(): List<ObservationSite> = DEMO_SITES

    companion object {
        val DEMO_SITES = listOf(
            ObservationSite(
                id = "demo-a",
                name = "Demo site A",
                position = Coordinates(latitude = 3.1209, longitude = 101.6538),
                demo = true,
            ),
            ObservationSite(
                id = "demo-b",
                name = "Demo site B",
                position = Coordinates(latitude = 3.1250, longitude = 101.6560),
                demo = true,
            ),
            ObservationSite(
                id = "demo-c",
                name = "Demo site C",
                position = Coordinates(latitude = 3.1180, longitude = 101.6600),
                demo = true,
            ),
        )
    }
}
