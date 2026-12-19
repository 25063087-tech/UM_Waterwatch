package my.edu.um.waterwatch.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import my.edu.um.waterwatch.core.model.UserProfile
import my.edu.um.waterwatch.profile.ProfileDetails
import my.edu.um.waterwatch.profile.ProfileWriteDeniedException
import my.edu.um.waterwatch.profile.UserProfileRepository

/**
 * In-memory Firebase Authentication. Behaves like the real one where the app
 * depends on it: creating an account signs it in unverified, signing out clears
 * the user, and verification is only seen after [refreshVerification].
 */
class FakeAuthRepository(initial: AuthState = AuthState.SignedOut) : AuthRepository {
    val state = MutableStateFlow(initial)
    override val authState: Flow<AuthState> = state

    var signInResult: AuthResult<Unit> = AuthResult.Success(Unit)
    var createAccountResult: AuthResult<NewAccount>? = null
    var sendVerificationResult: AuthResult<Unit> = AuthResult.Success(Unit)

    /** Set to true to simulate the user tapping the link in their email. */
    var verifiedOnServer = false

    val signInCalls = mutableListOf<Pair<String, String>>()
    val createAccountCalls = mutableListOf<Pair<String, String>>()
    var verificationEmailsSent = 0
    var signOutCalls = 0

    override suspend fun signIn(email: String, password: String): AuthResult<Unit> {
        signInCalls += email to password
        return signInResult
    }

    override suspend fun createAccount(email: String, password: String): AuthResult<NewAccount> {
        createAccountCalls += email to password
        val result = createAccountResult ?: AuthResult.Success(NewAccount("new-uid", email.trim().lowercase()))
        if (result is AuthResult.Success) state.value = AuthState.NeedsVerification(result.value.email)
        return result
    }

    override suspend fun sendVerificationEmail(): AuthResult<Unit> {
        if (sendVerificationResult is AuthResult.Success) verificationEmailsSent++
        return sendVerificationResult
    }

    override suspend fun refreshVerification(): Boolean {
        val current = state.value
        if (current is AuthState.NeedsVerification && verifiedOnServer) {
            state.value = AuthState.SignedIn(uid = "new-uid", email = current.email)
        }
        return state.value is AuthState.SignedIn
    }

    override fun signOut() {
        signOutCalls++
        state.value = AuthState.SignedOut
    }
}

/** In-memory `users/{uid}`. Set [failWrites] to simulate a refused or failed write. */
class FakeUserProfileRepository : UserProfileRepository {
    val profiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    var failWrites = false
    var denyWrites = false
    var failReads: Throwable? = null
    val createCalls = mutableListOf<Triple<String, String, ProfileDetails>>()
    val updateCalls = mutableListOf<Pair<String, ProfileDetails>>()

    override fun observeProfile(uid: String): Flow<UserProfile?> = profiles.map { all ->
        failReads?.let { throw it }
        all[uid]
    }

    override suspend fun createProfile(uid: String, email: String, details: ProfileDetails) {
        createCalls += Triple(uid, email, details)
        if (denyWrites) throw ProfileWriteDeniedException()
        if (failWrites) error("write refused")
        profiles.value += uid to UserProfile(uid = uid, email = email, name = details.name, age = details.age, bio = details.bio)
    }

    override suspend fun updateProfile(uid: String, details: ProfileDetails) {
        updateCalls += uid to details
        if (denyWrites) throw ProfileWriteDeniedException()
        if (failWrites) error("write refused")
        val existing = checkNotNull(profiles.value[uid]) { "no profile to update" }
        profiles.value += uid to existing.copy(name = details.name, age = details.age, bio = details.bio)
    }
}
