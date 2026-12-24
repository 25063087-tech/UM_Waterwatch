package my.edu.um.waterwatch.sites

/** Data access for observation sites. The app binds [SessionSiteRepository]. */
interface SiteRepository {
    /** Returns every site an observation can be logged against. */
    suspend fun getSites(): List<ObservationSite>

    /**
     * [getSites] with each site's current condition (FR4.1). It also reads the last 14 days
     * of observations, so only screens that show conditions should use it.
     */
    suspend fun getSitesWithConditions(): List<ObservationSite> = getSites()
}
