package my.edu.um.waterwatch.core.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import my.edu.um.waterwatch.flags.FirestoreObservationFlagRepository
import my.edu.um.waterwatch.flags.ObservationFlagRepository
import my.edu.um.waterwatch.sites.admin.FirestoreSiteAdminRepository
import my.edu.um.waterwatch.sites.admin.SiteAdminRepository

/** Bindings for site management (FR6.1) and observation flags (FR6.2). */
@Module
@InstallIn(SingletonComponent::class)
abstract class AdminModule {
    @Binds
    abstract fun bindSiteAdminRepository(impl: FirestoreSiteAdminRepository): SiteAdminRepository

    @Binds
    abstract fun bindObservationFlagRepository(impl: FirestoreObservationFlagRepository): ObservationFlagRepository
}
