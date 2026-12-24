package my.edu.um.waterwatch.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterChecklist
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell
import my.edu.um.waterwatch.profile.ui.EmptyState
import my.edu.um.waterwatch.profile.ui.ObservationHistoryCard
import my.edu.um.waterwatch.profile.ui.ProfileSection
import my.edu.um.waterwatch.profile.ui.SectionHeading
import my.edu.um.waterwatch.profile.ui.StatsRow
import my.edu.um.waterwatch.profile.ui.ThemeSettingsSection
import my.edu.um.waterwatch.profile.ui.WildlifeHistoryCard
import java.time.Instant

/** Ways into the admin screens: roles (FR1.3), sites (FR6.1) and flagged observations (FR6.2). */
class AdminActions(val onManageRoles: () -> Unit, val onManageSites: () -> Unit, val onReviewFlags: () -> Unit)

/**
 * The Me tab: profile, activity summary and history, and the theme setting.
 *
 * @param signedIn True when activity comes from Firestore; otherwise it is on-device
 *   demo data and a notice says so.
 * @param admin Opens the admin tools. Pass it only for an admin; null hides them.
 */
@Composable
fun PersonalActivityScreen(
    modifier: Modifier = Modifier,
    signedIn: Boolean = false,
    onRequestSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    admin: AdminActions? = null,
    viewModel: PersonalActivityViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PersonalActivityContent(
        state = state,
        onRetry = viewModel::retry,
        showLocalNotice = !signedIn,
        admin = admin,
        profile = { ProfileSection(onRequestSignIn = onRequestSignIn, onSignOut = onSignOut) },
        modifier = modifier,
    )
}

@Composable
private fun PersonalActivityContent(
    state: PersonalActivityUiState,
    onRetry: () -> Unit,
    showLocalNotice: Boolean,
    admin: AdminActions?,
    profile: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") { Header() }
        // Shown in every state: the profile does not depend on activity data.
        item(key = "profile") { profile() }
        admin?.let { actions -> item(key = "admin") { AdminEntries(actions) } }
        when (state) {
            PersonalActivityUiState.Loading -> item(key = "loading") { LoadingState() }
            PersonalActivityUiState.Error -> item(key = "error") { ErrorState(onRetry) }
            is PersonalActivityUiState.Ready -> readyContent(state.content, showLocalNotice)
        }
        // Shown in every state: the setting does not depend on activity data.
        item(key = "theme-settings") { ThemeSettingsSection(Modifier.padding(top = 16.dp)) }
    }
}

private fun LazyListScope.readyContent(content: PersonalActivityContent, showLocalNotice: Boolean) {
    if (showLocalNotice) item(key = "local-notice") { LocalDataNotice() }

    item(key = "summary-title") { SectionHeading(stringResource(R.string.profile_summary_title), Modifier.padding(top = 8.dp)) }
    item(key = "summary") { StatsRow(content.stats) }

    item(key = "observations-title") {
        SectionHeading(stringResource(R.string.history_observations_title), Modifier.padding(top = 8.dp))
    }
    if (content.observationHistory.isEmpty()) {
        item(key = "observations-empty") {
            EmptyState(
                title = stringResource(R.string.history_observations_empty_title),
                body = stringResource(R.string.history_observations_empty_body),
            )
        }
    } else {
        items(content.observationHistory, key = { "obs-${it.localId}" }) { ObservationHistoryCard(it) }
    }

    item(key = "wildlife-title") {
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SectionHeading(stringResource(R.string.history_wildlife_title))
            Text(
                stringResource(R.string.history_wildlife_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (content.wildlifeHistory.isEmpty()) {
        item(key = "wildlife-empty") { EmptyState(title = null, body = stringResource(R.string.history_wildlife_empty)) }
    } else {
        items(content.wildlifeHistory, key = { "wild-${it.localId}" }) { WildlifeHistoryCard(it) }
    }
}

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.profile_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.profile_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AdminEntries(admin: AdminActions) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AdminEntry(R.string.roles_manage_entry_title, R.string.roles_manage_entry_body, admin.onManageRoles)
        AdminEntry(R.string.sites_manage_title, R.string.sites_manage_body, admin.onManageSites)
        AdminEntry(R.string.flags_title, R.string.flags_entry_body, admin.onReviewFlags)
    }
}

@Composable
private fun AdminEntry(@StringRes title: Int, @StringRes body: Int, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(title))
        }
    }
}

/** States plainly that this is temporary on-device data, not a synced record. */
@Composable
private fun LocalDataNotice() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(R.string.profile_local_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LoadingState() {
    Box(
        Modifier
            .padding(top = 48.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator()
            Text(stringResource(R.string.profile_loading), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ErrorState(onRetry: () -> Unit) {
    Column(
        Modifier
            .padding(top = 32.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.profile_error), style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.location_retry)) }
    }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun PersonalActivityPreview() {
    val checklist = WaterChecklist(
        WaterColour.Brown,
        WaterClarity.Murky,
        WaterSmell.Sewage,
        LitterAmount.Some,
        Presence.Present,
        Presence.Absent,
        Presence.Absent,
    )
    WaterWatchTheme {
        PersonalActivityContent(
            state = PersonalActivityUiState.Ready(
                PersonalActivityContent(
                    stats = ActivityStats(observationCount = 1, uniqueSitesVisited = 1, cleanUpsJoined = null),
                    observationHistory = listOf(
                        ObservationHistoryItem("preview", Instant.EPOCH, "Demo site A", checklist, offSite = true, photoUri = null),
                    ),
                    wildlifeHistory = emptyList(),
                ),
            ),
            onRetry = {},
            showLocalNotice = true,
            admin = null,
            profile = {},
        )
    }
}
