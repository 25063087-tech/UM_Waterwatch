package my.edu.um.waterwatch.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import my.edu.um.waterwatch.auth.AuthGateViewModel
import my.edu.um.waterwatch.auth.GateState
import my.edu.um.waterwatch.auth.ui.AuthLoadingScreen
import my.edu.um.waterwatch.auth.ui.ForgotPasswordScreen
import my.edu.um.waterwatch.auth.ui.LoginScreen
import my.edu.um.waterwatch.auth.ui.NotUmAccountScreen
import my.edu.um.waterwatch.auth.ui.SignUpScreen
import my.edu.um.waterwatch.auth.ui.VerifyEmailScreen

/** Screens of the signed-out flow. */
object AuthRoutes {
    const val LOGIN = "auth/login"
    const val SIGN_UP = "auth/signup"
    const val FORGOT_PASSWORD = "auth/forgot"
}

/**
 * Top of the UI: picks the signed-out flow, the verification screen or the tabs
 * from the authentication state.
 *
 * Each part has its own navigation graph, so when the state changes (sign-in,
 * verification, sign-out) the previous back stack is discarded: Back from the tabs
 * can never return to the login screen, and signing out always starts at login.
 */
@Composable
fun WaterWatchRoot(
    modifier: Modifier = Modifier,
    viewModel: AuthGateViewModel = hiltViewModel(),
    pendingAlert: String? = null,
    onAlertHandled: () -> Unit = {},
) {
    val gate by viewModel.gateState.collectAsStateWithLifecycle()
    when (val state = gate) {
        GateState.Loading -> AuthLoadingScreen(modifier)
        GateState.Authentication -> AuthNavHost(onContinueAsGuest = viewModel::enterDemoMode, modifier = modifier)
        is GateState.VerifyEmail -> {
            val verification by viewModel.verification.collectAsStateWithLifecycle()
            VerifyEmailScreen(
                email = state.email,
                state = verification,
                onCheckVerification = viewModel::checkVerification,
                onResend = viewModel::resendVerificationEmail,
                onSignOut = viewModel::signOut,
                modifier = modifier,
            )
        }
        is GateState.NotUmAccount -> NotUmAccountScreen(state.email, onSignOut = viewModel::signOut, modifier = modifier)
        is GateState.Main -> WaterWatchApp(
            signedIn = state.signedIn,
            pendingAlert = pendingAlert,
            onAlertHandled = onAlertHandled,
            onRequestSignIn = viewModel::requestSignIn,
            onSignOut = viewModel::signOut,
            modifier = modifier,
        )
    }
}

@Composable
private fun AuthNavHost(onContinueAsGuest: () -> Unit, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = AuthRoutes.LOGIN, modifier = modifier) {
        composable(AuthRoutes.LOGIN) {
            LoginScreen(
                onCreateAccount = { navController.navigate(AuthRoutes.SIGN_UP) { launchSingleTop = true } },
                onForgotPassword = { navController.navigate(AuthRoutes.FORGOT_PASSWORD) { launchSingleTop = true } },
                onContinueAsGuest = onContinueAsGuest,
            )
        }
        composable(AuthRoutes.SIGN_UP) {
            SignUpScreen(onBackToLogin = { navController.popBackStack(AuthRoutes.LOGIN, inclusive = false) })
        }
        composable(AuthRoutes.FORGOT_PASSWORD) {
            ForgotPasswordScreen(onBackToLogin = { navController.popBackStack(AuthRoutes.LOGIN, inclusive = false) })
        }
    }
}
