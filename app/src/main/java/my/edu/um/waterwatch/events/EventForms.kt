package my.edu.um.waterwatch.events

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.CAMPUS_ZONE
import my.edu.um.waterwatch.core.model.Event
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.core.model.EventType
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.sites.ObservationSite
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun CreateEventForm(
    sites: List<ObservationSite>,
    now: Instant,
    busy: Boolean,
    onBack: () -> Unit,
    onCreate: (Event) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(EventType.CLEANUP) }
    var siteId by rememberSaveable { mutableStateOf(sites.firstOrNull()?.id) }
    var start by rememberSaveable { mutableStateOf(now.atZone(CAMPUS_ZONE).toLocalDate().plusDays(1).atTime(9, 0)) }
    var end by rememberSaveable { mutableStateOf(start.plusHours(1)) }
    var capacity by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    val site = sites.find { it.id == siteId }
    val limit = capacity.toIntOrNull()?.takeIf { it > 0 }
    val valid = title.isNotBlank() && title.length <= 200 && site != null && limit != null && end > start
    EventForm(R.string.event_create, R.string.event_publish, busy, valid, onBack, onSave = {
        if (site != null && limit != null) {
            onCreate(Event(
                id = "", title = title.trim(), type = type, siteId = site.id,
                start = start.atZone(CAMPUS_ZONE).toInstant(), end = end.atZone(CAMPUS_ZONE).toInstant(),
                capacity = limit, description = description.trim(),
            ))
        }
    }) {
        OutlinedTextField(
            value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.event_name)) },
            singleLine = true, isError = title.length > 200, modifier = Modifier.fillMaxWidth(),
            supportingText = { Text(stringResource(R.string.event_title_length, title.length)) },
        )
        SelectionField(stringResource(R.string.event_category), stringResource(type.label()),
            EventType.entries, { stringResource(it.label()) }) { type = it }
        SelectionField(stringResource(R.string.event_site), site?.name.orEmpty(),
            sites, { it.name }) { siteId = it.id }
        Text(stringResource(R.string.event_timezone))
        DateTimeField(R.string.event_start, start) { newStart ->
            if (end > start) end = newStart.plus(java.time.Duration.between(start, end))
            start = newStart
        }
        DateTimeField(R.string.event_end, end) { end = it }
        if (end <= start) ErrorText(R.string.event_time_error)
        // Allowed, so an organiser can record an activity afterwards, but never by accident.
        if (start.atZone(CAMPUS_ZONE).toInstant() <= now) Text(stringResource(R.string.event_past_notice))
        NumberInput(R.string.event_capacity, capacity, invalid = capacity.isNotBlank() && limit == null) {
            capacity = it
        }
        OutlinedTextField(
            value = description, onValueChange = { description = it }, minLines = 3,
            label = { Text(stringResource(R.string.event_description)) }, modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun <T> SelectionField(
    label: String, value: String, options: List<T>, name: @Composable (T) -> String, onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.event_option, label, value))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(name(option)) }, onClick = {
                    expanded = false
                    onSelect(option)
                })
            }
        }
    }
}

private enum class Picker { DATE, TIME }

@Composable
private fun DateTimeField(@StringRes label: Int, value: LocalDateTime, onChange: (LocalDateTime) -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    picker?.let { choice ->
        DisposableEffect(context, choice) {
            val dialog = when (choice) {
                Picker.DATE -> DatePickerDialog(context, { _, year, month, day ->
                    onChange(LocalDateTime.of(year, month + 1, day, value.hour, value.minute))
                }, value.year, value.monthValue - 1, value.dayOfMonth)
                Picker.TIME -> TimePickerDialog(context, { _, hour, minute ->
                    onChange(value.withHour(hour).withMinute(minute))
                }, value.hour, value.minute, android.text.format.DateFormat.is24HourFormat(context))
            }
            dialog.setOnDismissListener { picker = null }
            dialog.show()
            onDispose {
                dialog.setOnDismissListener(null)
                dialog.dismiss()
            }
        }
    }
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { picker = Picker.DATE }, modifier = Modifier.weight(1.2f)) {
                Text(date.format(value))
            }
            OutlinedButton(onClick = { picker = Picker.TIME }, modifier = Modifier.weight(1f)) {
                Text(time.format(value))
            }
        }
    }
}

@Composable
internal fun OutcomeForm(event: Event, busy: Boolean, onBack: () -> Unit, onSave: (EventOutcome) -> Unit) {
    val previous = event.outcome
    var people by rememberSaveable(event.id) { mutableStateOf(previous?.participants?.toString().orEmpty()) }
    var hours by rememberSaveable(event.id) { mutableStateOf(previous?.hours?.toString().orEmpty()) }
    var bags by rememberSaveable(event.id) { mutableStateOf(previous?.bags?.toString().orEmpty()) }
    var kilograms by rememberSaveable(event.id) { mutableStateOf(previous?.litterKg?.toString().orEmpty()) }
    val participants = people.toIntOrNull()?.takeIf { it >= 0 }
    val totalHours = hours.decimal()
    val count = bags.toIntOrNull()?.takeIf { it >= 0 }
    val weight = kilograms.decimal()?.takeIf { it <= 100_000 }
    val invalidBags = bags.isNotBlank() && count == null
    val invalidKg = kilograms.isNotBlank() && weight == null
    val valid = participants != null && totalHours != null && !invalidBags && !invalidKg
    EventForm(R.string.event_results, R.string.profile_save, busy, valid, onBack, onSave = {
        if (participants != null && totalHours != null) {
            onSave(EventOutcome(participants, totalHours, litterKg = weight, bags = count))
        }
    }) {
        Text(event.title, style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.event_outcome_help))
        NumberInput(R.string.event_participants, people, people.isNotBlank() && participants == null) { people = it }
        NumberInput(R.string.event_hours, hours, hours.isNotBlank() && totalHours == null, decimal = true) { hours = it }
        NumberInput(R.string.event_bags, bags, invalidBags) { bags = it }
        NumberInput(R.string.event_kg, kilograms, invalidKg, decimal = true) { kilograms = it }
        if (invalidKg) ErrorText(R.string.event_weight_error)
    }
}

private fun String.decimal() = replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

@Composable
private fun NumberInput(
    @StringRes label: Int, value: String, invalid: Boolean, decimal: Boolean = false, onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true, isError = invalid,
        label = { Text(stringResource(label)) }, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
    )
}

@Composable
private fun ErrorText(@StringRes label: Int) {
    Text(stringResource(label), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun EventForm(
    @StringRes title: Int, @StringRes action: Int, busy: Boolean, valid: Boolean,
    onBack: () -> Unit, onSave: () -> Unit, fields: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() })
        fields()
        PrimaryActionButton(stringResource(action), onSave, enabled = valid && !busy)
        TextButton(onClick = onBack, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.profile_cancel))
        }
    }
}
