package my.edu.um.waterwatch.core.notifications

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import my.edu.um.waterwatch.R

/** Ask only after an explicit tap in Events or Incidents. Denial never blocks those screens. */
@Composable
internal fun NotificationPermission() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    if (asked || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        asked = true
        if (allowed) (context.applicationContext as my.edu.um.waterwatch.WaterWatchApplication).alerts.refresh()
    }
    TextButton(onClick = { request.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
        Text(stringResource(R.string.alert_enable))
    }
}
