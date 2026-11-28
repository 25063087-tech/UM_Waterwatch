package my.edu.um.waterwatch.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.PlaceholderScreen
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@Composable
fun PersonalActivityScreen(
    modifier: Modifier = Modifier,
    viewModel: PersonalActivityViewModel = hiltViewModel(),
) {
    PersonalActivityContent(modifier = modifier)
}

@Composable
private fun PersonalActivityContent(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.profile_title),
        message = stringResource(R.string.profile_message),
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun PersonalActivityScreenPreview() {
    WaterWatchTheme {
        PersonalActivityContent()
    }
}
