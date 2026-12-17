package my.edu.um.waterwatch.sites.readings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.sites.page.ReadingStatus

@Composable
internal fun StewardReadingForm(
    siteName: String,
    status: ReadingStatus,
    onSubmit: (ReadingForm) -> Unit,
    modifier: Modifier = Modifier,
) {
    var ph by rememberSaveable { mutableStateOf("") }
    var temperature by rememberSaveable { mutableStateOf("") }
    var turbidity by rememberSaveable { mutableStateOf("") }
    var oxygen by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf("") }
    val form = ReadingForm(
        mapOf(ReadingField.PH to ph, ReadingField.TEMPERATURE to temperature,
            ReadingField.TURBIDITY to turbidity, ReadingField.OXYGEN to oxygen),
        method,
    )
    val enabled = status != ReadingStatus.SAVING

    Column(modifier.imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(siteName, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.reading_form_hint))
            MeasurementField(ReadingField.PH, ph, { ph = it }, form, enabled)
            MeasurementField(ReadingField.TEMPERATURE, temperature, { temperature = it }, form, enabled)
            MeasurementField(ReadingField.TURBIDITY, turbidity, { turbidity = it }, form, enabled)
            MeasurementField(ReadingField.OXYGEN, oxygen, { oxygen = it }, form, enabled)
            OutlinedTextField(
                value = method,
                onValueChange = { method = it.take(100) },
                label = { Text(stringResource(R.string.reading_method)) },
                supportingText = { Text(stringResource(R.string.reading_method_hint)) },
                singleLine = true,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            val error = when (status) {
                ReadingStatus.DENIED -> R.string.reading_denied
                ReadingStatus.FAILED -> R.string.reading_save_failed
                else -> null
            }
            if (error != null) {
                Text(
                    stringResource(error),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        PrimaryActionButton(
            label = stringResource(if (enabled) R.string.reading_save else R.string.reading_saving),
            onClick = { onSubmit(form) },
            enabled = enabled && form.methodValid && form.hasMeasurement &&
                ReadingField.entries.none(form::invalid),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun MeasurementField(
    field: ReadingField,
    value: String,
    onChange: (String) -> Unit,
    form: ReadingForm,
    enabled: Boolean,
) {
    val invalid = form.invalid(field)
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(16)) },
        label = { Text(stringResource(field.label())) },
        supportingText = {
            val text = if (invalid) R.string.reading_out_of_range else R.string.reading_range
            Text(stringResource(text, field.range.start.toInt(), field.range.endInclusive.toInt()))
        },
        isError = invalid,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@StringRes
internal fun ReadingField.label(): Int = when (this) {
    ReadingField.PH -> R.string.reading_ph
    ReadingField.TEMPERATURE -> R.string.reading_temp
    ReadingField.TURBIDITY -> R.string.reading_turbidity
    ReadingField.OXYGEN -> R.string.reading_oxygen
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, locale = "ms", heightDp = 760)
@Composable
private fun StewardReadingPreview() {
    my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme {
        StewardReadingForm("Tasik Varsiti", ReadingStatus.IDLE, onSubmit = {}, modifier = Modifier.fillMaxWidth())
    }
}
