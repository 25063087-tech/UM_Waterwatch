package my.edu.um.waterwatch

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import my.edu.um.waterwatch.core.navigation.WaterWatchRoot
import my.edu.um.waterwatch.core.notifications.ALERT_EXTRA
import my.edu.um.waterwatch.core.ui.theme.ThemePreferenceRepository
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var themePreferences: ThemePreferenceRepository

    private var pendingAlert by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingAlert = intent.getStringExtra(ALERT_EXTRA)
    }

    override fun onResume() {
        super.onResume()
        (application as WaterWatchApplication).alerts.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingAlert = intent.getStringExtra(ALERT_EXTRA)
        enableEdgeToEdge()
        setContent {
            val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle()
            val darkTheme = themeMode.isDark(systemIsDark = isSystemInDarkTheme())

            // Keep status and navigation bar icons readable when the app theme
            // differs from the device theme (for example Dark chosen on a light phone).
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose {}
            }

            WaterWatchTheme(darkTheme = darkTheme) {
                WaterWatchRoot(pendingAlert = pendingAlert, onAlertHandled = { pendingAlert = null })
            }
        }
    }

    private companion object {
        // The scrims androidx.activity uses by default for three-button navigation.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
