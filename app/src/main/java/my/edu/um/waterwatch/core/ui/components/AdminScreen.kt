package my.edu.um.waterwatch.core.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.data.AdminWrite

/** A full screen with a title and a back button, used by the admin tools. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminScreen(title: String, onBack: () -> Unit, backEnabled: Boolean = true, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = {
                IconButton(onClick = onBack, enabled = backEnabled) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.site_back))
                }
            },
        )
        content()
    }
}

@StringRes
internal fun AdminWrite.messageRes(): Int = when (this) {
    AdminWrite.SAVED -> R.string.admin_saved
    AdminWrite.CHANGED -> R.string.admin_error_changed
    AdminWrite.DENIED -> R.string.admin_error_denied
    AdminWrite.OFFLINE -> R.string.admin_error_offline
    AdminWrite.FAILED -> R.string.admin_error_failed
}
