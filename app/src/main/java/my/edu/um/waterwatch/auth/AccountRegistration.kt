package my.edu.um.waterwatch.auth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import my.edu.um.waterwatch.profile.ProfileDetails
import my.edu.um.waterwatch.profile.UserProfileRepository
import javax.inject.Inject

/** A sign-up form that already passed [AuthValidation]. */
data class SignUpRequest(
    val name: String,
    val age: Int,
    val email: String,
    val password: String,
)

sealed interface RegistrationOutcome {
    /**
     * The account exists and is signed in, unverified.
     *
     * @property profileSaved False if the profile could not be written; the Me tab
     *   then asks the user to complete it once they are verified.
     * @property verificationEmailSent False if the link could not be sent; the
     *   verification screen offers to resend it.
     */
    data class Registered(val profileSaved: Boolean, val verificationEmailSent: Boolean) : RegistrationOutcome

    data class Failed(val error: AuthError) : RegistrationOutcome
}

/**
 * Sign-up: creates the Firebase account, writes `users/{uid}`, then sends the
 * verification link.
 *
 * Runs as one non-cancellable unit. Creating the account signs the user in, which
 * swaps the sign-up screen for the verification screen and clears its ViewModel;
 * without this the profile and email steps would be cancelled half way.
 */
class AccountRegistration @Inject constructor(
    private val auth: AuthRepository,
    private val profiles: UserProfileRepository,
) {
    suspend fun register(request: SignUpRequest): RegistrationOutcome = withContext(NonCancellable) {
        when (val created = auth.createAccount(request.email, request.password)) {
            is AuthResult.Failure -> RegistrationOutcome.Failed(created.error)
            is AuthResult.Success -> {
                val account = created.value
                val profileSaved = try {
                    profiles.createProfile(
                        uid = account.uid,
                        email = account.email,
                        details = ProfileDetails(name = request.name.trim(), age = request.age, bio = null),
                    )
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                val emailSent = auth.sendVerificationEmail() is AuthResult.Success
                RegistrationOutcome.Registered(profileSaved = profileSaved, verificationEmailSent = emailSent)
            }
        }
    }
}
