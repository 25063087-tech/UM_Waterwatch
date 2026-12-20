package my.edu.um.waterwatch.observe.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.observe.LocationStatus
import my.edu.um.waterwatch.observe.SiteOption
import kotlin.math.roundToInt

@Composable
fun LocationCard(
    status: LocationStatus,
    siteOptions: List<SiteOption>,
    selectedSite: SiteOption?,
    onSiteSelected: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (status) {
                LocationStatus.Locating -> LocatingRow()
                LocationStatus.PermissionDenied -> ProblemContent(
                    icon = Icons.Filled.Warning,
                    title = stringResource(R.string.location_permission_denied_title),
                    body = stringResource(R.string.location_permission_denied_body),
                    onRetry = onRetry,
                    onOpenSettings = onOpenSettings,
                )
                LocationStatus.Unavailable -> ProblemContent(
                    icon = Icons.Filled.Warning,
                    title = stringResource(R.string.location_unavailable_title),
                    body = stringResource(R.string.location_unavailable_body),
                    onRetry = onRetry,
                    onOpenSettings = null,
                )
                LocationStatus.SiteNotFound -> ProblemContent(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.location_site_not_found_title),
                    body = stringResource(R.string.location_site_not_found_body),
                    onRetry = onRetry,
                    onOpenSettings = null,
                )
                is LocationStatus.Available -> if (selectedSite != null) {
                    SiteContent(selectedSite, siteOptions, onSiteSelected, onRetry, enabled)
                }
            }
        }
    }
}

@Composable
private fun LocatingRow() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
        Text(stringResource(R.string.location_locating), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SiteContent(
    selected: SiteOption,
    options: List<SiteOption>,
    onSiteSelected: (String) -> Unit,
    onRefresh: () -> Unit,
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
            Text(selected.site.name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.location_distance_from_site, formatDistance(selected.distanceM)),
                style = MaterialTheme.typography.bodyMedium,
                color = colours.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRefresh, enabled = enabled) {
            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.location_refresh))
        }
    }
    OnSiteBadge(offSite = selected.isOffSite)
    if (selected.isOffSite) {
        Text(
            stringResource(R.string.location_off_site_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = colours.error,
        )
    }
    SitePicker(options, onSiteSelected, enabled)
    // Only test data is labelled as such; a real UM site never gets this note.
    if (selected.site.demo) {
        Text(
            stringResource(R.string.location_demo_sites),
            style = MaterialTheme.typography.labelSmall,
            color = colours.onSurfaceVariant,
        )
    }
}

@Composable
private fun OnSiteBadge(offSite: Boolean) {
    val colours = MaterialTheme.colorScheme
    val (icon, label, tint) = if (offSite) {
        Triple(Icons.Filled.Warning, R.string.location_off_site, colours.error)
    } else {
        Triple(Icons.Filled.CheckCircle, R.string.location_on_site, colours.primary)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = tint)
    }
}

@Composable
private fun SitePicker(
    options: List<SiteOption>,
    onSiteSelected: (String) -> Unit,
    enabled: Boolean,
) {
    if (options.size < 2) return
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled) {
            Text(stringResource(R.string.location_change_site))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text("${option.site.name} · ${formatDistance(option.distanceM)}") },
                    onClick = {
                        expanded = false
                        onSiteSelected(option.site.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun ProblemContent(
    icon: ImageVector,
    title: String,
    body: String,
    onRetry: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    tint: Color = MaterialTheme.colorScheme.error,
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        if (onOpenSettings != null) {
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.location_open_settings)) }
        }
        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.location_retry)) }
    }
}

/** Metres below 1 km, otherwise kilometres with one decimal. */
@Composable
fun formatDistance(metres: Double): String = if (metres < 1_000) {
    stringResource(R.string.distance_metres, metres.roundToInt())
} else {
    stringResource(R.string.distance_kilometres, metres / 1_000)
}
