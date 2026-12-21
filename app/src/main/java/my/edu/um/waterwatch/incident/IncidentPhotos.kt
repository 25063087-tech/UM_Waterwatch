package my.edu.um.waterwatch.incident

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.model.firestore.FirestoreCollections
import my.edu.um.waterwatch.core.model.firestore.IncidentFields
import my.edu.um.waterwatch.observe.ui.decodePreview
import java.io.File
import java.util.UUID
import javax.inject.Inject

private const val ACCOUNT = "account"
private const val REPORT = "report"
internal fun photoJob(id: String) = "incident-photo-$id"
private fun Context.stagedPhoto(id: String) = File(noBackupFilesDir, "incident-${UUID.fromString(id)}.jpg")
internal fun photoRef(uid: String, id: String) =
    FirebaseStorage.getInstance().reference.child("incidents/$uid/$id.jpg")

internal class IncidentPhotos @Inject constructor(@ApplicationContext private val context: Context) {
    /** Re-encode a bounded JPEG without EXIF. Picker permissions need not survive a restart. */
    suspend fun prepare(id: String, uri: String): File = withContext(Dispatchers.IO) {
        val bitmap = checkNotNull(decodePreview(context, uri.toUri())).asAndroidBitmap()
        val file = context.stagedPhoto(id)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
        file
    }

    suspend fun enqueue(uid: String, id: String): Boolean = try {
        val request = OneTimeWorkRequestBuilder<IncidentPhotoWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(ACCOUNT to uid, REPORT to id))
            .build()
        val operation = WorkManager.getInstance(context).enqueueUniqueWork(photoJob(id), ExistingWorkPolicy.KEEP, request)
        // Await only WorkManager's local enqueue, never the network transfer.
        withContext(Dispatchers.IO) { operation.result.get() }
        true
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        context.stagedPhoto(id).delete()
        false
    }
}

class IncidentPhotoWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = inputData.getString(ACCOUNT) ?: return Result.failure()
        val id = inputData.getString(REPORT) ?: return Result.failure()
        val file = applicationContext.stagedPhoto(id)
        if (!file.exists()) return Result.failure()
        val session = FirebaseSession(applicationContext)
        return try {
            check(session.writerUid == uid)
            val doc = checkNotNull(session.firestore).collection(FirestoreCollections.INCIDENTS).document(id)
            val report = doc.get(Source.SERVER).await()
            check(report.getString(IncidentFields.REPORTER_UID) == uid && !report.metadata.hasPendingWrites())
            if (report.getString(IncidentFields.PHOTO_URL) == null) {
                check(session.writerUid == uid)
                val ref = photoRef(uid, id)
                val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
                ref.putFile(file.toUri(), metadata).await()
                check(session.writerUid == uid)
                // Keep a bucket reference, never a shareable download token.
                doc.update(IncidentFields.PHOTO_URL, ref.toString()).await()
            }
            file.delete()
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            if (runAttemptCount < 5) return Result.retry()
            file.delete()
            Result.failure()
        }
    }
}
