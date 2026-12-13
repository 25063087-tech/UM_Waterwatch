package my.edu.um.waterwatch.observe

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.ui.ChecklistCallbacks
import my.edu.um.waterwatch.observe.ui.ChecklistSection
import my.edu.um.waterwatch.observe.ui.LocationCard
import my.edu.um.waterwatch.observe.ui.NoteField
import my.edu.um.waterwatch.observe.ui.PhotoAttachment
import my.edu.um.waterwatch.observe.ui.formatDistance
import my.edu.um.waterwatch.observe.ui.titleRes
import my.edu.um.waterwatch.sites.DemoSiteRepository

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Composable
fun ObservationScreen(
    modifier: Modifier = Modifier,
    onReportWildlife: () -> Unit = {},
    viewModel: ObservationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants -> viewModel.onLocationPermissionResult(grants.values.any { it }) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> viewModel.onPhotoPicked(uri?.toString()) }

    val requestLocation = {
        if (hasLocationPermission(context)) {
            viewModel.onLocationPermissionResult(granted = true)
        } else {
            permissionLauncher.launch(LOCATION_PERMISSIONS)
        }
    }

    // On entering the screen, ask once when there is no usable fix yet.
    LaunchedEffect(Unit) {
        if (state.locationStatus !is LocationStatus.Available) requestLocation()
    }

    val callbacks = remember(viewModel) {
        ChecklistCallbacks(
            onColour = viewModel::onColourSelected,
            onClarity = viewModel::onClaritySelected,
            onSmell = viewModel::onSmellSelected,
            onLitter = viewModel::onLitterSelected,
            onOilFilm = viewModel::onOilFilmSelected,
            onAlgae = viewModel::onAlgaeSelected,
            onDeadFish = viewModel::onDeadFishSelected,
        )
    }

    ObservationContent(
        state = state,
        callbacks = callbacks,
        onSiteSelected = viewModel::onSiteSelected,
        onRetryLocation = requestLocation,
        onOpenSettings = { openAppSettings(context) },
        onPickPhoto = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onRemovePhoto = viewModel::onPhotoRemoved,
        onNoteChange = viewModel::onNoteChanged,
        onSubmit = viewModel::submit,
        onDismissMessage = viewModel::onSubmissionMessageDismissed,
        onReportWildlife = onReportWildlife,
        modifier = modifier,
    )
}

@Composable
private fun ObservationContent(
    state: ObservationUiState,
    callbacks: ChecklistCallbacks,
    onSiteSelected: (String) -> Unit,
    onRetryLocation: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onNoteChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
    onReportWildlife: () -> Unit = {},
) {
    val editable = !state.isSubmitting
    val scrollState = rememberScrollState()
    // After a successful submission the form is empty again: start the next one from the top.
    LaunchedEffect(state.submission is SubmissionState.Success) {
        if (state.submission is SubmissionState.Success) scrollState.animateScrollTo(0)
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
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Header(answered = state.form.answeredCount, total = ChecklistField.entries.size)
            ReportWildlifeButton(onClick = onReportWildlife, enabled = editable)

            SectionTitle(R.string.observation_step_location)
            LocationCard(
                status = state.locationStatus,
                siteOptions = state.siteOptions,
                selectedSite = state.selectedSite,
                onSiteSelected = onSiteSelected,
                onRetry = onRetryLocation,
                onOpenSettings = onOpenSettings,
                enabled = editable,
            )

            SectionTitle(R.string.observation_step_checklist)
            ChecklistSection(form = state.form, callbacks = callbacks, enabled = editable)

            SectionTitle(R.string.observation_step_extras)
            PhotoAttachment(
                photoUri = state.form.photoUri,
                onPickPhoto = onPickPhoto,
                onRemovePhoto = onRemovePhoto,
                enabled = editable,
            )
            NoteField(note = state.form.note, onNoteChange = onNoteChange, enabled = editable)
        }
        SubmitBar(state = state, onSubmit = onSubmit)
    }

    when (val submission = state.submission) {
        is SubmissionState.Success -> SuccessDialog(submission.receipt, onDismissMessage)
        SubmissionState.Failed -> FailureDialog(onRetry = onSubmit, onDismiss = onDismissMessage)
        else -> Unit
    }
}

@Composable
private fun Header(answered: Int, total: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.observation_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.observation_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(
            progress = { answered.toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.observation_progress, answered, total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Entry point to the FR2.2 wildlife sighting form. */
@Composable
private fun ReportWildlifeButton(onClick: () -> Unit, enabled: Boolean) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.observation_report_wildlife), modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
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
private fun SubmitBar(state: ObservationUiState, onSubmit: () -> Unit) {
    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val missing = missingSummary(state)
            if (missing != null && !state.isSubmitting) {
                Text(
                    text = stringResource(R.string.submit_missing, missing),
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
                    Text(stringResource(R.string.submit_observation))
                }
            }
        }
    }
}

private const val MAX_NAMED_MISSING = 3

/** Lists what still blocks submission, or null when nothing does. */
@Composable
private fun missingSummary(state: ObservationUiState): String? {
    val parts = buildList {
        if (!state.hasLocatedSite) add(stringResource(R.string.submit_missing_location))
        val missing = state.form.missingFields
        if (missing.size > MAX_NAMED_MISSING) {
            add(pluralStringResource(R.plurals.submit_missing_answers, missing.size, missing.size))
        } else {
            missing.forEach { add(stringResource(it.titleRes()).lowercase()) }
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(stringResource(R.string.list_separator))
}

@Composable
private fun SuccessDialog(receipt: SubmissionReceipt, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.success_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.success_body, receipt.siteName, formatDistance(receipt.distanceM)))
                if (receipt.offSite) {
                    Text(stringResource(R.string.success_off_site), color = MaterialTheme.colorScheme.error)
                }
                Text(
                    stringResource(R.string.success_local_only),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.success_confirm)) } },
    )
}

@Composable
private fun FailureDialog(onRetry: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.submit_failed)) },
        confirmButton = { TextButton(onClick = onRetry) { Text(stringResource(R.string.location_retry)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dismiss)) } },
    )
}

private fun hasLocationPermission(context: Context): Boolean = LOCATION_PERMISSIONS.any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

@Preview(showBackground = true, heightDp = 1400)
@Composable
private fun ObservationScreenPreview() {
    val origin = Coordinates(3.1215, 101.6540)
    val options = rankSitesByDistance(origin, DemoSiteRepository.DEMO_SITES)
    WaterWatchTheme {
        ObservationContent(
            state = ObservationUiState(
                form = ObservationForm(colour = WaterColour.Brown),
                locationStatus = LocationStatus.Available(origin),
                siteOptions = options,
                selectedSiteId = options.first().site.id,
            ),
            callbacks = ChecklistCallbacks({}, {}, {}, {}, {}, {}, {}),
            onSiteSelected = {},
            onRetryLocation = {},
            onOpenSettings = {},
            onPickPhoto = {},
            onRemovePhoto = {},
            onNoteChange = {},
            onSubmit = {},
            onDismissMessage = {},
        )
    }
}
