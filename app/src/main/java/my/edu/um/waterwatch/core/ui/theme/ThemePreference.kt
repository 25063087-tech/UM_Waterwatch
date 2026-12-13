package my.edu.um.waterwatch.core.ui.theme

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The user's appearance choice. [System] follows the Android device setting. */
enum class ThemeMode {
    System,
    Light,
    Dark,
    ;

    fun isDark(systemIsDark: Boolean): Boolean = when (this) {
        System -> systemIsDark
        Light -> false
        Dark -> true
    }

    companion object {
        /** Unknown or missing stored values fall back to [System]. */
        fun fromStored(value: String?): ThemeMode = entries.firstOrNull { it.name == value } ?: System
    }
}

/** Stores the [ThemeMode] on this device. It is a device setting, not user data, and is never synced. */
interface ThemePreferenceRepository {
    val themeMode: StateFlow<ThemeMode>

    fun setThemeMode(mode: ThemeMode)
}

/**
 * Keeps the choice in SharedPreferences so it survives restarts.
 *
 * The value is read once when the singleton is created, so the first frame
 * already uses the saved theme instead of flashing the system one.
 */
@Singleton
class SharedPreferencesThemeRepository @Inject constructor(
    @ApplicationContext context: Context,
) : ThemePreferenceRepository {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mode = MutableStateFlow(ThemeMode.fromStored(prefs.getString(KEY_THEME_MODE, null)))

    override val themeMode: StateFlow<ThemeMode> = mode.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        this.mode.value = mode
    }

    private companion object {
        const val PREFS_NAME = "appearance"
        const val KEY_THEME_MODE = "theme_mode"
    }
}
