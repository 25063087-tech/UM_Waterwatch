package my.edu.um.waterwatch.events

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.Transaction
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.firebase.decodeEach
import my.edu.um.waterwatch.core.firebase.schemaData
import my.edu.um.waterwatch.core.firebase.snapshotFlow
import my.edu.um.waterwatch.core.model.Event
import my.edu.um.waterwatch.core.model.EventCheckInSecret
import my.edu.um.waterwatch.core.model.EventOutcome
import my.edu.um.waterwatch.core.model.EventRegistration
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.core.model.firestore.CheckInSecretCodec
import my.edu.um.waterwatch.core.model.firestore.EventCodec
import my.edu.um.waterwatch.core.model.firestore.EventFields
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.RegistrationCodec
import my.edu.um.waterwatch.core.model.firestore.RegistrationFields
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object EventModule {
    @Provides
    @Singleton
    fun provideEvents(session: FirebaseSession, clock: Clock): EventRepository =
        session.firestore?.let { FirestoreEventRepository(session, it, clock) }
            ?: DemoEventRepository(clock)
}

// A stale token must not block cached events offline. Admin writes still require a fresh claim.
internal suspend fun eventAdminForDisplay(readRole: suspend () -> String?): Boolean =
    try {
        withTimeoutOrNull(3_000L) { readRole() } == UserRole.ADMIN.wire
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        false
    }

private class FirestoreEventRepository(
    private val session: FirebaseSession,
    private val db: FirebaseFirestore,
    private val clock: Clock,
) : EventRepository {
    private val events = db.collection(FirestoreCollections.EVENTS)

    private fun DocumentReference.secret() =
        collection(FirestoreCollections.EVENT_PRIVATE).document(FirestoreCollections.CHECK_IN_DOC)

    private fun member() = checkNotNull(session.writerUid) { "Sign in with a verified UM email." }

    private suspend fun requireAdmin(): String {
        val uid = member()
        check(session.readingRole(uid, refresh = true) == UserRole.ADMIN.wire) {
            "An administrator account is required."
        }
        return uid
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(): Flow<EventsData> =
        checkNotNull(session.observeUser()).flatMapLatest { user ->
            val uid = user?.takeIf(session::canWrite)?.uid ?: return@flatMapLatest flowOf(EventsData())
            val admin = eventAdminForDisplay { session.readingRole(uid) }
            val mine = db.collectionGroup(FirestoreCollections.REGISTRATIONS)
                .whereEqualTo(RegistrationFields.UID, uid)
            combine(events.orderBy(EventFields.START).snapshotFlow(), mine.snapshotFlow()) { all, own ->
                EventsData(
                    events = all.decodeEach(EventCodec),
                    registrations = own.decodeEach(RegistrationCodec)
                        .associate { it.eventId to it.copy(checkInCode = null) },
                    isAdmin = admin,
                    signedIn = true,
                    uid = uid,
                )
            }
        }

    override suspend fun create(event: Event): String {
        requireAdmin()
        val ref = events.document()
        val item = event.asNew(ref.id, demo = false)
        val secret = EventCheckInSecret(ref.id, newCheckInCode())
        // Publish the event and QR together, with server confirmation even on a flaky connection.
        db.runTransaction { tx ->
            tx.set(ref, EventCodec.encode(item))
            tx.set(ref.secret(), CheckInSecretCodec.encode(secret))
            Unit
        }.await()
        return ref.id
    }

    override suspend fun qrCode(eventId: String): String {
        val uid = requireAdmin()
        val doc = events.document(eventId).secret().get(Source.SERVER).await()
        check(session.writerUid == uid) { "The signed-in account changed." }
        return CheckInSecretCodec.decode(eventId, doc.schemaData()).secret
    }

    /** Both documents are read before either write, following Track 6's registration contract. */
    private suspend fun changeRegistration(
        eventId: String,
        change: Transaction.(Event, EventRegistration?, DocumentReference) -> Unit,
    ) {
        val uid = member()
        val ref = events.document(eventId)
        val mine = ref.collection(FirestoreCollections.REGISTRATIONS).document(uid)
        db.runTransaction { tx ->
            val event = EventCodec.decode(eventId, tx.get(ref).schemaData())
            val registration = tx.get(mine).takeIf { it.exists() }
                ?.let { RegistrationCodec.decode(uid, it.schemaData()) }
            tx.change(event, registration, mine)
        }.await()
    }

    override suspend fun register(eventId: String) = changeRegistration(eventId) { event, current, mine ->
        event.requireRegistrationOpen(current != null, clock.instant())
        val entry = EventRegistration(eventId, mine.id)
        set(mine, RegistrationCodec.encode(entry, FieldValue.serverTimestamp()))
        update(events.document(eventId), EventFields.REGISTERED_COUNT, event.registeredCount + 1)
    }

    override suspend fun cancel(eventId: String) = changeRegistration(eventId) { event, current, mine ->
        event.requireCancellationOpen(current, clock.instant())
        delete(mine)
        update(events.document(eventId), EventFields.REGISTERED_COUNT, event.registeredCount - 1)
    }

    override suspend fun checkIn(eventId: String, code: String) =
        changeRegistration(eventId) { event, current, mine ->
            event.requireCheckInOpen(current, clock.instant())
            require(code.isNotBlank()) { "Scan the event QR code." }
            // Only the rules compare the secret. A denied or offline write never reports success.
            update(
                mine,
                mapOf(
                    RegistrationFields.CHECKED_IN_AT to FieldValue.serverTimestamp(),
                    RegistrationFields.CHECK_IN_CODE to code,
                ),
            )
        }

    override suspend fun recordOutcome(eventId: String, outcome: EventOutcome) {
        requireAdmin()
        val ref = events.document(eventId)
        db.runTransaction { tx ->
            EventCodec.decode(eventId, tx.get(ref).schemaData()).validateOutcome(outcome, clock.instant())
            tx.update(ref, EventFields.OUTCOME, EventCodec.encodeOutcome(outcome))
            Unit
        }.await()
    }
}
