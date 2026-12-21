package my.edu.um.waterwatch.incident

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.Incident
import my.edu.um.waterwatch.core.model.IncidentAssignee
import my.edu.um.waterwatch.core.model.IncidentStatus
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun IncidentList(
    state: IncidentState,
    all: Boolean,
    retry: () -> Unit,
    advance: (Incident, IncidentAssignee) -> Unit,
) {
    val feed = state.feed
    if (state.loadFailed) {
        Text(stringResource(R.string.incident_load_failed))
        OutlinedButton(onClick = retry) { Text(stringResource(R.string.location_retry)) }
        return
    }
    if (feed == null) {
        CircularProgressIndicator()
        return
    }
    val reports = feed.reports.filter { all || state.uid == null || it.reporterUid == state.uid }
    val format = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
        .withLocale(LocalConfiguration.current.locales[0]).withZone(ZoneId.systemDefault())
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (feed.cached) item { Text(stringResource(R.string.incident_cached)) }
        if (reports.isEmpty()) item { Text(stringResource(R.string.incident_empty)) }
        items(reports, key = { it.id }) { report ->
            val pending = report.id in feed.pending
            var expanded by rememberSaveable(report.id) { mutableStateOf(false) }
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(report.type.label()), style = MaterialTheme.typography.titleMedium)
                    Text(format.format(report.deviceTime), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(report.status.label()), color = MaterialTheme.colorScheme.primary)
                    report.assignedTo?.let { Text(stringResource(it.label())) }
                    if (pending) Text(stringResource(R.string.incident_queued))
                    if (state.uid != null && report.demo) Text(stringResource(R.string.incident_sample))
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(stringResource(if (expanded) R.string.incident_hide else R.string.incident_details))
                    }
                    if (expanded) {
                        Text(report.description)
                        Text(stringResource(R.string.incident_position, report.position.latitude, report.position.longitude))
                        ReportPhoto(report, state.uid)
                        Text(stringResource(R.string.incident_history), style = MaterialTheme.typography.titleSmall)
                        report.history.forEach { event ->
                            val status = stringResource(event.status.label())
                            val team = event.assignedTo?.let { " · " + stringResource(it.label()) }.orEmpty()
                            Text("${format.format(event.at)} · $status$team", style = MaterialTheme.typography.bodySmall)
                        }
                        if (state.admin && all && !pending && !feed.cached && report.status != IncidentStatus.RESOLVED) {
                            AdminAction(report, !state.busy) { advance(report, it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAction(report: Incident, enabled: Boolean, confirm: (IncidentAssignee) -> Unit) {
    var selected by remember(report.status, report.assignedTo) { mutableStateOf<IncidentAssignee?>(null) }
    val teams = if (report.status == IncidentStatus.NEW) IncidentAssignee.entries else listOfNotNull(report.assignedTo)
    val action = when (report.status) {
        IncidentStatus.NEW -> R.string.incident_assign
        IncidentStatus.ASSIGNED -> R.string.incident_start
        IncidentStatus.IN_PROGRESS -> R.string.incident_resolve
        IncidentStatus.RESOLVED -> return
    }
    teams.forEach { team ->
        val label = stringResource(action, stringResource(team.label()))
        OutlinedButton(onClick = { selected = team }, enabled = enabled) { Text(label) }
        if (selected == team) {
            AlertDialog(
                onDismissRequest = { selected = null },
                title = { Text(label) },
                text = { Text(report.description.take(160)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            selected = null
                            confirm(team)
                        },
                        enabled = enabled,
                    ) {
                        Text(stringResource(R.string.incident_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selected = null }) { Text(stringResource(R.string.profile_cancel)) }
                },
            )
        }
    }
}

@Composable
private fun ReportPhoto(report: Incident, uid: String?) {
    val url = report.photoUrl
    if (url == null) {
        if (uid == null || uid != report.reporterUid) return
        val context = LocalContext.current
        val jobs = remember(report.id) { WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(photoJob(report.id)) }
        val work by jobs.collectAsStateWithLifecycle(initialValue = emptyList())
        val status = work.firstOrNull()?.state ?: return
        if (status != WorkInfo.State.SUCCEEDED) {
            Text(stringResource(if (status.isFinished) R.string.incident_photo_failed else R.string.incident_photo_pending))
        }
        return
    }
    // Never load an arbitrary URL or a local URI supplied through a Firestore document.
    val model by produceState<Any?>(null, uid, url) {
        value = try {
            if (uid == null && report.demo) url else {
                val ref = photoRef(report.reporterUid, report.id)
                check(url == ref.toString())
                ref.getBytes(3L * 1024 * 1024).await()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }
    }
    when (model) {
        null -> CircularProgressIndicator()
        false -> Text(stringResource(R.string.site_photo_unavailable))
        else -> AsyncImage(
            model = model,
            contentDescription = stringResource(R.string.history_photo_description),
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
        )
    }
}

private fun IncidentAssignee.label() = when (this) {
    IncidentAssignee.WATER_WARRIORS -> R.string.incident_warriors
    IncidentAssignee.JPPHB -> R.string.incident_jpphb
}

private fun IncidentStatus.label() = when (this) {
    IncidentStatus.NEW -> R.string.incident_new
    IncidentStatus.ASSIGNED -> R.string.incident_assigned
    IncidentStatus.IN_PROGRESS -> R.string.incident_in_progress
    IncidentStatus.RESOLVED -> R.string.incident_resolved
}
