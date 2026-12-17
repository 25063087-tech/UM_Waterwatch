package my.edu.um.waterwatch.core.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import my.edu.um.waterwatch.core.location.LocationProvider
import my.edu.um.waterwatch.core.location.PlatformLocationProvider
import my.edu.um.waterwatch.core.ui.theme.SharedPreferencesThemeRepository
import my.edu.um.waterwatch.core.ui.theme.ThemePreferenceRepository
import my.edu.um.waterwatch.observe.InMemoryObservationRepository
import my.edu.um.waterwatch.observe.ObservationRepository
import my.edu.um.waterwatch.profile.LocalPersonalActivityRepository
import my.edu.um.waterwatch.profile.PersonalActivityRepository
import my.edu.um.waterwatch.sites.DemoSiteRepository
import my.edu.um.waterwatch.sites.SiteRepository
import my.edu.um.waterwatch.wildlife.InMemoryWildlifeSightingRepository
import my.edu.um.waterwatch.wildlife.WildlifeSightingRepository
import java.time.Clock

/**
 * Application-wide bindings.
 *
 * The observation, wildlife sighting, personal activity and site repositories are temporary:
 * in-memory mocks and demo sites. Swap these bindings for the Firestore implementations once
 * Track 2 supplies Firebase configuration. The Firestore schema and codecs are in core/model
 * (see docs/firestore-schema.md).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    abstract fun bindLocationProvider(impl: PlatformLocationProvider): LocationProvider

    @Binds
    abstract fun bindSiteRepository(impl: DemoSiteRepository): SiteRepository

    @Binds
    abstract fun bindObservationRepository(impl: InMemoryObservationRepository): ObservationRepository

    @Binds
    abstract fun bindWildlifeSightingRepository(impl: InMemoryWildlifeSightingRepository): WildlifeSightingRepository

    @Binds
    abstract fun bindPersonalActivityRepository(impl: LocalPersonalActivityRepository): PersonalActivityRepository

    /** Device-only appearance setting; not part of any future Firestore data. */
    @Binds
    abstract fun bindThemePreferenceRepository(impl: SharedPreferencesThemeRepository): ThemePreferenceRepository

    companion object {
        /** Device clock. Used for deviceTime only, never as a server timestamp. */
        @Provides
        fun provideClock(): Clock = Clock.systemUTC()
    }
}
