package my.edu.um.waterwatch.profile

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import my.edu.um.waterwatch.auth.AgeError
import my.edu.um.waterwatch.auth.AuthState
import my.edu.um.waterwatch.auth.FakeAuthRepository
import my.edu.um.waterwatch.auth.FakeUserProfileRepository
import my.edu.um.waterwatch.auth.NameError
import my.edu.um.waterwatch.core.model.AppLanguage
import my.edu.um.waterwatch.core.model.UserProfile
import my.edu.um.waterwatch.core.model.UserRole
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val me = AuthState.SignedIn(uid = "u1", email = "aisyah@siswa.um.edu.my")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.subscribe(viewModel: ProfileViewModel) {
        backgroundScope.launch(dispatcher) { viewModel.uiState.collect {} }
    }

    private fun profiles(vararg existing: UserProfile) = FakeUserProfileRepository().apply {
        profiles.value = existing.associateBy { it.uid }
    }

    private val stored = UserProfile(uid = "u1", email = "aisyah@siswa.um.edu.my", name = "Aisyah", age = 21, bio = null)

    @Test
    fun `shows the signed-in user's profile from Firestore`() = runTest(dispatcher) {
        val viewModel = ProfileViewModel(FakeAuthRepository(me), profiles(stored))
        subscribe(viewModel)
        advanceUntilIdle()

        val state = viewModel.uiState.value as ProfileState.SignedIn
        assertEquals("aisyah@siswa.um.edu.my", state.email)
        assertEquals(ProfileDetails("Aisyah", 21, null), state.details)
        assertTrue(state.isComplete)
    }

    @Test
    fun `demo mode and builds without Firebase show the signed-out card`() = runTest(dispatcher) {
        val demo = ProfileViewModel(FakeAuthRepository(AuthState.SignedOut), profiles())
        val noFirebase = ProfileViewModel(FakeAuthRepository(AuthState.Unavailable), profiles())
        subscribe(demo)
        subscribe(noFirebase)
        advanceUntilIdle()

        assertEquals(ProfileState.NotSignedIn(canSignIn = true), demo.uiState.value)
        assertEquals(ProfileState.NotSignedIn(canSignIn = false), noFirebase.uiState.value)
    }

    @Test
    fun `a missing profile document is shown as incomplete, not as an error`() = runTest(dispatcher) {
        val viewModel = ProfileViewModel(FakeAuthRepository(me), profiles())
        subscribe(viewModel)
        advanceUntilIdle()

        val state = viewModel.uiState.value as ProfileState.SignedIn
        assertNull(state.details)
        assertFalse(state.isComplete)
    }

    @Test
    fun `a profile without an age (for example seeded) is incomplete`() = runTest(dispatcher) {
        val viewModel = ProfileViewModel(FakeAuthRepository(me), profiles(stored.copy(age = null)))
        subscribe(viewModel)
        advanceUntilIdle()
        assertFalse((viewModel.uiState.value as ProfileState.SignedIn).isComplete)
    }

    @Test
    fun `a read failure shows an error with retry`() = runTest(dispatcher) {
        val repository = profiles(stored).apply { failReads = IllegalStateException("PERMISSION_DENIED") }
        val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
        subscribe(viewModel)
        advanceUntilIdle()
        assertEquals(ProfileState.Error, viewModel.uiState.value)

        repository.failReads = null
        viewModel.retry()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is ProfileState.SignedIn)
    }

    @Test
    fun `the profile loads again after signing out and back in`() = runTest(dispatcher) {
        val auth = FakeAuthRepository(me)
        val viewModel = ProfileViewModel(auth, profiles(stored))
        subscribe(viewModel)
        advanceUntilIdle()

        auth.signOut()
        advanceUntilIdle()
        assertEquals(ProfileState.NotSignedIn(canSignIn = true), viewModel.uiState.value)

        auth.state.value = me
        advanceUntilIdle()
        assertEquals(ProfileDetails("Aisyah", 21, null), (viewModel.uiState.value as ProfileState.SignedIn).details)
    }

    @Test
    fun `editing name and age, and adding a bio, updates Firestore`() = runTest(dispatcher) {
        val repository = profiles(stored)
        val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.startEditing()
        assertEquals(ProfileEditorState(name = "Aisyah", age = "21", bio = ""), viewModel.editor.value)
        viewModel.onNameChange("Aisyah Ahmad ")
        viewModel.onAgeChange("22")
        viewModel.onBioChange("  Loves Tasik Varsiti  ")
        viewModel.save()
        advanceUntilIdle()

        assertEquals("u1" to ProfileDetails("Aisyah Ahmad", 22, "Loves Tasik Varsiti"), repository.updateCalls.single())
        assertTrue(repository.createCalls.isEmpty())
        assertNull("editor closes after saving", viewModel.editor.value)
        assertEquals(
            ProfileDetails("Aisyah Ahmad", 22, "Loves Tasik Varsiti"),
            (viewModel.uiState.value as ProfileState.SignedIn).details,
        )
    }

    @Test
    fun `removing the bio saves it as null`() = runTest(dispatcher) {
        val repository = profiles(stored.copy(bio = "Old bio"))
        val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.startEditing()
        assertEquals("Old bio", viewModel.editor.value?.bio)
        viewModel.removeBio()
        viewModel.save()
        advanceUntilIdle()

        assertNull(repository.updateCalls.single().second.bio)
        assertNull((viewModel.uiState.value as ProfileState.SignedIn).details?.bio)
    }

    @Test
    fun `invalid edits are not saved and show errors`() = runTest(dispatcher) {
        val repository = profiles(stored)
        val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.startEditing()
        viewModel.onNameChange(" ")
        viewModel.onAgeChange("200")
        viewModel.save()
        advanceUntilIdle()

        val editor = viewModel.editor.value!!
        assertEquals(NameError.Empty, editor.nameError)
        assertEquals(AgeError.OutOfRange, editor.ageError)
        assertTrue(repository.updateCalls.isEmpty())
    }

    @Test
    fun `a bio over 500 characters is not saved`() = runTest(dispatcher) {
        val repository = profiles(stored)
        val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.startEditing()
        viewModel.onBioChange("a".repeat(501))
        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.editor.value!!.bioError != null)
        assertTrue(repository.updateCalls.isEmpty())
    }

    @Test
    fun `saving a missing profile creates it`() = runTest(dispatcher) {
        val repository = profiles()
        val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.startEditing()
        assertEquals(ProfileEditorState(name = "", age = "", bio = ""), viewModel.editor.value)
        viewModel.onNameChange("Aisyah")
        viewModel.onAgeChange("21")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(Triple("u1", "aisyah@siswa.um.edu.my", ProfileDetails("Aisyah", 21, null)), repository.createCalls.single())
        assertTrue((viewModel.uiState.value as ProfileState.SignedIn).isComplete)
    }

    @Test
    fun `a failed save keeps the form open with a message`() = runTest(dispatcher) {
        val repository = profiles(stored).apply { failWrites = true }
        val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.startEditing()
        viewModel.onNameChange("New name")
        viewModel.save()
        advanceUntilIdle()

        val editor = viewModel.editor.value!!
        assertTrue(editor.saveFailed)
        assertEquals(ProfileSaveError.Failed, editor.saveError)
        assertFalse(editor.isSaving)
        assertEquals("New name", editor.name)
    }

    @Test
    fun `a save refused by the security rules is reported as refused, not as a connection problem`() =
        runTest(dispatcher) {
            val repository = profiles().apply { denyWrites = true }
            val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
            subscribe(viewModel)
            advanceUntilIdle()

            viewModel.startEditing()
            viewModel.onNameChange("Mohamed")
            viewModel.onAgeChange("19")
            viewModel.save()
            advanceUntilIdle()

            assertEquals(ProfileSaveError.Denied, viewModel.editor.value!!.saveError)
            viewModel.onNameChange("Mohamed G")
            assertNull("typing clears the message", viewModel.editor.value!!.saveError)
        }

    @Test
    fun `cancel closes the form without saving`() = runTest(dispatcher) {
        val repository = profiles(stored)
        val viewModel = ProfileViewModel(FakeAuthRepository(me), repository)
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.startEditing()
        viewModel.onNameChange("Changed")
        viewModel.cancelEditing()
        advanceUntilIdle()

        assertNull(viewModel.editor.value)
        assertTrue(repository.updateCalls.isEmpty())
    }

    @Test
    fun `nobody can edit while signed out`() = runTest(dispatcher) {
        val viewModel = ProfileViewModel(FakeAuthRepository(AuthState.SignedOut), profiles())
        subscribe(viewModel)
        advanceUntilIdle()
        viewModel.startEditing()
        assertNull(viewModel.editor.value)
    }

    @Test
    fun `a new profile is always a real member profile with the account email`() {
        val profile = newProfile("u1", "aisyah@siswa.um.edu.my", ProfileDetails("Aisyah", 21, null), AppLanguage.MALAY)
        assertEquals(UserRole.MEMBER, profile.role)
        assertFalse(profile.demo)
        assertNull(profile.fcmToken)
        assertEquals("aisyah@siswa.um.edu.my", profile.email)
        assertEquals(AppLanguage.MALAY, profile.language)
    }
}
