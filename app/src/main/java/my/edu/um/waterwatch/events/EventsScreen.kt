package my.edu.um.waterwatch.events

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.CAMPUS_ZONE
import my.edu.um.waterwatch.core.model.Event
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.core.model.EventType
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.session.RequireRole
import my.edu.um.waterwatch.core.ui.components.ChoiceChip
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import java.text.NumberFormat
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle


internal fun EventType.label() = when (this) {
    EventType.CLEANUP -> R.string.event_cleanup
    EventType.MONITORING -> R.string.event_monitoring
    EventType.TALK -> R.string.event_talk
}

private enum class Section(val label: Int) {
    UPCOMING(R.string.event_upcoming), PAST(R.string.event_past), TOTALS(R.string.event_totals)
}

@Composable
fun EventsScreen(
    modifier: Modifier = Modifier,
    viewModel: EventsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val data = state.data
    if (data != null && data.isAdmin && !data.isDemo) {
        RequireRole(
            minimum = UserRole.ADMIN,
            fallback = {
                val memberState = state.copy(data = data.copy(isAdmin = false), editor = null)
                EventsContent(memberState, viewModel, modifier)
            },
        ) {
            EventsContent(state, viewModel, modifier)
        }
    } else {
        EventsContent(state, viewModel, modifier)
    }
}

@Composable
private fun EventsContent(state: EventsUiState, viewModel: EventsViewModel, modifier: Modifier) {
    val data = state.data
    val snackbar = remember { SnackbarHostState() }
    state.message?.let {
        val message = stringResource(it)
        LaunchedEffect(it) {
            snackbar.showSnackbar(message)
            viewModel.clearMessage()
        }
    }
    Box(modifier.fillMaxSize()) {
        when {
            state.failed -> Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.event_load_error))
                TextButton(onClick = viewModel::reload) { Text(stringResource(R.string.location_retry)) }
            }
            data == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            !data.signedIn -> Text(stringResource(R.string.event_sign_in), Modifier.padding(16.dp))
            else -> key(data.uid, data.isDemo) {
                var section by rememberSaveable { mutableStateOf(Section.UPCOMING) }
                val editor = state.editor
                val selected = (editor as? EventEditor.Outcome)?.let { edit ->
                    data.events.find { it.id == edit.eventId }
                }
                BackHandler(enabled = editor != null) { viewModel.edit(null) }
                when {
                    data.isAdmin && editor == EventEditor.Create ->
                        CreateEventForm(state.sites, viewModel.now(), state.busy, { viewModel.edit(null) }) { event ->
                            section = if (event.end > viewModel.now()) Section.UPCOMING else Section.PAST
                            viewModel.create(event)
                        }
                    data.isAdmin && selected != null ->
                        OutcomeForm(selected, state.busy, { viewModel.edit(null) }) { viewModel.record(selected.id, it) }
                    else -> EventsList(data, state, viewModel, section) { section = it }
                }
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventsList(
    data: EventsData, state: EventsUiState, viewModel: EventsViewModel,
    section: Section, select: (Section) -> Unit,
) {
    val now by produceState(viewModel.now()) {
        while (true) {
            delay(15_000)
            value = viewModel.now()
        }
    }
    val sites = remember(state.sites) { state.sites.associate { it.id to it.name } }
    val totals = remember(data.events) {
        data.events.filter { it.outcome != null }.map { it.siteId }.distinct().associateWith(data::siteTotals)
    }
    val events = when (section) {
        Section.UPCOMING -> data.events.filter { it.end > now }.sortedBy { it.start }
        Section.PAST -> data.events.filter { it.end <= now }.sortedByDescending { it.start }
        Section.TOTALS -> emptyList()
    }
    var qrEvent by remember(data.isAdmin) { mutableStateOf<Event?>(null) }
    if (data.isAdmin) {
        qrEvent?.let { event -> OrganiserCode(event, viewModel) { qrEvent = null } }
    }
    key(section) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(stringResource(R.string.events_title), style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() })
            }
            if (data.isDemo) item { Text(stringResource(R.string.event_demo)) }
            if (data.isAdmin) item {
                if (state.loadingSites) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else if (sites.isEmpty()) {
                    Text(stringResource(R.string.site_empty_list))
                    TextButton(onClick = viewModel::reload) { Text(stringResource(R.string.location_retry)) }
                } else {
                    PrimaryActionButton(stringResource(R.string.event_create),
                        { viewModel.edit(EventEditor.Create) }, enabled = !state.busy)
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Section.entries.forEach { tab ->
                        ChoiceChip(stringResource(tab.label), section == tab, { select(tab) })
                    }
                }
            }
            if (section == Section.TOTALS) {
                if (totals.isEmpty()) item { Text(stringResource(R.string.event_no_results)) }
                items(totals.keys.sortedBy { sites[it] ?: it }) { id ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(sites[id] ?: id, style = MaterialTheme.typography.titleLarge)
                            OutcomeSummary(totals.getValue(id))
                        }
                    }
                }
            } else {
                if (events.isEmpty()) item { Text(stringResource(R.string.event_empty)) }
                items(events, key = { it.id }) { event ->
                    EventCard(event, sites[event.siteId] ?: event.siteId, now, data, state.busy,
                        onRegister = { viewModel.register(event.id) },
                        onCancel = { viewModel.cancel(event.id) },
                        onScan = { viewModel.checkIn(event.id, it) },
                        onShowCode = { qrEvent = event },
                        onRecord = { viewModel.edit(EventEditor.Outcome(event.id)) })
                }
            }
        }
    }
}

@Composable
private fun EventCard(
    event: Event, site: String, now: Instant, data: EventsData, busy: Boolean,
    onRegister: () -> Unit, onCancel: () -> Unit, onScan: (String) -> Unit,
    onShowCode: () -> Unit, onRecord: () -> Unit,
) {
    val registration = data.registrations[event.id]
    val checkedIn = registration?.checkedInAt != null
    val full = event.registeredCount >= event.capacity
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale).withZone(CAMPUS_ZONE)
    val end = if (event.start.atZone(CAMPUS_ZONE).toLocalDate() == event.end.atZone(CAMPUS_ZONE).toLocalDate()) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).withZone(CAMPUS_ZONE)
    } else date
    var confirming by remember { mutableStateOf(false) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(event.type.label()), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge)
            Text(event.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(site, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.event_when, date.format(event.start), end.format(event.end)))
            if (event.description.isNotBlank()) Text(event.description)
            Text(pluralStringResource(R.plurals.event_capacity_used, event.capacity, event.registeredCount, event.capacity))
            when {
                checkedIn -> Text(stringResource(R.string.event_checked_in), color = MaterialTheme.colorScheme.primary)
                registration != null -> {
                    Text(stringResource(R.string.event_joined), color = MaterialTheme.colorScheme.primary)
                    if (event.canCheckIn(now)) {
                        if (!busy) ScanCheckInButton(onCode = onScan)
                    } else {
                        Text(stringResource(if (now < event.start) R.string.event_checkin_window
                            else R.string.event_checkin_closed))
                    }
                }
                now >= event.start -> Text(stringResource(R.string.event_closed))
                full -> Text(stringResource(R.string.event_full))
                else -> PrimaryActionButton(stringResource(R.string.event_register), onRegister, enabled = !busy)
            }
            if (now < event.end) {
                OutlinedButton(onClick = { context.addToCalendar(event, site) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.event_calendar))
                }
            }
            if (registration != null && !checkedIn && now < event.start) {
                TextButton(onClick = { confirming = true }, enabled = !busy) { Text(stringResource(R.string.event_cancel)) }
                if (confirming) AlertDialog(
                    onDismissRequest = { confirming = false },
                    title = { Text(stringResource(R.string.event_cancel_confirm)) },
                    text = { Text(event.title) },
                    confirmButton = {
                        TextButton(onClick = { confirming = false; onCancel() }) { Text(stringResource(R.string.event_cancel)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.event_keep)) }
                    },
                )
            }
            event.outcome?.let {
                HorizontalDivider()
                Text(stringResource(R.string.event_results), style = MaterialTheme.typography.titleMedium)
                OutcomeSummary(it)
            }
            if (data.isAdmin && (now < event.start || event.canCheckIn(now))) {
                TextButton(onClick = onShowCode) { Text(stringResource(R.string.event_show_code)) }
            }
            if (data.isAdmin && now >= event.end) {
                PrimaryActionButton(stringResource(if (event.outcome == null) R.string.event_record
                    else R.string.event_edit_results), onRecord, enabled = !busy)
            }
        }
    }
}

@Composable
private fun OutcomeSummary(outcome: EventOutcome) {
    val format = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0])
    Text(stringResource(R.string.event_people_hours, outcome.participants, format.format(outcome.hours)))
    outcome.bags?.let { Text(stringResource(R.string.event_bag_count, it)) }
    outcome.litterKg?.let { Text(stringResource(R.string.event_kg_count, format.format(it))) }
}

@Composable
private fun OrganiserCode(event: Event, viewModel: EventsViewModel, close: () -> Unit) {
    var code by remember(event.id) { mutableStateOf<String?>(null) }
    var failed by remember(event.id) { mutableStateOf(false) }
    LaunchedEffect(event.id) {
        try {
            code = viewModel.qrCode(event.id)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = true
        }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(event.title) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (failed) Text(stringResource(R.string.event_code_error))
                else code?.let { EventQr(it) } ?: CircularProgressIndicator()
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.site_close)) } },
    )
}

private fun Context.addToCalendar(event: Event, site: String) {
    val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.start.toEpochMilli())
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end.toEpochMilli())
        .putExtra(CalendarContract.Events.EVENT_TIMEZONE, CAMPUS_ZONE.id)
        .putExtra(CalendarContract.Events.TITLE, event.title)
        .putExtra(CalendarContract.Events.DESCRIPTION, event.description)
        .putExtra(CalendarContract.Events.EVENT_LOCATION, site)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.event_no_calendar, Toast.LENGTH_LONG).show()
    }
}
