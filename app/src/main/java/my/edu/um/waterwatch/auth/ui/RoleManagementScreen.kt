package my.edu.um.waterwatch.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.auth.ASSIGNABLE_ROLES
import my.edu.um.waterwatch.auth.RoleChangeError
import my.edu.um.waterwatch.auth.RoleManagementResult
import my.edu.um.waterwatch.auth.RoleManagementUiState
import my.edu.um.waterwatch.auth.RoleManagementViewModel
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

/** FR1.3: an admin makes a user a steward or an admin, or returns them to member. */
@Composable
fun RoleManagementScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoleManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RoleManagementContent(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onRoleChange = viewModel::onRoleChange,
        onSubmit = viewModel::submit,
        onBack = onBack,
        modifier = modifier,
    )
}

/** Shown instead of the admin screens to anyone who is not an admin. */
@Composable
fun NoAccessScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.roles_no_access_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.roles_no_access_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onBack) { Text(stringResource(R.string.roles_back)) }
    }
}

@Composable
private fun RoleManagementContent(
    state: RoleManagementUiState,
    onEmailChange: (String) -> Unit,
    onRoleChange: (UserRole) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AuthHeader(
            title = stringResource(R.string.roles_title),
            subtitle = stringResource(R.string.roles_subtitle),
        )
        AuthTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = stringResource(R.string.auth_email_label),
            error = state.emailError?.message(),
            hint = stringResource(R.string.auth_email_hint),
            keyboardType = KeyboardType.Email,
            enabled = !state.isSubmitting,
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.roles_new_role_label), style = MaterialTheme.typography.titleSmall)
            ASSIGNABLE_ROLES.forEach { role ->
                RoleChoiceRow(
                    label = stringResource(role.labelRes()),
                    selected = state.newRole == role,
                    enabled = !state.isSubmitting,
                    onSelect = { onRoleChange(role) },
                )
            }
        }
        if (state.newRole == UserRole.ADMIN) {
            Text(stringResource(R.string.roles_admin_notice), style = MaterialTheme.typography.bodyMedium)
        }
        when (val result = state.result) {
            is RoleManagementResult.Changed -> AuthMessage(
                stringResource(R.string.roles_success, result.email, stringResource(result.role.labelRes())),
                isError = false,
            )
            is RoleManagementResult.Failed -> AuthMessage(stringResource(result.error.errorRes()), isError = true)
            null -> Unit
        }
        PrimaryActionButton(
            label = stringResource(if (state.isSubmitting) R.string.roles_apply_progress else R.string.roles_apply),
            onClick = onSubmit,
            enabled = !state.isSubmitting,
        )
        TextButton(onClick = onBack, enabled = !state.isSubmitting, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.roles_back))
        }
    }
}

@Composable
private fun RoleChoiceRow(label: String, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
    }
}

private fun UserRole.labelRes(): Int = when (this) {
    UserRole.MEMBER -> R.string.roles_role_member
    UserRole.STEWARD -> R.string.roles_role_steward
    UserRole.ADMIN -> R.string.roles_role_admin
}

private fun RoleChangeError.errorRes(): Int = when (this) {
    RoleChangeError.NotFound -> R.string.roles_error_not_found
    RoleChangeError.PermissionDenied -> R.string.roles_error_denied
    RoleChangeError.OwnRole -> R.string.roles_error_own
    RoleChangeError.Network -> R.string.roles_error_network
    RoleChangeError.NotAvailable -> R.string.roles_error_not_available
    RoleChangeError.Unknown -> R.string.roles_error_unknown
}

@Preview(showBackground = true)
@Composable
private fun RoleManagementPreview() {
    WaterWatchTheme {
        RoleManagementContent(
            state = RoleManagementUiState(
                email = "ali@siswa.um.edu.my",
                result = RoleManagementResult.Changed("ali@siswa.um.edu.my", UserRole.STEWARD),
            ),
            onEmailChange = {}, onRoleChange = {}, onSubmit = {}, onBack = {},
        )
    }
}
