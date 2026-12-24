package my.edu.um.waterwatch.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.auth.AuthValidation
import my.edu.um.waterwatch.auth.ui.message
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme
import my.edu.um.waterwatch.profile.ProfileDetails
import my.edu.um.waterwatch.profile.ProfileEditorState
import my.edu.um.waterwatch.profile.ProfileSaveError
import my.edu.um.waterwatch.profile.ProfileState
import my.edu.um.waterwatch.profile.ProfileViewModel

/**
 * The profile card at the top of the Me tab, and its edit dialog. No profile
 * picture: that is planned separately.
 */
@Composable
fun ProfileSection(
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }

    ProfileCard(
        state = state,
        onEdit = viewModel::startEditing,
        onRetry = viewModel::retry,
        onRequestSignIn = onRequestSignIn,
        onSignOut = { confirmSignOut = true },
        modifier = modifier,
    )

    editor?.let { form ->
        ProfileEditorDialog(
            form = form,
            onNameChange = viewModel::onNameChange,
            onAgeChange = viewModel::onAgeChange,
            onBioChange = viewModel::onBioChange,
            onRemoveBio = viewModel::removeBio,
            onSave = viewModel::save,
            onCancel = viewModel::cancelEditing,
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.profile_sign_out_title)) },
            text = { Text(stringResource(R.string.profile_sign_out_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text(stringResource(R.string.auth_sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.profile_cancel)) }
            },
        )
    }
}

@Composable
private fun ProfileCard(
    state: ProfileState,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (state) {
                ProfileState.Loading -> Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Text(stringResource(R.string.profile_card_loading), style = MaterialTheme.typography.bodyMedium)
                }

                is ProfileState.NotSignedIn -> {
                    AvatarRow(
                        title = stringResource(R.string.profile_not_signed_in),
                        subtitle = stringResource(
                            if (state.canSignIn) R.string.profile_demo_body else R.string.profile_sign_in_unavailable,
                        ),
                    )
                    if (state.canSignIn) {
                        Button(onClick = onRequestSignIn, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.profile_sign_in_button))
                        }
                    }
                }

                ProfileState.Error -> {
                    Text(
                        stringResource(R.string.profile_card_error),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.location_retry)) }
                        TextButton(onClick = onSignOut) { Text(stringResource(R.string.auth_sign_out)) }
                    }
                }

                is ProfileState.SignedIn -> SignedInProfile(state, onEdit, onSignOut)
            }
        }
    }
}

@Composable
private fun SignedInProfile(state: ProfileState.SignedIn, onEdit: () -> Unit, onSignOut: () -> Unit) {
    val details = state.details
    val name = details?.name?.takeIf { it.isNotBlank() }
    AvatarRow(
        title = name ?: stringResource(R.string.profile_name_missing),
        subtitle = state.email,
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LabelledValue(
            label = stringResource(R.string.profile_age_label),
            value = details?.age?.toString() ?: stringResource(R.string.profile_value_not_set),
        )
        LabelledValue(
            label = stringResource(R.string.profile_bio_label),
            value = details?.bio ?: stringResource(R.string.profile_bio_empty),
        )
    }
    if (!state.isComplete) {
        Text(
            stringResource(R.string.profile_incomplete),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = onEdit) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.profile_edit), modifier = Modifier.padding(start = 8.dp))
        }
        TextButton(onClick = onSignOut) { Text(stringResource(R.string.auth_sign_out)) }
    }
}

@Composable
private fun AvatarRow(title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.AccountCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp),
        )
        Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LabelledValue(label: String, value: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ProfileEditorDialog(
    form: ProfileEditorState,
    onNameChange: (String) -> Unit,
    onAgeChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onRemoveBio: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val editable = !form.isSaving
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.profile_edit_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.auth_name_label)) },
                    singleLine = true,
                    enabled = editable,
                    isError = form.nameError != null,
                    supportingText = form.nameError?.let { error -> { Text(error.message()) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.age,
                    onValueChange = onAgeChange,
                    label = { Text(stringResource(R.string.auth_age_label)) },
                    singleLine = true,
                    enabled = editable,
                    isError = form.ageError != null,
                    supportingText = form.ageError?.let { error -> { Text(error.message()) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.bio,
                    onValueChange = onBioChange,
                    label = { Text(stringResource(R.string.profile_bio_field)) },
                    minLines = 3,
                    maxLines = 6,
                    enabled = editable,
                    isError = form.bioError != null,
                    supportingText = {
                        Text(
                            if (form.bioError != null) {
                                pluralStringResource(
                                    R.plurals.profile_bio_too_long, AuthValidation.BIO_MAX_LENGTH, AuthValidation.BIO_MAX_LENGTH,
                                )
                            } else {
                                stringResource(R.string.profile_bio_counter, form.bio.trim().length, AuthValidation.BIO_MAX_LENGTH)
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (form.bio.isNotEmpty()) {
                    TextButton(onClick = onRemoveBio, enabled = editable) {
                        Text(stringResource(R.string.profile_bio_remove))
                    }
                }
                form.saveError?.let { error ->
                    Text(
                        stringResource(
                            when (error) {
                                ProfileSaveError.Denied -> R.string.profile_save_denied
                                ProfileSaveError.Failed -> R.string.profile_save_failed
                            },
                        ),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = editable) {
                Text(stringResource(if (form.isSaving) R.string.profile_saving else R.string.profile_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = editable) { Text(stringResource(R.string.profile_cancel)) }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun SignedInProfilePreview() {
    WaterWatchTheme {
        ProfileCard(
            state = ProfileState.SignedIn(
                uid = "preview",
                email = "aisyah@siswa.um.edu.my",
                details = ProfileDetails(name = "Aisyah", age = 21, bio = "Biology student who loves Tasik Varsiti."),
            ),
            onEdit = {}, onRetry = {}, onRequestSignIn = {}, onSignOut = {},
        )
    }
}
