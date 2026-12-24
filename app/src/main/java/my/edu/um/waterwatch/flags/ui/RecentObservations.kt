package my.edu.um.waterwatch.flags.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.model.FlagReason
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.flags.FLAG_NOTE_LIMIT
import my.edu.um.waterwatch.flags.FlagForm
import my.edu.um.waterwatch.flags.FlagObservationViewModel
import my.edu.um.waterwatch.profile.ui.ObservationHistoryCard

/**
 * A site's latest observations, each with a way to report a problem (FR6.2). Who made an
 * observation, and their note, are not shown to other members.
 */
@Composable
internal fun RecentObservations(
    siteName: String,
    observations: List<Observation>,
    viewModel: FlagObservationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val flagged by viewModel.flagged.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (observations.isEmpty()) Text(stringResource(R.string.flag_no_observations))
        state.sent?.let { outcome ->
            val message = if (outcome == SaveOutcome.SAVED_TO_SERVER) R.string.flag_sent else R.string.flag_queued
            Text(
                stringResource(message),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        observations.forEach { observation ->
            Column {
                ObservationHistoryCard(observation.toHistoryItem(siteName))
                when {
                    observation.id in flagged ->
                        Text(stringResource(R.string.flag_already), Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    // One that is still on this phone cannot be flagged: the server does not have it yet.
                    observation.createdAt != null -> TextButton(onClick = { viewModel.open(observation.id) }) {
                        Text(stringResource(R.string.flag_action))
                    }
                }
            }
        }
    }
    state.form?.let { FlagDialog(it, viewModel::choose, viewModel::write, viewModel::send, viewModel::close) }
}

@Composable
private fun FlagDialog(
    form: FlagForm,
    onChoose: (FlagReason) -> Unit,
    onNote: (String) -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.flag_action)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.flag_explainer))
                Column(Modifier.selectableGroup()) {
                    FlagReason.entries.forEach { reason ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                selected = form.reason == reason, enabled = !form.sending, role = Role.RadioButton,
                            ) { onChoose(reason) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RadioButton(selected = form.reason == reason, onClick = null, enabled = !form.sending)
                            Text(stringResource(reason.labelRes()))
                        }
                    }
                }
                val needed = form.reason == FlagReason.OTHER
                OutlinedTextField(
                    value = form.note, onValueChange = onNote, enabled = !form.sending, minLines = 2,
                    label = { Text(stringResource(if (needed) R.string.flag_note_needed else R.string.flag_note)) },
                    supportingText = { Text(stringResource(R.string.note_counter, form.note.length, FLAG_NOTE_LIMIT)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (form.failed) {
                    Text(
                        stringResource(R.string.flag_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSend, enabled = form.canSend) {
                Text(stringResource(if (form.sending) R.string.flag_sending else R.string.flag_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onClose, enabled = !form.sending) { Text(stringResource(R.string.profile_cancel)) }
        },
    )
}
