package my.edu.um.waterwatch.core.session

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.core.model.UserRole

/**
 * Shows [content] only to a user whose role is at least [minimum] (FR1.3).
 *
 * While the role is still being read nothing is shown. Anyone below [minimum] sees [fallback].
 * This hides the UI only; firestore.rules still decide what the server accepts.
 *
 * ```
 * RequireRole(UserRole.STEWARD) { StewardReadingForm() }
 * RequireRole(UserRole.ADMIN, fallback = { Text("Admins only") }) { ExportButton() }
 * ```
 */
@Composable
fun RequireRole(
    minimum: UserRole,
    fallback: @Composable () -> Unit = {},
    viewModel: RoleViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val role by viewModel.role.collectAsStateWithLifecycle()
    when (val current = role) {
        null -> Unit
        else -> if (current.canActAs(minimum)) content() else fallback()
    }
}
