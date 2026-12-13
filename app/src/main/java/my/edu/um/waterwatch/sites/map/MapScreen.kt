package my.edu.um.waterwatch.sites.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.PlaceholderScreen
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = hiltViewModel(),
) {
    MapContent(modifier = modifier)
}

@Composable
private fun MapContent(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.map_title),
        message = stringResource(R.string.map_message),
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun MapScreenPreview() {
    WaterWatchTheme {
        MapContent()
    }
}
