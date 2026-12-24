package my.edu.um.waterwatch.flags.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.data.AdminWrite
import my.edu.um.waterwatch.core.model.CAMPUS_ZONE
import my.edu.um.waterwatch.core.model.FlagStatus
import my.edu.um.waterwatch.core.model.ObservationFlag
import my.edu.um.waterwatch.core.ui.components.AdminScreen
import my.edu.um.waterwatch.core.ui.components.ChoiceChip
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.core.ui.components.messageRes
import my.edu.um.waterwatch.flags.FLAG_NOTE_LIMIT
import my.edu.um.waterwatch.flags.FlagReview
import my.edu.um.waterwatch.flags.FlagReviewUiState
import my.edu.um.waterwatch.flags.FlagReviewViewModel
import my.edu.um.waterwatch.profile.ui.ObservationHistoryCard
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** FR6.2: an admin reviews flagged observations. Show it only inside RequireRole(ADMIN). */
@Composable
fun FlagReviewScreen(onBack: () -> Unit, viewModel: FlagReviewViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AdminScreen(stringResource(R.string.flags_title), onBack) {
        val reviews = state.reviews
        when {
            state.failed -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.flags_load_failed))
                PrimaryActionButton(stringResource(R.string.location_retry), onClick = viewModel::reload)
            }
            reviews == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> ReviewList(reviews, state, viewModel::decide)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewList(
    reviews: List<FlagReview>, state: FlagReviewUiState, onDecide: (FlagReview, FlagStatus, String) -> Unit,
) {
    var showOpen by rememberSaveable { mutableStateOf(true) }
    val shown = reviews.filter { (it.status == FlagStatus.OPEN) == showOpen }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(stringResource(R.string.flags_open), showOpen) { showOpen = true }
                ChoiceChip(stringResource(R.string.flags_reviewed), !showOpen) { showOpen = false }
            }
        }
        state.result?.let { result ->
            item {
                Text(
                    stringResource(result.messageRes()),
                    color = if (result == AdminWrite.SAVED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        if (shown.isEmpty()) {
            item { Text(stringResource(if (showOpen) R.string.flags_none_open else R.string.flags_none_reviewed)) }
        }
        items(shown, key = { it.observationId }) { review ->
            ReviewCard(review, state.siteNames, enabled = !state.busy) { decision, note -> onDecide(review, decision, note) }
        }
    }
}

@Composable
private fun ReviewCard(
    review: FlagReview, siteNames: Map<String, String>, enabled: Boolean, onDecide: (FlagStatus, String) -> Unit,
) {
    var choice by remember(review) { mutableStateOf<FlagStatus?>(null) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(review.status.labelRes()), style = MaterialTheme.typography.labelLarge)
            val observation = review.observation
            if (observation == null) {
                Text(stringResource(R.string.flags_observation_missing))
            } else {
                ObservationHistoryCard(observation.toHistoryItem(siteNames[observation.siteId] ?: observation.siteId))
                observation.note?.let { Text(stringResource(R.string.flags_observer_note, it)) }
            }
            Text(
                pluralStringResource(R.plurals.flags_count, review.flags.size, review.flags.size),
                style = MaterialTheme.typography.titleSmall,
            )
            review.flags.forEach { FlagLine(it, own = it.reporterUid == observation?.uid) }
            // The same decision is stored on every flag it covered, so list each one once.
            review.flags.flatMap { it.reviews }.distinct().sortedBy { it.at }.forEach { decision ->
                val note = decision.note?.let { " · $it" }.orEmpty()
                Text(
                    "${dateTime().format(decision.at)} · ${stringResource(decision.status.labelRes())}$note",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            review.choices.forEach { option ->
                OutlinedButton(onClick = { choice = option }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(option.actionRes()))
                }
            }
        }
    }
    choice?.let { decision ->
        DecisionDialog(decision, onClose = { choice = null }) { note ->
            choice = null
            onDecide(decision, note)
        }
    }
}

@Composable
private fun FlagLine(flag: ObservationFlag, own: Boolean) {
    Column {
        Text(stringResource(flag.reason.labelRes()))
        flag.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (own) Text(stringResource(R.string.flags_by_observer), style = MaterialTheme.typography.bodySmall)
        flag.createdAt?.let { Text(dateTime().format(it), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun DecisionDialog(decision: FlagStatus, onClose: () -> Unit, onConfirm: (String) -> Unit) {
    var note by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(decision.actionRes())) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val effect = if (decision == FlagStatus.UPHELD) R.string.flags_uphold_effect else R.string.flags_dismiss_effect
                Text(stringResource(effect))
                OutlinedTextField(
                    value = note, onValueChange = { note = it.take(FLAG_NOTE_LIMIT) }, minLines = 2,
                    label = { Text(stringResource(R.string.flags_decision_note)) },
                    supportingText = { Text(stringResource(R.string.note_counter, note.length, FLAG_NOTE_LIMIT)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(note) }) { Text(stringResource(R.string.incident_confirm)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.profile_cancel)) } },
    )
}

private fun FlagStatus.actionRes(): Int =
    if (this == FlagStatus.UPHELD) R.string.flags_uphold else R.string.flags_dismiss

@Composable
private fun dateTime(): DateTimeFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    .withLocale(LocalConfiguration.current.locales[0]).withZone(CAMPUS_ZONE)
