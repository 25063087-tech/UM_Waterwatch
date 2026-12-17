package my.edu.um.waterwatch.observe.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.components.PictureTileRow
import my.edu.um.waterwatch.observe.ChecklistField
import my.edu.um.waterwatch.observe.ObservationForm
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell

/** Callbacks for each checklist category. */
class ChecklistCallbacks(
    val onColour: (WaterColour) -> Unit,
    val onClarity: (WaterClarity) -> Unit,
    val onSmell: (WaterSmell) -> Unit,
    val onLitter: (LitterAmount) -> Unit,
    val onOilFilm: (Presence) -> Unit,
    val onAlgae: (Presence) -> Unit,
    val onDeadFish: (Presence) -> Unit,
)

@Composable
fun ChecklistSection(
    form: ObservationForm,
    callbacks: ChecklistCallbacks,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        ChecklistCategory(ChecklistField.Colour, form) {
            PictureTileRow(
                options = WaterColour.entries,
                selected = form.colour,
                onSelect = callbacks.onColour,
                label = { stringResource(it.labelRes()) },
                enabled = enabled,
            ) { value, m -> ColourIllustration(value, m) }
        }
        ChecklistCategory(ChecklistField.Clarity, form) {
            PictureTileRow(
                options = WaterClarity.entries,
                selected = form.clarity,
                onSelect = callbacks.onClarity,
                label = { stringResource(it.labelRes()) },
                enabled = enabled,
            ) { value, m -> ClarityIllustration(value, m) }
        }
        ChecklistCategory(ChecklistField.Smell, form) {
            PictureTileRow(
                options = WaterSmell.entries,
                selected = form.smell,
                onSelect = callbacks.onSmell,
                label = { stringResource(it.labelRes()) },
                enabled = enabled,
            ) { value, m -> SmellIllustration(value, m) }
        }
        ChecklistCategory(ChecklistField.Litter, form) {
            PictureTileRow(
                options = LitterAmount.entries,
                selected = form.litter,
                onSelect = callbacks.onLitter,
                label = { stringResource(it.labelRes()) },
                enabled = enabled,
            ) { value, m -> LitterIllustration(value, m) }
        }
        PresenceCategory(ChecklistField.OilFilm, form, form.oilFilm, callbacks.onOilFilm, enabled) { present, m ->
            OilFilmIllustration(present, m)
        }
        PresenceCategory(ChecklistField.Algae, form, form.algae, callbacks.onAlgae, enabled) { present, m ->
            AlgaeIllustration(present, m)
        }
        PresenceCategory(ChecklistField.DeadFish, form, form.deadFish, callbacks.onDeadFish, enabled) { present, m ->
            DeadFishIllustration(present, m)
        }
    }
}

/** A seen / not seen category. Both answers are explicit so "not seen" is recorded. */
@Composable
private fun PresenceCategory(
    field: ChecklistField,
    form: ObservationForm,
    selected: Presence?,
    onSelect: (Presence) -> Unit,
    enabled: Boolean,
    illustration: @Composable (present: Boolean, Modifier) -> Unit,
) {
    ChecklistCategory(field, form) {
        PictureTileRow(
            options = Presence.entries,
            selected = selected,
            onSelect = onSelect,
            label = { stringResource(it.labelRes()) },
            enabled = enabled,
            compact = true,
        ) { value, m -> illustration(value == Presence.Present, m) }
    }
}

@Composable
private fun ChecklistCategory(
    field: ChecklistField,
    form: ObservationForm,
    content: @Composable () -> Unit,
) {
    val answered = form.answerFor(field) != null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(field.titleRes()),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            AnswerStatus(answered)
        }
        content()
    }
}

@Composable
private fun AnswerStatus(answered: Boolean) {
    val colours = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (answered) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = colours.primary, modifier = Modifier.size(16.dp))
        }
        Text(
            text = stringResource(if (answered) R.string.checklist_done else R.string.checklist_required),
            style = MaterialTheme.typography.labelSmall,
            color = if (answered) colours.primary else colours.onSurfaceVariant,
        )
    }
}

@StringRes
fun ChecklistField.titleRes(): Int = when (this) {
    ChecklistField.Colour -> R.string.checklist_colour
    ChecklistField.Clarity -> R.string.checklist_clarity
    ChecklistField.Smell -> R.string.checklist_smell
    ChecklistField.Litter -> R.string.checklist_litter
    ChecklistField.OilFilm -> R.string.checklist_oil_film
    ChecklistField.Algae -> R.string.checklist_algae
    ChecklistField.DeadFish -> R.string.checklist_dead_fish
}

@StringRes
internal fun WaterColour.labelRes(): Int = when (this) {
    WaterColour.Clear -> R.string.colour_clear
    WaterColour.Brown -> R.string.colour_brown
    WaterColour.Green -> R.string.colour_green
    WaterColour.Grey -> R.string.colour_grey
}

@StringRes
internal fun WaterClarity.labelRes(): Int = when (this) {
    WaterClarity.Clear -> R.string.clarity_clear
    WaterClarity.Cloudy -> R.string.clarity_cloudy
    WaterClarity.Murky -> R.string.clarity_murky
}

@StringRes
internal fun WaterSmell.labelRes(): Int = when (this) {
    WaterSmell.None -> R.string.smell_none
    WaterSmell.Earthy -> R.string.smell_earthy
    WaterSmell.Sewage -> R.string.smell_sewage
    WaterSmell.Chemical -> R.string.smell_chemical
}

@StringRes
internal fun LitterAmount.labelRes(): Int = when (this) {
    LitterAmount.None -> R.string.litter_none
    LitterAmount.Some -> R.string.litter_some
    LitterAmount.ALot -> R.string.litter_a_lot
}

@StringRes
internal fun Presence.labelRes(): Int = when (this) {
    Presence.Absent -> R.string.presence_absent
    Presence.Present -> R.string.presence_present
}
