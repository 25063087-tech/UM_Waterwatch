package my.edu.um.waterwatch.profile

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import my.edu.um.waterwatch.core.ui.theme.ThemeMode
import my.edu.um.waterwatch.core.ui.theme.ThemePreferenceRepository
import javax.inject.Inject

/** Appearance setting on the Me tab. Kept apart from activity data, which it has nothing to do with. */
@HiltViewModel
class ThemeSettingsViewModel @Inject constructor(
    private val themePreferences: ThemePreferenceRepository,
) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = themePreferences.themeMode

    fun onThemeModeSelected(mode: ThemeMode) = themePreferences.setThemeMode(mode)
}
