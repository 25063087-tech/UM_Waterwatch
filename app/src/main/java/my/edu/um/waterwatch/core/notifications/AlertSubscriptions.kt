package my.edu.um.waterwatch.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.UserFields
import javax.inject.Inject
import javax.inject.Singleton

internal const val EVENT_CHANNEL = "waterwatch.events"
internal const val INCIDENT_CHANNEL = "waterwatch.incidents"

/** The project has no FirebaseInitProvider. Never touch FCM before FirebaseSession starts its app. */
@Singleton
class AlertSubscriptions @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: FirebaseSession,
) {
    private val notifications = context.getSystemService(NotificationManager::class.java)!!
    private val preferences = context.getSharedPreferences("waterwatch_alerts", Context.MODE_PRIVATE)
    private val refresh = MutableStateFlow(0)

    fun start() {
        val users = session.observeUser() ?: return
        notifications.createNotificationChannels(
            listOf(
                NotificationChannel(EVENT_CHANNEL, context.getString(R.string.alert_events), NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(INCIDENT_CHANNEL, context.getString(R.string.alert_incidents), NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            combine(users, refresh) { _, _ -> session.writerUid }.collectLatest { uid ->
                if (uid == null || !notifications.areNotificationsEnabled()) {
                    if (preferences.contains("owner")) detach()
                    return@collectLatest
                }
                try {
                    val messaging = FirebaseMessaging.getInstance()
                    // Track 2 sends to users.fcmToken. Changing to an installation ID also
                    // requires a server migration, so retain the token API for this schema.
                    val token = messaging.token.await()
                    val responder = isResponder(session.readingRole(uid))
                    if (session.writerUid != uid) return@collectLatest
                    preferences.edit().putString("owner", uid).putBoolean("responder", responder).apply()
                    messaging.isAutoInitEnabled = true
                    messaging.subscribeToTopic(EVENT_TOPIC)
                    if (responder) messaging.subscribeToTopic(INCIDENT_TOPIC)
                    else messaging.unsubscribeFromTopic(INCIDENT_TOPIC)
                    // Narrow update: never recreate or overwrite a profile or its role.
                    session.firestore?.collection(FirestoreCollections.USERS)?.document(uid)
                        ?.update(UserFields.FCM_TOKEN, token)?.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Retry at the next resume, sign-in, ID token change or FCM token refresh.
                    Log.w("WaterWatch", "Notifications could not be synchronised.")
                }
            }
        }
    }

    fun refresh() = refresh.update { it + 1 }

    /** Best effort before sign-out. A stale direct message must still pass the recipient check. */
    fun detach() {
        val owner = preferences.getString("owner", null) ?: return
        preferences.edit().clear().apply()
        notifications.cancelAll()
        if (session.writerUid == owner) {
            session.firestore?.collection(FirestoreCollections.USERS)?.document(owner)
                ?.update(UserFields.FCM_TOKEN, null)
        }
        if (session.auth == null) return
        FirebaseMessaging.getInstance().apply {
            isAutoInitEnabled = false
            unsubscribeFromTopic(EVENT_TOPIC)
            unsubscribeFromTopic(INCIDENT_TOPIC)
        }
    }

    internal fun incoming(data: Map<String, String>): Alert? {
        val uid = session.writerUid ?: return null
        if (preferences.getString("owner", null) != uid) return null
        return Alert.forUser(data, uid, preferences.getBoolean("responder", false))
    }
}
