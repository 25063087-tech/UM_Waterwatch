package my.edu.um.waterwatch.core.photos

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.net.toUri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import com.google.firebase.firestore.Source
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import my.edu.um.waterwatch.BuildConfig
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.observe.ui.decodePreview
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [PhotoUploadQueue] on WorkManager, so an upload waits for a connection and survives
 * the app being closed or the phone restarting.
 *
 * Does nothing in a build without a photo service address (`photo.upload.url` in
 * local.properties): photos then stay on the phone and reports save without one.
 */
@Singleton
class WorkManagerPhotoUploadQueue @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PhotoUploadQueue {
    override suspend fun add(record: PhotoRecord, reportId: String, uid: String, keptUri: String) {
        if (BuildConfig.PHOTO_UPLOAD_URL.isBlank()) return
        val request = OneTimeWorkRequestBuilder<PhotoUploadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, FIRST_RETRY_S, TimeUnit.SECONDS)
            .setInputData(
                workDataOf(
                    PhotoUploadWorker.RECORD to record.name,
                    PhotoUploadWorker.REPORT_ID to reportId,
                    PhotoUploadWorker.UID to uid,
                    PhotoUploadWorker.PHOTO to keptUri,
                ),
            )
            .build()
        // Waits only until WorkManager has stored the job, never for the upload.
        WorkManager.getInstance(context)
            .enqueueUniqueWork(jobName(record, reportId), ExistingWorkPolicy.KEEP, request)
            .await()
    }

    override suspend fun cancel(record: PhotoRecord, reportId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(jobName(record, reportId)).await()
    }

    private fun jobName(record: PhotoRecord, reportId: String) = "photo-${record.collection}-$reportId"

    private companion object {
        const val FIRST_RETRY_S = 15L
    }
}

/**
 * Uploads one report's photo and stores the link in the report.
 *
 * Every step can be repeated safely: the service keeps one photo per report, and the
 * security rules let the owner set the link only once. The phone's copy is deleted
 * only after the server has the link.
 */
class PhotoUploadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private enum class Step { DONE, TRY_LATER, GIVE_UP }

    override suspend fun doWork(): Result {
        val record = PhotoRecord.entries.firstOrNull { it.name == inputData.getString(RECORD) }
        val reportId = inputData.getString(REPORT_ID)
        val uid = inputData.getString(UID)
        val photo = inputData.getString(PHOTO)
        if (record == null || reportId == null || uid == null || photo == null) return Result.failure()

        val step = try {
            upload(record, reportId, uid, photo)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            Step.TRY_LATER
        }
        return when {
            step == Step.DONE -> {
                AppPhotoStore(applicationContext).discard(photo)
                Result.success()
            }
            step == Step.TRY_LATER && runAttemptCount < MAX_RETRIES -> Result.retry()
            else -> Result.failure()
        }
    }

    private suspend fun upload(record: PhotoRecord, reportId: String, uid: String, photo: String): Step {
        val session = FirebaseSession(applicationContext)
        val db = session.firestore ?: return Step.GIVE_UP
        val user = session.auth?.currentUser
        // Signed out, or someone else is signed in: only the reporter may add the photo.
        if (user == null || session.writerUid != uid) return Step.TRY_LATER

        // After a restart this also sends a report that is still waiting on the phone.
        withTimeoutOrNull(SERVER_WAIT_MS) { db.waitForPendingWrites().await() }
        val document = db.collection(record.collection).document(reportId)
        val report = document.get(Source.SERVER).await()
        if (!report.exists() || report.metadata.hasPendingWrites()) return Step.TRY_LATER
        if (report.getString(record.ownerField) != uid) return Step.GIVE_UP
        if (report.getString(record.linkField) != null) return Step.DONE

        val jpeg = readJpeg(photo) ?: return Step.GIVE_UP
        val token = user.getIdToken(false).await().token ?: return Step.TRY_LATER
        return when (val reply = DrivePhotoUploader(BuildConfig.PHOTO_UPLOAD_URL).send(record, reportId, token, jpeg)) {
            is UploadReply.Saved -> {
                val stored = withTimeoutOrNull(SERVER_WAIT_MS) {
                    document.update(record.linkField, reply.link).await()
                    true
                }
                if (stored == true) Step.DONE else Step.TRY_LATER
            }
            UploadReply.TryLater -> Step.TRY_LATER
            UploadReply.Refused -> Step.GIVE_UP
        }
    }

    /** A smaller JPEG. Re-encoding also drops hidden data such as the camera's GPS position. */
    private suspend fun readJpeg(photo: String): ByteArray? = withContext(Dispatchers.IO) {
        val image = decodePreview(applicationContext, photo.toUri(), MAX_EDGE_PX) ?: return@withContext null
        ByteArrayOutputStream().use { out ->
            if (image.asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) out.toByteArray() else null
        }
    }

    companion object {
        internal const val RECORD = "record"
        internal const val REPORT_ID = "reportId"
        internal const val UID = "uid"
        internal const val PHOTO = "photo"
        private const val MAX_RETRIES = 12
        private const val SERVER_WAIT_MS = 30_000L
        private const val MAX_EDGE_PX = 1_600
        private const val JPEG_QUALITY = 80
    }
}
