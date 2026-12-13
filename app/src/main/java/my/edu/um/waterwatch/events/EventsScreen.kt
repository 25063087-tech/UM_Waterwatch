package my.edu.um.waterwatch.events

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.PlaceholderScreen
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@Composable
fun EventsScreen(
    modifier: Modifier = Modifier,
    viewModel: EventsViewModel = hiltViewModel(),
) {
    EventsContent(modifier = modifier)
}

@Composable
private fun EventsContent(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.events_title),
        message = stringResource(R.string.events_message),
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun EventsScreenPreview() {
    WaterWatchTheme {
        EventsContent()
    }
}
