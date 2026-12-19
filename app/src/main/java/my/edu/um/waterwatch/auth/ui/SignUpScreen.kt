package my.edu.um.waterwatch.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.auth.SignUpUiState
import my.edu.um.waterwatch.auth.SignUpViewModel
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@Composable
fun SignUpScreen(
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SignUpViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SignUpContent(
        state = state,
        actions = SignUpActions(
            onNameChange = viewModel::onNameChange,
            onAgeChange = viewModel::onAgeChange,
            onEmailChange = viewModel::onEmailChange,
            onPasswordChange = viewModel::onPasswordChange,
            onConfirmChange = viewModel::onConfirmPasswordChange,
            onTogglePassword = viewModel::onTogglePasswordVisibility,
            onToggleConfirm = viewModel::onToggleConfirmPasswordVisibility,
            onSubmit = viewModel::submit,
            onBackToLogin = onBackToLogin,
        ),
        modifier = modifier,
    )
}

private class SignUpActions(
    val onNameChange: (String) -> Unit,
    val onAgeChange: (String) -> Unit,
    val onEmailChange: (String) -> Unit,
    val onPasswordChange: (String) -> Unit,
    val onConfirmChange: (String) -> Unit,
    val onTogglePassword: () -> Unit,
    val onToggleConfirm: () -> Unit,
    val onSubmit: () -> Unit,
    val onBackToLogin: () -> Unit,
)

@Composable
private fun SignUpContent(state: SignUpUiState, actions: SignUpActions, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        actions.onSubmit()
    }
    val editable = !state.isSubmitting
    AuthScreenLayout(modifier) {
        IconButton(onClick = actions.onBackToLogin, enabled = editable) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.auth_back_to_login))
        }
        AuthHeader(
            title = stringResource(R.string.auth_sign_up_title),
            subtitle = stringResource(R.string.auth_sign_up_subtitle),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AuthTextField(
                value = state.name,
                onValueChange = actions.onNameChange,
                label = stringResource(R.string.auth_name_label),
                error = state.nameError?.message(),
                enabled = editable,
            )
            AuthTextField(
                value = state.age,
                onValueChange = actions.onAgeChange,
                label = stringResource(R.string.auth_age_label),
                error = state.ageError?.message(),
                keyboardType = KeyboardType.Number,
                enabled = editable,
            )
            AuthTextField(
                value = state.email,
                onValueChange = actions.onEmailChange,
                label = stringResource(R.string.auth_um_email_label),
                error = state.emailError?.message(),
                hint = stringResource(R.string.auth_email_hint),
                keyboardType = KeyboardType.Email,
                enabled = editable,
            )
            PasswordField(
                value = state.password,
                onValueChange = actions.onPasswordChange,
                label = stringResource(R.string.auth_password_label),
                visible = state.passwordVisible,
                onToggleVisibility = actions.onTogglePassword,
                error = if (state.passwordInvalid) stringResource(R.string.auth_password_weak) else null,
                enabled = editable,
            )
            PasswordChecklist(unmet = state.unmetPasswordRules, showErrors = state.submitAttempted)
            PasswordField(
                value = state.confirmPassword,
                onValueChange = actions.onConfirmChange,
                label = stringResource(R.string.auth_confirm_password_label),
                visible = state.confirmPasswordVisible,
                onToggleVisibility = actions.onToggleConfirm,
                error = if (state.confirmMismatch) stringResource(R.string.auth_password_mismatch) else null,
                imeAction = ImeAction.Done,
                onImeAction = submit,
                enabled = editable,
            )
        }
        state.error?.let { AuthMessage(stringResource(it.messageRes()), isError = true) }
        PrimaryActionButton(
            label = stringResource(if (state.isSubmitting) R.string.auth_sign_up_progress else R.string.auth_sign_up_button),
            onClick = submit,
            enabled = editable,
        )
        TextButton(onClick = actions.onBackToLogin, enabled = editable, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.auth_go_to_login))
        }
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun SignUpPreview() {
    WaterWatchTheme {
        SignUpContent(
            state = SignUpUiState(name = "Aisyah", age = "21", email = "aisyah@siswa.um.edu.my", password = "water1"),
            actions = SignUpActions({}, {}, {}, {}, {}, {}, {}, {}, {}),
        )
    }
}
