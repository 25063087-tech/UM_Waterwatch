package my.edu.um.waterwatch.core.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import my.edu.um.waterwatch.auth.AuthRepository
import my.edu.um.waterwatch.auth.FirebaseAuthRepository
import my.edu.um.waterwatch.core.location.LocationProvider
import my.edu.um.waterwatch.core.location.PlatformLocationProvider
import my.edu.um.waterwatch.core.photos.AppPhotoStore
import my.edu.um.waterwatch.core.photos.PhotoStore
import my.edu.um.waterwatch.core.photos.PhotoUploadQueue
import my.edu.um.waterwatch.core.photos.WorkManagerPhotoUploadQueue
import my.edu.um.waterwatch.core.ui.theme.SharedPreferencesThemeRepository
import my.edu.um.waterwatch.core.ui.theme.ThemePreferenceRepository
import my.edu.um.waterwatch.observe.SessionObservationRepository
import my.edu.um.waterwatch.observe.ObservationRepository
import my.edu.um.waterwatch.profile.SessionPersonalActivityRepository
import my.edu.um.waterwatch.profile.PersonalActivityRepository
import my.edu.um.waterwatch.profile.FirestoreUserProfileRepository
import my.edu.um.waterwatch.profile.UserProfileRepository
import my.edu.um.waterwatch.sites.SessionSiteRepository
import my.edu.um.waterwatch.sites.SiteRepository
import my.edu.um.waterwatch.sites.SessionWaterBodyRepository
import my.edu.um.waterwatch.sites.WaterBodyRepository
import my.edu.um.waterwatch.wildlife.SessionWildlifeSightingRepository
import my.edu.um.waterwatch.wildlife.WildlifeSightingRepository
import java.time.Clock

/**
 * Application-wide bindings.
 *
 * The site, observation, wildlife sighting and personal activity repositories are
 * "Session" repositories: Firestore (schema v1, docs/firestore-schema.md) when a user
 * with a verified UM email is signed in, and the in-memory mocks and demo sites
 * otherwise (signed out, unverified, demo mode, or builds without google-services.json).
 *
 * Authentication and the user's own profile (`users/{uid}`) use the same single
 * FirebaseApp, held by FirebaseSession.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository

    @Binds
    abstract fun bindUserProfileRepository(impl: FirestoreUserProfileRepository): UserProfileRepository

    @Binds
    abstract fun bindLocationProvider(impl: PlatformLocationProvider): LocationProvider

    @Binds
    abstract fun bindSiteRepository(impl: SessionSiteRepository): SiteRepository

    @Binds
    abstract fun bindWaterBodyRepository(impl: SessionWaterBodyRepository): WaterBodyRepository

    @Binds
    abstract fun bindObservationRepository(impl: SessionObservationRepository): ObservationRepository

    @Binds
    abstract fun bindWildlifeSightingRepository(impl: SessionWildlifeSightingRepository): WildlifeSightingRepository

    @Binds
    abstract fun bindPersonalActivityRepository(impl: SessionPersonalActivityRepository): PersonalActivityRepository

    /** Copies picked photos into app storage so offline reports keep them (NFR2). */
    @Binds
    abstract fun bindPhotoStore(impl: AppPhotoStore): PhotoStore

    /** Uploads those copies in the background once the report is on the server (NFR2). */
    @Binds
    abstract fun bindPhotoUploadQueue(impl: WorkManagerPhotoUploadQueue): PhotoUploadQueue

    /** Device-only appearance setting; not part of any future Firestore data. */
    @Binds
    abstract fun bindThemePreferenceRepository(impl: SharedPreferencesThemeRepository): ThemePreferenceRepository

    companion object {
        /** Device clock. Used for deviceTime only, never as a server timestamp. */
        @Provides
        fun provideClock(): Clock = Clock.systemUTC()
    }
}
