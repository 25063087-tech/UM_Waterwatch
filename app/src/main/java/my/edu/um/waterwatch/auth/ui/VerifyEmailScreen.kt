package my.edu.um.waterwatch.auth.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.auth.ResendStatus
import my.edu.um.waterwatch.auth.VerificationUiState
import my.edu.um.waterwatch.core.ui.components.PrimaryActionButton
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

/**
 * Shown to a signed-in user whose UM email is not verified yet. The tabs stay
 * closed until it is. Checks again whenever the app returns to the foreground,
 * which is usually right after the user tapped the link in their email app.
 */
@Composable
fun VerifyEmailScreen(
    email: String,
    state: VerificationUiState,
    onCheckVerification: (userInitiated: Boolean) -> Unit,
    onResend: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LifecycleResumeEffect(Unit) {
        onCheckVerification(false)
        onPauseOrDispose {}
    }
    AuthScreenLayout(modifier) {
        Icon(
            Icons.Filled.Email,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        AuthHeader(
            title = stringResource(R.string.auth_verify_title),
            subtitle = stringResource(R.string.auth_verify_body, email),
        )
        Text(
            stringResource(R.string.auth_verify_spam_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.stillUnverified) {
            AuthMessage(stringResource(R.string.auth_verify_not_yet), isError = true)
        }
        when (state.resend) {
            ResendStatus.Sent -> AuthMessage(stringResource(R.string.auth_verify_resent, email), isError = false)
            ResendStatus.Failed -> AuthMessage(stringResource(R.string.auth_verify_resend_failed), isError = true)
            ResendStatus.TooManyRequests -> AuthMessage(stringResource(R.string.auth_error_too_many_requests), isError = true)
            ResendStatus.Idle, ResendStatus.Sending -> Unit
        }
        PrimaryActionButton(
            label = stringResource(if (state.isChecking) R.string.auth_verify_checking else R.string.auth_verify_done),
            onClick = { onCheckVerification(true) },
            enabled = !state.isChecking,
        )
        OutlinedButton(
            onClick = onResend,
            enabled = state.resend != ResendStatus.Sending,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                stringResource(
                    if (state.resend == ResendStatus.Sending) R.string.auth_verify_resending else R.string.auth_verify_resend,
                ),
            )
        }
        TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.auth_verify_other_account))
        }
    }
}

/** A signed-in account outside the UM domains, for example one created outside the app. */
@Composable
fun NotUmAccountScreen(email: String, onSignOut: () -> Unit, modifier: Modifier = Modifier) {
    AuthScreenLayout(modifier) {
        Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(48.dp),
        )
        AuthHeader(
            title = stringResource(R.string.auth_not_um_title),
            subtitle = stringResource(R.string.auth_not_um_body, email),
        )
        PrimaryActionButton(label = stringResource(R.string.auth_sign_out), onClick = onSignOut)
    }
}

@Preview(showBackground = true)
@Composable
private fun VerifyEmailPreview() {
    WaterWatchTheme {
        VerifyEmailScreen(
            email = "aisyah@siswa.um.edu.my",
            state = VerificationUiState(stillUnverified = true),
            onCheckVerification = {},
            onResend = {},
            onSignOut = {},
        )
    }
}
