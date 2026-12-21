package my.edu.um.waterwatch.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.auth.LoginUiState
import my.edu.um.waterwatch.auth.LoginViewModel
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@Composable
fun LoginScreen(
    onCreateAccount: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LoginContent(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePassword = viewModel::onTogglePasswordVisibility,
        onSubmit = viewModel::submit,
        onCreateAccount = onCreateAccount,
        onContinueAsGuest = onContinueAsGuest,
        onForgotPassword = onForgotPassword,
        modifier = modifier,
    )
}

@Composable
private fun LoginContent(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onCreateAccount: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        onSubmit()
    }
    AuthScreenLayout(modifier) {
        AuthHeader(
            title = stringResource(R.string.auth_login_title),
            subtitle = stringResource(R.string.auth_login_subtitle),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AuthTextField(
                value = state.email,
                onValueChange = onEmailChange,
                label = stringResource(R.string.auth_email_label),
                error = state.emailError?.message(),
                hint = stringResource(R.string.auth_email_hint),
                keyboardType = KeyboardType.Email,
                enabled = !state.isSubmitting,
            )
            PasswordField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = stringResource(R.string.auth_password_label),
                visible = state.passwordVisible,
                onToggleVisibility = onTogglePassword,
                error = if (state.passwordMissing) stringResource(R.string.auth_password_empty) else null,
                imeAction = ImeAction.Done,
                onImeAction = submit,
                enabled = !state.isSubmitting,
            )
        }
        state.error?.let { AuthMessage(stringResource(it.messageRes()), isError = true) }
        PrimaryActionButton(
            label = stringResource(if (state.isSubmitting) R.string.auth_login_progress else R.string.auth_login_button),
            onClick = submit,
            enabled = !state.isSubmitting,
        )
        TextButton(onClick = onForgotPassword, enabled = !state.isSubmitting, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.auth_forgot_button))
        }
        TextButton(onClick = onCreateAccount, enabled = !state.isSubmitting, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.auth_go_to_sign_up))
        }
        HorizontalDivider()
        Text(
            stringResource(R.string.auth_guest_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = onContinueAsGuest, enabled = !state.isSubmitting, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.auth_guest_button))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginPreview() {
    WaterWatchTheme {
        LoginContent(
            state = LoginUiState(email = "ali@siswa.um.edu.my"),
            onEmailChange = {}, onPasswordChange = {}, onTogglePassword = {}, onSubmit = {},
            onCreateAccount = {}, onContinueAsGuest = {}, onForgotPassword = {},
        )
    }
}
