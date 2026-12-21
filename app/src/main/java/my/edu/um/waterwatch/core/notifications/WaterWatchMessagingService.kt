package my.edu.um.waterwatch.core.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import my.edu.um.waterwatch.MainActivity
import my.edu.um.waterwatch.R
import javax.inject.Inject

internal const val ALERT_EXTRA = "my.edu.um.waterwatch.ALERT"

@AndroidEntryPoint
class WaterWatchMessagingService : FirebaseMessagingService() {
    @Inject lateinit var alerts: AlertSubscriptions

    override fun onNewToken(token: String) = alerts.refresh()

    override fun onMessageReceived(message: RemoteMessage) {
        val alert = alerts.incoming(message.data) ?: return
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(ALERT_EXTRA, alert.wire)
        val open = PendingIntent.getActivity(
            this, alert.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = when (alert) {
            Alert.EVENT -> R.string.alert_new_event
            Alert.INCIDENT -> R.string.alert_new_incident
            Alert.RESOLVED -> R.string.alert_resolved
        }
        val channel = if (alert == Alert.EVENT) EVENT_CHANNEL else INCIDENT_CHANNEL
        val notice = NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_water_alert)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(alert.ordinal, notice)
    }
}
