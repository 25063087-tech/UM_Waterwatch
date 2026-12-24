package my.edu.um.waterwatch.core.session

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.model.UserRole
import javax.inject.Inject
import javax.inject.Singleton

/** [RoleProvider] that follows the role in the signed-in user's profile, `users/{uid}`. */
@Singleton
class FirebaseRoleProvider @Inject constructor(
    private val session: FirebaseSession,
) : RoleProvider {
    @OptIn(ExperimentalCoroutinesApi::class)
    override val role: Flow<UserRole>
        get() = session.observeWriterUid()
            .flatMapLatest { uid -> if (uid == null) flowOf(null) else session.observeRole(uid) }
            .map(::roleFromStored)
            .distinctUntilChanged()
}
