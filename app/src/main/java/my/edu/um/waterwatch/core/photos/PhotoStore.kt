package my.edu.um.waterwatch.core.photos

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps photos the user attached to a report (FR2.1, FR2.2, NFR2).
 *
 * The photo picker returns a temporary link that stops working when the app is
 * closed. A report saved offline is uploaded later, possibly after a restart, so the
 * photo must be copied into the app's own storage the moment it is picked.
 */
interface PhotoStore {
    /**
     * Copies the photo at [pickedUri] into app storage and returns a link to the copy,
     * or null when it cannot be read (for example the file was deleted).
     */
    suspend fun keep(pickedUri: String): String?

    /** Deletes a copy made by [keep]. Any other link is left alone. */
    suspend fun discard(keptUri: String)
}

/** [PhotoStore] in the app's private files folder, `files/photos/`. */
@Singleton
class AppPhotoStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PhotoStore {
    private val folder: File get() = File(context.filesDir, FOLDER).apply { mkdirs() }

    override suspend fun keep(pickedUri: String): String? = withContext(Dispatchers.IO) {
        val source = pickedUri.toUri()
        val target = File(folder, "${UUID.randomUUID()}.${extensionOf(source)}")
        try {
            val input = context.contentResolver.openInputStream(source) ?: return@withContext null
            input.use { stream -> target.outputStream().use { stream.copyTo(it) } }
            Uri.fromFile(target).toString()
        } catch (error: CancellationException) {
            target.delete()
            throw error
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    override suspend fun discard(keptUri: String) = withContext(Dispatchers.IO) {
        val file = keptUri.toUri().takeIf { it.scheme == "file" }?.path?.let(::File) ?: return@withContext
        if (isInside(folder, file)) file.delete()
    }

    private fun extensionOf(source: Uri): String =
        context.contentResolver.getType(source)
            ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?: DEFAULT_EXTENSION

    private companion object {
        const val FOLDER = "photos"
        const val DEFAULT_EXTENSION = "jpg"
    }
}

/** True when [file] is directly inside [folder]. Guards [PhotoStore.discard] against deleting anything else. */
internal fun isInside(folder: File, file: File): Boolean =
    file.canonicalFile.parentFile == folder.canonicalFile
