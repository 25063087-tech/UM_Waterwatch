package my.edu.um.waterwatch.observe

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.PlaceholderScreen
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@Composable
fun ObservationScreen(
    modifier: Modifier = Modifier,
    viewModel: ObservationViewModel = hiltViewModel(),
) {
    ObservationContent(modifier = modifier)
}

@Composable
private fun ObservationContent(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.observation_title),
        message = stringResource(R.string.observation_message),
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun ObservationScreenPreview() {
    WaterWatchTheme {
        ObservationContent()
    }
}
