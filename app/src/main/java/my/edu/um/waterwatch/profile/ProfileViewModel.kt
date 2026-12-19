package my.edu.um.waterwatch.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import my.edu.um.waterwatch.auth.AgeError
import my.edu.um.waterwatch.auth.AgeResult
import my.edu.um.waterwatch.auth.AuthRepository
import my.edu.um.waterwatch.auth.AuthState
import my.edu.um.waterwatch.auth.AuthValidation
import my.edu.um.waterwatch.auth.BioError
import my.edu.um.waterwatch.auth.NameError
import javax.inject.Inject

/** The profile card at the top of the Me tab. */
sealed interface ProfileState {
    data object Loading : ProfileState

    /**
     * Nobody is signed in: demo mode, or a build without Firebase.
     *
     * @property canSignIn False when this build has no Firebase configuration.
     */
    data class NotSignedIn(val canSignIn: Boolean) : ProfileState

    /** The profile could not be read, for example offline before it was ever cached. */
    data object Error : ProfileState

    /**
     * @property details Null when `users/{uid}` does not exist yet, for example if
     *   it could not be written at sign-up. The user is asked to complete it.
     */
    data class SignedIn(val uid: String, val email: String, val details: ProfileDetails?) : ProfileState {
        /** Name and age are expected; a bio is optional. */
        val isComplete: Boolean get() = details != null && details.name.isNotBlank() && details.age != null
    }
}

enum class ProfileSaveError {
    /** The security rules refused the save. Retrying will not help until the rules change. */
    Denied,

    /** Anything else, usually the connection. */
    Failed,
}

/** The edit form. Texts are as typed; they are checked on save. */
data class ProfileEditorState(
    val name: String,
    val age: String,
    val bio: String,
    val saveAttempted: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: ProfileSaveError? = null,
) {
    val saveFailed: Boolean get() = saveError != null

    val nameError: NameError? get() = if (saveAttempted) AuthValidation.validateName(name) else null

    val ageError: AgeError? get() =
        if (saveAttempted) (AuthValidation.parseAge(age) as? AgeResult.Invalid)?.error else null

    /** Shown while typing, so the limit is clear before saving. */
    val bioError: BioError? get() = AuthValidation.validateBio(bio)

    fun toDetails(): ProfileDetails? {
        val age = (AuthValidation.parseAge(age) as? AgeResult.Valid)?.age ?: return null
        if (AuthValidation.validateName(name) != null || AuthValidation.validateBio(bio) != null) return null
        return ProfileDetails(name = name.trim(), age = age, bio = AuthValidation.normalizeBio(bio))
    }
}

/**
 * The signed-in user's profile: shown on the Me tab and edited there.
 *
 * Name and age can be changed; the bio can be added, edited or removed. Role and
 * email are not editable (the security rules refuse it). A missing profile
 * document is created on the first save.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val profiles: UserProfileRepository,
) : ViewModel() {
    private val reloads = MutableStateFlow(0)

    val uiState: StateFlow<ProfileState> = combine(auth.authState, reloads) { state, _ -> state }
        .flatMapLatest(::profileFor)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ProfileState.Loading)

    private val _editor = MutableStateFlow<ProfileEditorState?>(null)

    /** The open edit form, or null when it is closed. */
    val editor: StateFlow<ProfileEditorState?> = _editor.asStateFlow()

    fun retry() {
        reloads.value++
    }

    fun startEditing() {
        val signedIn = uiState.value as? ProfileState.SignedIn ?: return
        val details = signedIn.details
        _editor.value = ProfileEditorState(
            name = details?.name.orEmpty(),
            age = details?.age?.toString().orEmpty(),
            bio = details?.bio.orEmpty(),
        )
    }

    fun onNameChange(value: String) = _editor.update { it?.copy(name = value, saveError = null) }

    fun onAgeChange(value: String) =
        _editor.update { it?.copy(age = value.filter(Char::isDigit).take(3), saveError = null) }

    fun onBioChange(value: String) = _editor.update { it?.copy(bio = value, saveError = null) }

    /** Clears the bio in the form; saving then removes it from the profile. */
    fun removeBio() = onBioChange("")

    fun cancelEditing() {
        if (_editor.value?.isSaving == true) return
        _editor.value = null
    }

    fun save() {
        val form = _editor.value ?: return
        if (form.isSaving) return
        val signedIn = uiState.value as? ProfileState.SignedIn ?: return
        val checked = form.copy(saveAttempted = true, saveError = null)
        val details = checked.toDetails()
        if (details == null) {
            _editor.value = checked
            return
        }
        _editor.value = checked.copy(isSaving = true)
        viewModelScope.launch {
            val error: ProfileSaveError? = try {
                if (signedIn.details == null) {
                    profiles.createProfile(signedIn.uid, signedIn.email, details)
                } else {
                    profiles.updateProfile(signedIn.uid, details)
                }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (_: ProfileWriteDeniedException) {
                ProfileSaveError.Denied
            } catch (_: Exception) {
                ProfileSaveError.Failed
            }
            _editor.value = if (error == null) null else _editor.value?.copy(isSaving = false, saveError = error)
        }
    }

    private fun profileFor(state: AuthState): Flow<ProfileState> = when (state) {
        AuthState.Loading -> flowOf(ProfileState.Loading)
        AuthState.Unavailable -> flowOf(ProfileState.NotSignedIn(canSignIn = false))
        // Unverified and non-UM users never reach the tabs; treat them as signed out here.
        AuthState.SignedOut, is AuthState.NeedsVerification, is AuthState.NotUmAccount ->
            flowOf(ProfileState.NotSignedIn(canSignIn = true))
        is AuthState.SignedIn -> profiles.observeProfile(state.uid)
            .map { profile ->
                ProfileState.SignedIn(
                    uid = state.uid,
                    email = state.email,
                    details = profile?.let { ProfileDetails(name = it.name, age = it.age, bio = it.bio) },
                ) as ProfileState
            }
            .onStart { emit(ProfileState.Loading) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(ProfileState.Error)
            }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
