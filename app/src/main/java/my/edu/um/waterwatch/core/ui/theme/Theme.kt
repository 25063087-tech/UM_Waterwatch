package my.edu.um.waterwatch.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = OnDeepTeal,
    primaryContainer = WaterContainer,
    onPrimaryContainer = OnWaterContainer,
    secondary = LakeBlue,
    onSecondary = OnLakeBlue,
    background = Foam,
    onBackground = Ink,
    surface = Foam,
    onSurface = Ink,
)

private val DarkColorScheme = darkColorScheme(
    primary = DeepTealLight,
    onPrimary = OnDeepTealDark,
    primaryContainer = WaterContainerDark,
    onPrimaryContainer = WaterContainer,
    secondary = LakeBlueLight,
    onSecondary = OnLakeBlueDark,
    background = Night,
    onBackground = Mist,
    surface = Night,
    onSurface = Mist,
)

@Composable
fun WaterWatchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
