package my.edu.um.waterwatch.core.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Application-wide bindings.
 *
 * Repository implementations are added here once they exist. None are bound
 * yet: Track 6 has not published the Firestore schema, and Firebase
 * configuration is not in this repository.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule
