package my.edu.um.waterwatch.wildlife.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.observe.ui.formatDistance
import my.edu.um.waterwatch.wildlife.SharedLocation

/**
 * Read-only view of the location imported from the observation page. The
 * user changes it there, so it is set once for both reports.
 */
@Composable
fun SharedLocationCard(
    location: SharedLocation,
    onChangeLocation: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (location) {
                SharedLocation.Locating -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                    Text(stringResource(R.string.location_locating), style = MaterialTheme.typography.bodyMedium)
                }
                SharedLocation.Missing -> {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(stringResource(R.string.wildlife_location_missing_title), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.wildlife_location_missing_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedButton(onClick = onChangeLocation, enabled = enabled, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.wildlife_location_set))
                    }
                }
                is SharedLocation.Located -> LocatedContent(location, onChangeLocation, enabled)
            }
        }
    }
}

@Composable
private fun LocatedContent(
    location: SharedLocation.Located,
    onChangeLocation: () -> Unit,
    enabled: Boolean,
) {
    val colours = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = colours.primary, modifier = Modifier.size(28.dp))
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(location.site.name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.location_distance_from_site, formatDistance(location.distanceM)),
                style = MaterialTheme.typography.bodyMedium,
                color = colours.onSurfaceVariant,
            )
        }
    }
    val (icon, label, tint) = if (location.isOffSite) {
        Triple(Icons.Filled.Warning, R.string.location_off_site, colours.error)
    } else {
        Triple(Icons.Filled.CheckCircle, R.string.location_on_site, colours.primary)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = tint)
    }
    if (location.isOffSite) {
        Text(
            stringResource(R.string.wildlife_off_site_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = colours.error,
        )
    }
    Text(
        stringResource(R.string.wildlife_location_from_observation),
        style = MaterialTheme.typography.bodySmall,
        color = colours.onSurfaceVariant,
    )
    TextButton(onClick = onChangeLocation, enabled = enabled) {
        Text(stringResource(R.string.wildlife_location_change))
    }
}
