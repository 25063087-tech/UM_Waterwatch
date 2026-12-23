package my.edu.um.waterwatch.sites.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.components.ConditionBadge
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme
import my.edu.um.waterwatch.sites.DemoSiteRepository

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = hiltViewModel(),
    onOpenSite: (String) -> Unit = {},
    onReportIncident: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var attempts by remember { mutableIntStateOf(0) }
    var showSites by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(attempts) { viewModel.refreshSites() }
    if (showSites) {
        SitePicker(
            markers = state.markers,
            unavailable = state.sitesUnavailable,
            onRetry = { attempts++ },
            onDismiss = { showSites = false },
            onSelect = { id ->
                showSites = false
                onOpenSite(id)
            },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        MapLibreMap(
            markers = state.markers,
            outlines = state.outlines,
            cameraRequest = state.cameraRequest,
            onCameraRequestHandled = viewModel::onCameraRequestHandled,
            onMarkerClick = viewModel::onMarkerSelected,
            onMapClick = viewModel::onMarkerDismissed,
            contentDescription = stringResource(R.string.map_title),
            modifier = Modifier.fillMaxSize(),
        )
        androidx.compose.material3.FilledTonalButton(
            onClick = onReportIncident,
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.map_report_incident))
        }
        MapOverlay(
            selectedMarker = state.selectedMarker,
            onRecenter = viewModel::onRecenterRequested,
            onDismissMarker = viewModel::onMarkerDismissed,
            onBrowseSites = { showSites = true },
            onOpenSite = onOpenSite,
        )
    }
}

/** Controls drawn over the map. Kept separate so it can be previewed without a MapView. */
@Composable
private fun MapOverlay(
    selectedMarker: MapMarker?,
    onRecenter: () -> Unit,
    onDismissMarker: () -> Unit,
    onBrowseSites: () -> Unit = {},
    onOpenSite: (String) -> Unit = {},
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // Bottom inset keeps MapLibre's logo and attribution button (OpenStreetMap credit) visible.
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 48.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onBrowseSites,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Text(stringResource(R.string.site_browse))
                }
                SmallFloatingActionButton(onClick = onRecenter) {
                    Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.map_recenter))
                }
            }
            if (selectedMarker != null) {
                MarkerCard(selectedMarker, onDismissMarker) { onOpenSite(selectedMarker.id) }
            }
        }
    }
}

@Composable
private fun MarkerCard(marker: MapMarker, onDismiss: () -> Unit, onOpenSite: () -> Unit) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(marker.siteName, style = MaterialTheme.typography.titleMedium)
                ConditionBadge(marker.condition)
                Text(
                    stringResource(R.string.map_coordinates, marker.position.latitude, marker.position.longitude),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenSite, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.site_details))
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.map_close_marker))
            }
        }
    }
}

@Composable
private fun SitePicker(
    markers: List<MapMarker>,
    unavailable: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.site_browse)) },
        text = {
            if (markers.isEmpty()) {
                Text(stringResource(if (unavailable) R.string.site_load_failed else R.string.site_empty_list))
            } else {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(markers, key = { it.id }) { marker ->
                        TextButton(
                            onClick = { onSelect(marker.id) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(marker.siteName, modifier = Modifier.weight(1f))
                                ConditionBadge(marker.condition)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.site_close)) }
        },
        dismissButton = {
            if (unavailable) TextButton(onClick = onRetry) { Text(stringResource(R.string.location_retry)) }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun MapOverlayPreview() {
    WaterWatchTheme {
        MapOverlay(
            selectedMarker = DemoSiteRepository.DEMO_SITES.first().toMapMarker(),
            onRecenter = {},
            onDismissMarker = {},
        )
    }
}
