package my.edu.um.waterwatch.auth.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.auth.ForgotPasswordUiState
import my.edu.um.waterwatch.auth.ForgotPasswordViewModel
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

/** FR1.2: asks for a UM email and sends a password reset link to it. */
@Composable
fun ForgotPasswordScreen(
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ForgotPasswordContent(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onSubmit = viewModel::submit,
        onBackToLogin = onBackToLogin,
        modifier = modifier,
    )
}

@Composable
private fun ForgotPasswordContent(
    state: ForgotPasswordUiState,
    onEmailChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    AuthScreenLayout(modifier) {
        AuthHeader(
            title = stringResource(R.string.auth_reset_title),
            subtitle = stringResource(R.string.auth_reset_subtitle),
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
        state.sentTo?.let { AuthMessage(stringResource(R.string.auth_reset_sent, it), isError = false) }
        if (state.noAccount) AuthMessage(stringResource(R.string.auth_reset_no_account), isError = true)
        state.error?.let { AuthMessage(stringResource(it.messageRes()), isError = true) }
        PrimaryActionButton(
            label = stringResource(if (state.isSubmitting) R.string.auth_reset_progress else R.string.auth_reset_button),
            onClick = {
                focus.clearFocus()
                onSubmit()
            },
            enabled = !state.isSubmitting,
        )
        TextButton(onClick = onBackToLogin, enabled = !state.isSubmitting, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.auth_reset_back))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ForgotPasswordPreview() {
    WaterWatchTheme {
        ForgotPasswordContent(
            state = ForgotPasswordUiState(email = "ali@siswa.um.edu.my", sentTo = "ali@siswa.um.edu.my"),
            onEmailChange = {}, onSubmit = {}, onBackToLogin = {},
        )
    }
}
