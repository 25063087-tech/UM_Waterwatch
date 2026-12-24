package my.edu.um.waterwatch.sites.page

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.ConditionReason
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.CAMPUS_ZONE
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.core.model.StewardReading
import my.edu.um.waterwatch.core.ui.components.ConditionBadge
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme
import my.edu.um.waterwatch.flags.ui.RecentObservations
import my.edu.um.waterwatch.sites.readings.ReadingField
import my.edu.um.waterwatch.sites.readings.StewardReadingForm
import my.edu.um.waterwatch.sites.readings.label
import java.text.NumberFormat
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SitePageScreen(onBack: () -> Unit, viewModel: SitePageViewModel = hiltViewModel()) {
    val page by viewModel.page.collectAsStateWithLifecycle()
    val reading by viewModel.reading.collectAsStateWithLifecycle()
    val hasReadingRole by viewModel.hasReadingRole.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    val data = (page as? SitePageState.Ready)?.data
    val canEdit = hasReadingRole && data?.site?.demo == false
    val showForm = editing && canEdit
    val leavingAllowed = reading != ReadingStatus.SAVING
    val isSaved = reading == ReadingStatus.SAVED || reading == ReadingStatus.QUEUED
    LaunchedEffect(isSaved, canEdit) {
        if (isSaved || !canEdit) editing = false
    }
    // Coming back from another tab: an admin may have edited the site or left out an observation there.
    LaunchedEffect(Unit) { viewModel.refreshShownPage() }
    BackHandler(enabled = showForm || !leavingAllowed) {
        if (leavingAllowed) editing = false
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(if (showForm) R.string.reading_add else R.string.site_details)) },
            navigationIcon = {
                IconButton(enabled = leavingAllowed, onClick = { if (showForm) editing = false else onBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.site_back))
                }
            },
        )
        when (val state = page) {
            SitePageState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
            SitePageState.Failed, SitePageState.Missing -> Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(if (state == SitePageState.Failed) R.string.site_load_failed else R.string.site_missing))
                PrimaryActionButton(stringResource(R.string.location_retry), onClick = { viewModel.reload() })
            }
            is SitePageState.Ready -> if (showForm) {
                StewardReadingForm(state.data.site.name, reading, viewModel::record, Modifier.weight(1f))
            } else {
                SiteDetailsContent(state.data, reading, canEdit, onAddReading = {
                    viewModel.clearReadingStatus()
                    editing = true
                })
            }
        }
    }
}

@Composable
private fun SiteDetailsContent(
    data: SitePageData,
    status: ReadingStatus,
    canEdit: Boolean,
    onAddReading: () -> Unit,
) {
    val site = data.site
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(site.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                data.waterBody?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (site.demo) Text(stringResource(R.string.site_demo), style = MaterialTheme.typography.labelLarge)
            }
        }
        item {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SiteHeading(stringResource(R.string.site_condition))
                    ConditionBadge(site.condition)
                    site.conditionReason?.let { Text(stringResource(it.label())) }
                    Text(stringResource(R.string.site_condition_count, site.conditionObservationCount))
                }
            }
        }
        item { SiteHeading(stringResource(R.string.site_trends)) }
        item { SiteTrendsChart(data.weeks) }
        item { SiteHeading(stringResource(R.string.site_recent_photos)) }
        item {
            if (data.photos.isEmpty()) {
                Text(stringResource(R.string.site_no_photos))
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(data.photos) { photo ->
                        val description = stringResource(R.string.site_observation_photo, data.photos.indexOf(photo) + 1)
                        OutlinedCard {
                            SubcomposeAsyncImage(
                                model = photo,
                                contentDescription = description,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(144.dp).height(96.dp),
                                error = { Text(stringResource(R.string.site_photo_unavailable), Modifier.padding(8.dp)) },
                            )
                        }
                    }
                }
            }
        }
        data.observations?.let { observations ->
            item { SiteHeading(stringResource(R.string.flag_recent_title)) }
            item { RecentObservations(site.name, observations) }
        }
        item { SiteHeading(stringResource(R.string.site_ecosystem)) }
        item {
            Text(site.description.ifBlank { stringResource(R.string.site_no_description) })
        }
        item { SiteHeading(stringResource(R.string.site_steward_readings)) }
        item {
            Text(stringResource(R.string.site_readings_explainer))
            if (data.readings.isEmpty()) Text(stringResource(R.string.site_no_readings), Modifier.padding(top = 6.dp))
        }
        items(data.readings, key = { it.id }) { ReadingCard(it) }
        if (status == ReadingStatus.SAVED || status == ReadingStatus.QUEUED) {
            item {
                Text(
                    stringResource(if (status == ReadingStatus.SAVED) R.string.reading_saved else R.string.reading_queued),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        if (canEdit) {
            item { PrimaryActionButton(stringResource(R.string.reading_add), onClick = onAddReading) }
        }
    }
}

@Composable
private fun SiteHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
private fun ReadingCard(reading: StewardReading) {
    val locale = LocalConfiguration.current.locales[0]
    val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale).withZone(CAMPUS_ZONE)
        .format(reading.createdAt ?: reading.deviceTime)
    val format = NumberFormat.getNumberInstance(locale)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(date, style = MaterialTheme.typography.labelLarge)
            Text(reading.method, style = MaterialTheme.typography.bodyMedium)
            if (reading.demo) Text(stringResource(R.string.site_demo), style = MaterialTheme.typography.labelMedium)
            listOf(
                ReadingField.PH to reading.ph,
                ReadingField.TEMPERATURE to reading.tempC,
                ReadingField.TURBIDITY to reading.turbidityNtu,
                ReadingField.OXYGEN to reading.doMgL,
            ).forEach { (field, value) ->
                if (value != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(field.label()), Modifier.weight(1f))
                        Text(format.format(value))
                    }
                }
            }
        }
    }
}

@StringRes
private fun ConditionReason.label(): Int = when (this) {
    ConditionReason.POLLUTION_SIGNS -> R.string.site_reason_pollution
    ConditionReason.HEAVY_LITTER -> R.string.site_reason_litter
    ConditionReason.WARNING_SIGNS -> R.string.site_reason_watch
    ConditionReason.NO_ISSUES -> R.string.site_reason_good
    ConditionReason.TOO_FEW_OBSERVATIONS -> R.string.site_reason_insufficient
}

@Preview(showBackground = true)
@Preview(showBackground = true, locale = "ms", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SiteDetailsPreview() {
    WaterWatchTheme {
        val sample = Site(
            "preview", "Tasik Varsiti", "lake", Coordinates(3.12, 101.65),
            condition = SiteCondition.WATCH, conditionReason = ConditionReason.WARNING_SIGNS,
            conditionObservationCount = 5, demo = true,
        )
        SiteDetailsContent(
            SitePageData(sample, null, weeklyTrends(emptyList(), Instant.now()), emptyList(), emptyList()),
            ReadingStatus.IDLE,
            canEdit = false,
            onAddReading = {},
        )
    }
}
