package my.edu.um.waterwatch.wildlife.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.wildlife.WildlifeSightingForm

/**
 * Number of animals seen: a numeric text field between − and + buttons.
 * Only digits can be typed. The error text names the allowed range.
 */
@Composable
fun CountField(
    countText: String,
    onCountChange: (String) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val count = WildlifeSightingForm.parseCount(countText)
    val focusManager = LocalFocusManager.current
    val decreaseDescription = stringResource(R.string.wildlife_count_decrease)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalIconButton(
            onClick = onDecrement,
            enabled = enabled && (count == null || count > 1),
            modifier = Modifier
                .padding(top = 8.dp)
                .size(48.dp)
                .semantics { contentDescription = decreaseDescription },
        ) {
            // material-icons-core has no "remove" icon; a minus sign reads the same.
            Text("−", style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics {})
        }
        OutlinedTextField(
            value = countText,
            onValueChange = onCountChange,
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.wildlife_count_label)) },
            isError = count == null,
            supportingText = {
                if (count == null) {
                    Text(stringResource(R.string.wildlife_count_error, WildlifeSightingForm.MAX_COUNT))
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier.weight(1f),
        )
        FilledTonalIconButton(
            onClick = onIncrement,
            enabled = enabled && (count == null || count < WildlifeSightingForm.MAX_COUNT),
            modifier = Modifier
                .padding(top = 8.dp)
                .size(48.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.wildlife_count_increase))
        }
    }
}
