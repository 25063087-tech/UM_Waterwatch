package my.edu.um.waterwatch.sites.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.WaterBody
import my.edu.um.waterwatch.core.ui.components.AdminScreen
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.core.ui.components.messageRes
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

/** FR6.1: an admin picks a site and edits it. Show it only inside RequireRole(ADMIN). */
@Composable
fun SiteAdminScreen(onBack: () -> Unit, viewModel: SiteAdminViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val edit = state.edit
    BackHandler(enabled = edit != null) { viewModel.close() }
    AdminScreen(
        title = stringResource(if (edit == null) R.string.sites_manage_title else R.string.sites_edit_title),
        onBack = { if (edit == null) onBack() else viewModel.close() },
        backEnabled = edit?.saving != true,
    ) {
        if (edit == null) {
            SiteList(state, onRetry = viewModel::reload, onOpen = viewModel::open)
        } else {
            SiteEditForm(edit, state.waterBodies, onChange = viewModel::change, onSave = viewModel::save)
        }
    }
}

@Composable
private fun SiteList(state: SiteAdminUiState, onRetry: () -> Unit, onOpen: (Site) -> Unit) {
    val sites = state.sites
    when {
        state.failed -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.site_load_failed))
            PrimaryActionButton(stringResource(R.string.location_retry), onClick = onRetry)
        }
        sites == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        else -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.saved?.let { name ->
                item {
                    Text(
                        stringResource(R.string.sites_saved, name),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (sites.isEmpty()) item { Text(stringResource(R.string.site_empty_list)) }
            items(sites, key = { it.id }) { site ->
                OutlinedCard(onClick = { onOpen(site) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(site.name, style = MaterialTheme.typography.titleMedium)
                        state.waterBodies.find { it.id == site.waterBodyId }?.let {
                            Text(it.name, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!site.active) {
                            Text(stringResource(R.string.sites_hidden), style = MaterialTheme.typography.labelLarge)
                        }
                        if (site.demo) {
                            Text(stringResource(R.string.site_demo), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteEditForm(
    edit: SiteEdit,
    waterBodies: List<WaterBody>,
    onChange: (SiteForm.() -> SiteForm) -> Unit,
    onSave: () -> Unit,
) {
    val form = edit.form
    val enabled = !edit.saving
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = form.name, onValueChange = { onChange { copy(name = it) } }, enabled = enabled,
            label = { Text(stringResource(R.string.sites_name)) }, singleLine = true, isError = !form.nameValid,
            supportingText = {
                val hint = if (form.nameValid) R.string.note_counter else R.string.sites_name_error
                Text(stringResource(hint, form.name.trim().length, SITE_NAME_LIMIT))
            },
            modifier = Modifier.fillMaxWidth(),
        )
        WaterBodyPicker(form.waterBodyId, waterBodies, enabled) { onChange { copy(waterBodyId = it) } }
        DegreesField(R.string.sites_latitude, form.latitude, form.latitudeValid, 90, enabled) {
            onChange { copy(latitude = it) }
        }
        DegreesField(R.string.sites_longitude, form.longitude, form.longitudeValid, 180, enabled) {
            onChange { copy(longitude = it) }
        }
        val moved = edit.result?.let { metresMoved(edit.original, it) } ?: 0
        if (moved > 0) {
            Text(
                pluralStringResource(R.plurals.sites_moved, moved, moved),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        OutlinedTextField(
            value = form.description, onValueChange = { onChange { copy(description = it) } }, enabled = enabled,
            label = { Text(stringResource(R.string.sites_description)) }, minLines = 3, isError = !form.descriptionValid,
            supportingText = {
                Text(stringResource(R.string.note_counter, form.description.trim().length, SITE_DESCRIPTION_LIMIT))
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            Modifier.fillMaxWidth().toggleable(form.active, enabled = enabled, role = Role.Switch) {
                onChange { copy(active = it) }
            },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.sites_active))
                Text(stringResource(R.string.sites_active_hint), style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = form.active, onCheckedChange = null, enabled = enabled)
        }
        edit.error?.let {
            Text(
                stringResource(it.messageRes()),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        PrimaryActionButton(
            stringResource(if (edit.saving) R.string.admin_saving else R.string.sites_save),
            onClick = onSave, enabled = edit.canSave,
        )
    }
}

@Composable
private fun DegreesField(
    label: Int, value: String, valid: Boolean, limit: Int, enabled: Boolean, onChange: (String) -> Unit,
) {
    // The usual text keyboard: many number keyboards have no minus sign.
    OutlinedTextField(
        value = value, onValueChange = onChange, enabled = enabled, singleLine = true, isError = !valid,
        label = { Text(stringResource(label)) },
        supportingText = if (valid) null else ({ Text(stringResource(R.string.sites_degrees_error, limit)) }),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun WaterBodyPicker(selected: String, options: List<WaterBody>, enabled: Boolean, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true }, enabled = enabled && options.isNotEmpty(), modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.sites_water_body, options.find { it.id == selected }?.name ?: selected))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { body ->
                DropdownMenuItem(text = { Text(body.name) }, onClick = {
                    expanded = false
                    onSelect(body.id)
                })
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun SiteEditPreview() {
    val site = Site("preview", "Tasik Varsiti - jetty", "lake", Coordinates(3.12, 101.65), "By the kayak jetty.")
    WaterWatchTheme {
        SiteEditForm(SiteEdit(site, SiteForm.of(site).copy(latitude = "3.121")), emptyList(), onChange = {}, onSave = {})
    }
}
