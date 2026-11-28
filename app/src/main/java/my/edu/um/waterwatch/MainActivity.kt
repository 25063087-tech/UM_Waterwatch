package my.edu.um.waterwatch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import my.edu.um.waterwatch.core.navigation.WaterWatchApp
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WaterWatchTheme {
                WaterWatchApp()
            }
        }
    }
}
