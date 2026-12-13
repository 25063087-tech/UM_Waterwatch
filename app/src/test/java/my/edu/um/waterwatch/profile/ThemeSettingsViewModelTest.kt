package my.edu.um.waterwatch.profile

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import my.edu.um.waterwatch.core.ui.theme.ThemeMode
import my.edu.um.waterwatch.core.ui.theme.ThemePreferenceRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeSettingsViewModelTest {
    @Test
    fun `exposes the saved mode and saves a new selection`() {
        val repository = FakeThemePreferenceRepository(ThemeMode.Dark)
        val viewModel = ThemeSettingsViewModel(repository)

        assertEquals(ThemeMode.Dark, viewModel.themeMode.value)

        viewModel.onThemeModeSelected(ThemeMode.Light)

        assertEquals(ThemeMode.Light, repository.saved)
        assertEquals(ThemeMode.Light, viewModel.themeMode.value)
    }
}

private class FakeThemePreferenceRepository(initial: ThemeMode) : ThemePreferenceRepository {
    private val mode = MutableStateFlow(initial)
    var saved: ThemeMode? = null

    override val themeMode: StateFlow<ThemeMode> = mode

    override fun setThemeMode(mode: ThemeMode) {
        saved = mode
        this.mode.value = mode
    }
}
