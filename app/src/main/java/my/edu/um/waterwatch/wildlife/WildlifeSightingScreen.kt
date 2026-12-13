package my.edu.um.waterwatch.wildlife

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme
import my.edu.um.waterwatch.observe.ui.PhotoAttachment
import my.edu.um.waterwatch.observe.ui.formatDistance
import my.edu.um.waterwatch.sites.DemoSiteRepository
import my.edu.um.waterwatch.wildlife.model.WildlifeSpeciesCatalog
import my.edu.um.waterwatch.wildlife.ui.CountField
import my.edu.um.waterwatch.wildlife.ui.SharedLocationCard
import my.edu.um.waterwatch.wildlife.ui.SpeciesGrid

/**
 * Wildlife sighting form (FR2.2), opened from the observation screen in the Log tab.
 *
 * [sharedLocation] is the observation page's location and site. The sighting
 * does not ask for location again; [onBack] returns to the observation page,
 * where the user can change it.
 */
@Composable
fun WildlifeSightingScreen(
    sharedLocation: SharedLocation,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WildlifeSightingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> viewModel.onPhotoPicked(uri?.toString()) }

    LaunchedEffect(sharedLocation) { viewModel.onSharedLocationChanged(sharedLocation) }

    WildlifeSightingContent(
        state = state,
        onBack = onBack,
        onSpeciesSelected = viewModel::onSpeciesSelected,
        onCountChange = viewModel::onCountChanged,
        onIncrement = viewModel::onCountIncremented,
        onDecrement = viewModel::onCountDecremented,
        onPickPhoto = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onRemovePhoto = viewModel::onPhotoRemoved,
        onSubmit = viewModel::submit,
        onDismissMessage = viewModel::onSubmissionMessageDismissed,
        modifier = modifier,
    )
}

@Composable
private fun WildlifeSightingContent(
    state: WildlifeSightingUiState,
    onBack: () -> Unit,
    onSpeciesSelected: (String) -> Unit,
    onCountChange: (String) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSubmit: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val editable = !state.isSubmitting
    val scrollState = rememberScrollState()
    LaunchedEffect(state.submission is WildlifeSubmissionState.Success) {
        if (state.submission is WildlifeSubmissionState.Success) scrollState.animateScrollTo(0)
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Header(onBack)

            SectionTitle(R.string.wildlife_step_species)
            if (WildlifeSpeciesCatalog.IS_DEMO) DemoSpeciesNotice()
            SpeciesGrid(
                species = WildlifeSpeciesCatalog.species,
                selectedId = state.form.speciesId,
                onSelect = onSpeciesSelected,
                enabled = editable,
            )

            SectionTitle(R.string.wildlife_step_count)
            CountField(
                countText = state.form.countText,
                onCountChange = onCountChange,
                onIncrement = onIncrement,
                onDecrement = onDecrement,
                enabled = editable,
            )

            SectionTitle(R.string.wildlife_step_location)
            SharedLocationCard(location = state.location, onChangeLocation = onBack, enabled = editable)

            SectionTitle(R.string.wildlife_step_photo)
            PhotoAttachment(
                photoUri = state.form.photoUri,
                onPickPhoto = onPickPhoto,
                onRemovePhoto = onRemovePhoto,
                enabled = editable,
            )
        }
        SubmitBar(state = state, onSubmit = onSubmit)
    }

    when (val submission = state.submission) {
        is WildlifeSubmissionState.Success -> SuccessDialog(submission.receipt, onDismissMessage)
        WildlifeSubmissionState.Failed -> FailureDialog(onRetry = onSubmit, onDismiss = onDismissMessage)
        else -> Unit
    }
}

@Composable
private fun Header(onBack: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.wildlife_back))
            }
            Text(
                stringResource(R.string.wildlife_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }
        Text(
            stringResource(R.string.wildlife_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DemoSpeciesNotice() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            Icons.Filled.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            stringResource(R.string.wildlife_demo_species),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionTitle(textRes: Int) {
    Text(
        stringResource(textRes),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun SubmitBar(state: WildlifeSightingUiState, onSubmit: () -> Unit) {
    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val parts = buildList {
                state.form.missingFields.forEach {
                    when (it) {
                        WildlifeField.Species -> add(stringResource(R.string.wildlife_missing_species))
                        WildlifeField.Count -> add(stringResource(R.string.wildlife_missing_count))
                    }
                }
                if (!state.hasLocatedSite) add(stringResource(R.string.submit_missing_location))
            }
            if (parts.isNotEmpty() && !state.isSubmitting) {
                Text(
                    text = stringResource(R.string.submit_missing, parts.joinToString(stringResource(R.string.list_separator))),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(
                onClick = onSubmit,
                enabled = state.canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                if (state.isSubmitting) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(stringResource(R.string.submit_in_progress))
                    }
                } else {
                    Text(stringResource(R.string.wildlife_submit))
                }
            }
        }
    }
}

@Composable
private fun SuccessDialog(receipt: SightingReceipt, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wildlife_success_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val species = stringResource(receipt.speciesNameRes)
                Text(pluralStringResource(R.plurals.wildlife_success_count, receipt.count, receipt.count, species))
                Text(stringResource(R.string.success_body, receipt.siteName, formatDistance(receipt.distanceM)))
                if (receipt.offSite) {
                    Text(stringResource(R.string.wildlife_success_off_site), color = MaterialTheme.colorScheme.error)
                }
                Text(
                    stringResource(R.string.success_local_only),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.wildlife_success_confirm)) } },
    )
}

@Composable
private fun FailureDialog(onRetry: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.wildlife_submit_failed)) },
        confirmButton = { TextButton(onClick = onRetry) { Text(stringResource(R.string.location_retry)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dismiss)) } },
    )
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun WildlifeSightingScreenPreview() {
    WildlifeSightingContentPreview(
        WildlifeSightingUiState(
            form = WildlifeSightingForm(speciesId = "demo_bird", countText = "3"),
            location = SharedLocation.Located(DemoSiteRepository.DEMO_SITES.first(), Coordinates(3.1215, 101.6540), 42.0),
        ),
    )
}

@Preview(showBackground = true, heightDp = 1200, locale = "ms")
@Composable
private fun WildlifeSightingScreenMalayPreview() {
    WildlifeSightingContentPreview(WildlifeSightingUiState(form = WildlifeSightingForm(countText = ""), location = SharedLocation.Missing))
}

@Composable
private fun WildlifeSightingContentPreview(state: WildlifeSightingUiState) {
    WaterWatchTheme {
        WildlifeSightingContent(
            state = state,
            onBack = {},
            onSpeciesSelected = {},
            onCountChange = {},
            onIncrement = {},
            onDecrement = {},
            onPickPhoto = {},
            onRemovePhoto = {},
            onSubmit = {},
            onDismissMessage = {},
        )
    }
}
