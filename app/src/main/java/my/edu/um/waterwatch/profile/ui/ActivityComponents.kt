package my.edu.um.waterwatch.profile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.observe.ChecklistField
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterChecklist
import my.edu.um.waterwatch.observe.model.WaterSmell
import my.edu.um.waterwatch.observe.ui.decodePreview
import my.edu.um.waterwatch.observe.ui.labelRes
import my.edu.um.waterwatch.observe.ui.titleRes
import my.edu.um.waterwatch.profile.ActivityStats
import my.edu.um.waterwatch.profile.ObservationHistoryItem
import my.edu.um.waterwatch.profile.ProfileState
import my.edu.um.waterwatch.profile.WildlifeHistoryItem
import my.edu.um.waterwatch.wildlife.model.WildlifeSpeciesCatalog
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { heading() },
    )
}

/** Signed-out placeholder. No name, email or picture is shown until real sign-in exists. */
@Composable
fun ProfileCard(profile: ProfileState, modifier: Modifier = Modifier) {
    when (profile) {
        ProfileState.NotSignedIn -> ElevatedCard(modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(56.dp),
                )
                Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.profile_not_signed_in), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.profile_not_signed_in_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun StatsRow(stats: ActivityStats, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val cardModifier = Modifier
            .weight(1f)
            .fillMaxHeight()
        StatCard(Icons.Filled.Edit, stats.observationCount.toString(), stringResource(R.string.stats_observations), null, cardModifier)
        StatCard(Icons.Filled.Place, stats.uniqueSitesVisited.toString(), stringResource(R.string.stats_sites), null, cardModifier)
        val cleanUps = stats.cleanUpsJoined
        StatCard(
            icon = Icons.Filled.DateRange,
            value = cleanUps?.toString() ?: stringResource(R.string.stats_unavailable_value),
            label = stringResource(R.string.stats_cleanups),
            caption = if (cleanUps == null) stringResource(R.string.stats_unavailable) else null,
            modifier = cardModifier,
        )
    }
}

/** One statistic. Read aloud as a single item, for example "Sites visited: 2". */
@Composable
private fun StatCard(
    icon: ImageVector,
    value: String,
    label: String,
    caption: String?,
    modifier: Modifier = Modifier,
) {
    val spoken = stringResource(R.string.stats_content_description, label, caption ?: value)
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(
                value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (caption != null) {
                Text(
                    caption,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ObservationHistoryCard(item: ObservationHistoryItem, modifier: Modifier = Modifier) {
    OutlinedCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    item.siteName ?: stringResource(R.string.history_unknown_site),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    formatDateTime(item.deviceTime),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(
                        R.string.history_condition,
                        stringResource(item.checklist.colour.labelRes()),
                        stringResource(item.checklist.clarity.labelRes()),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                IssuesLine(item.checklist)
                if (item.offSite) {
                    StatusLine(Icons.Filled.Warning, stringResource(R.string.history_off_site), MaterialTheme.colorScheme.error)
                }
            }
            item.photoUri?.let { Thumbnail(it) }
        }
    }
}

/** Lists only the problems the user reported, so a clean reading stays short. */
@Composable
private fun IssuesLine(checklist: WaterChecklist) {
    val issues = buildList {
        if (checklist.smell != WaterSmell.None) {
            add(pair(ChecklistField.Smell, checklist.smell.labelRes()))
        }
        if (checklist.litter != LitterAmount.None) {
            add(pair(ChecklistField.Litter, checklist.litter.labelRes()))
        }
        if (checklist.oilFilm == Presence.Present) add(stringResource(ChecklistField.OilFilm.titleRes()))
        if (checklist.algae == Presence.Present) add(stringResource(ChecklistField.Algae.titleRes()))
        if (checklist.deadFish == Presence.Present) add(stringResource(ChecklistField.DeadFish.titleRes()))
    }
    if (issues.isEmpty()) {
        StatusLine(Icons.Filled.CheckCircle, stringResource(R.string.history_no_issues), MaterialTheme.colorScheme.primary)
    } else {
        StatusLine(
            Icons.Filled.Warning,
            stringResource(R.string.history_issues, issues.joinToString(stringResource(R.string.list_separator))),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun pair(field: ChecklistField, valueRes: Int): String =
    stringResource(R.string.history_issue_pair, stringResource(field.titleRes()), stringResource(valueRes))

@Composable
private fun StatusLine(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = tint)
    }
}

@Composable
fun WildlifeHistoryCard(item: WildlifeHistoryItem, modifier: Modifier = Modifier) {
    val species = WildlifeSpeciesCatalog.byId(item.speciesId)
    OutlinedCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(
                        R.string.history_wildlife_item,
                        species?.let { stringResource(it.nameRes) } ?: item.speciesId,
                        item.count,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    item.siteName ?: stringResource(R.string.history_unknown_site),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    formatDateTime(item.deviceTime),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item.photoUri?.let { Thumbnail(it) }
        }
    }
}

/** A small photo. Shows nothing if the image can no longer be read. */
@Composable
private fun Thumbnail(uri: String) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) { decodePreview(context, uri.toUri(), maxEdgePx = THUMBNAIL_PX) }
    }
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(72.dp)
            .clip(shape),
    ) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.matchParentSize()) {}
        image?.let {
            Image(
                bitmap = it,
                contentDescription = stringResource(R.string.history_photo_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

private const val THUMBNAIL_PX = 256

/** Friendly empty state with a hint about what to do next. */
@Composable
fun EmptyState(title: String?, body: String, modifier: Modifier = Modifier) {
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun formatDateTime(instant: Instant): String {
    val locale = LocalLocale.current.platformLocale
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .withZone(ZoneId.systemDefault())
    return formatter.format(instant)
}
