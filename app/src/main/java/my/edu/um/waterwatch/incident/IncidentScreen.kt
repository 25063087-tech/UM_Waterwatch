package my.edu.um.waterwatch.incident

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.BuildConfig
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.IncidentType
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.session.RequireRole
import my.edu.um.waterwatch.core.ui.components.ChoiceChip
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.observe.ui.PhotoAttachment

@Composable
internal fun IncidentScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: IncidentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val render: @Composable (IncidentState) -> Unit = { current ->
        IncidentContent(current, viewModel, onBack, modifier)
    }
    // Only the local demo allows simulated administration without a signed-in role.
    if (state.admin && state.uid != null) {
        RequireRole(UserRole.ADMIN, fallback = { render(state.copy(admin = false)) }) {
            render(state)
        }
    } else {
        render(state)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncidentContent(
    state: IncidentState,
    viewModel: IncidentViewModel,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val reports = state.reportsOpen
    var all by rememberSaveable(state.uid, state.admin) { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.site_back))
            }
            Text(
                stringResource(R.string.incident_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceChip(stringResource(R.string.incident_report), !reports) {
                all = false
                viewModel.showReports(false)
            }
            ChoiceChip(stringResource(R.string.incident_mine), reports && !all) {
                all = false
                viewModel.showReports(true)
            }
            if (state.admin) {
                val label = if (state.uid == null) R.string.incident_demo_admin else R.string.incident_all
                ChoiceChip(stringResource(label), reports && all) {
                    all = true
                    viewModel.showReports(true)
                }
            }
        }
        val message = state.message ?: if (state.uid == null) R.string.incident_demo else null
        if (message != null) {
            Text(
                stringResource(message), style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (reports) {
            IncidentList(state, all && state.admin, viewModel::refresh, viewModel::advance)
        } else {
            ReportForm(state, viewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportForm(state: IncidentState, viewModel: IncidentViewModel) {
    val form = state.form
    val context = LocalContext.current
    val enabled = !state.busy
    var pickingFor by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && pickingFor == form.id) viewModel.edit { copy(photoUri = uri.toString()) }
    }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (pickingFor == form.id) viewModel.locate(grants.values.any { it })
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
            Text(stringResource(R.string.incident_safety), modifier = Modifier.padding(16.dp))
        }
        Text(stringResource(R.string.incident_type), style = MaterialTheme.typography.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IncidentType.entries.forEach { choice ->
                ChoiceChip(stringResource(choice.label()), form.type == choice) {
                    viewModel.edit { copy(type = choice) }
                }
            }
        }
        Text(stringResource(R.string.incident_photo_optional), style = MaterialTheme.typography.titleMedium)
        val canAttach = state.uid == null || BuildConfig.PHOTO_UPLOAD_URL.isNotBlank()
        if (state.uid != null) {
            Text(
                stringResource(if (canAttach) R.string.incident_photo_privacy else R.string.incident_photo_disabled),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        PhotoAttachment(
            photoUri = form.photoUri,
            onPickPhoto = {
                pickingFor = form.id
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemovePhoto = { viewModel.edit { copy(photoUri = null) } },
            enabled = enabled && canAttach,
        )
        form.position?.let { Text(stringResource(R.string.incident_position, it.latitude, it.longitude)) }
        state.locationMessage?.let { Text(stringResource(it)) }
        OutlinedButton(
            enabled = enabled && state.locationMessage != R.string.location_locating,
            onClick = {
                pickingFor = form.id
                location.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            },
        ) {
            Text(stringResource(if (form.position == null) R.string.incident_locate else R.string.location_refresh))
        }
        if (state.locationMessage == R.string.location_permission_denied_title) {
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
            }) { Text(stringResource(R.string.location_open_settings)) }
        }
        OutlinedTextField(
            value = form.description,
            onValueChange = { viewModel.edit { copy(description = it.take(DESCRIPTION_LIMIT)) } },
            label = { Text(stringResource(R.string.incident_description)) },
            supportingText = { Text(stringResource(R.string.note_counter, form.description.length, DESCRIPTION_LIMIT)) },
            minLines = 3,
            maxLines = 6,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!form.ready) Text(stringResource(R.string.incident_required), style = MaterialTheme.typography.bodySmall)
        PrimaryActionButton(
            label = stringResource(when {
                state.busy -> R.string.submit_in_progress
                state.uid == null -> R.string.incident_save_demo
                else -> R.string.incident_submit
            }),
            enabled = enabled && form.ready,
            onClick = viewModel::submit,
        )
    }
}

internal fun IncidentType.label() = when (this) {
    IncidentType.DISCHARGE -> R.string.incident_discharge
    IncidentType.OIL_CHEMICAL_FILM -> R.string.incident_film
    IncidentType.LITTER_BUILDUP -> R.string.incident_litter
    IncidentType.BLOCKED_TRASH_TRAP -> R.string.incident_trap
    IncidentType.DEAD_FISH -> R.string.incident_dead_fish
    IncidentType.ANIMAL_RELEASE -> R.string.incident_release
    IncidentType.OTHER -> R.string.incident_other
}
