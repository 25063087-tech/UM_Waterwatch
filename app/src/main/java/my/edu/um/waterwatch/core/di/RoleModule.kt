package my.edu.um.waterwatch.core.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import my.edu.um.waterwatch.auth.RoleAdminService
import my.edu.um.waterwatch.auth.StubRoleAdminService
import my.edu.um.waterwatch.core.session.FirebaseRoleProvider
import my.edu.um.waterwatch.core.session.RoleProvider

/** Bindings for roles (FR1.3). Kept apart from [AppModule] so it does not touch that file. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RoleModule {
    @Binds
    abstract fun bindRoleProvider(impl: FirebaseRoleProvider): RoleProvider

    /** Swap [StubRoleAdminService] for the real one once Track 2's setRole function exists. */
    @Binds
    abstract fun bindRoleAdminService(impl: StubRoleAdminService): RoleAdminService
}
