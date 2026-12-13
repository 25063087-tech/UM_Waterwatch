package my.edu.um.waterwatch.sites

/**
 * Data access for observation sites.
 *
 * Track 6 owns the Firestore schema. Until it is published, the app binds
 * [DemoSiteRepository], which returns demonstration sites only.
 */
interface SiteRepository {
    /** Returns every site an observation can be logged against. */
    suspend fun getSites(): List<ObservationSite>
}
