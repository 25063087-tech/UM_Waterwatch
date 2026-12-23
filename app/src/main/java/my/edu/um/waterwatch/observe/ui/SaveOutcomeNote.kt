package my.edu.um.waterwatch.observe.ui

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.data.SaveOutcome

/** The message for each outcome. A report waiting on the phone is never called sent (NFR2). */
@StringRes
internal fun SaveOutcome.messageRes(): Int = when (this) {
    SaveOutcome.SAVED_TO_SERVER -> R.string.sync_saved_to_server
    SaveOutcome.WAITING_TO_SYNC -> R.string.sync_waiting
    SaveOutcome.DEMO_ONLY -> R.string.success_local_only
}

/** One line under a submitted report saying where it is: on the server, waiting on the phone, or demo-only. */
@Composable
fun SaveOutcomeNote(outcome: SaveOutcome, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(outcome.messageRes()),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
