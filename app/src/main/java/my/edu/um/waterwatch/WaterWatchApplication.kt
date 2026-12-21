package my.edu.um.waterwatch

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import my.edu.um.waterwatch.core.notifications.AlertSubscriptions
import javax.inject.Inject

@HiltAndroidApp
class WaterWatchApplication : Application() {
    @Inject lateinit var alerts: AlertSubscriptions

    override fun onCreate() {
        super.onCreate()
        alerts.start()
    }
}
