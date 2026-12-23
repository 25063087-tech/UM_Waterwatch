package my.edu.um.waterwatch.core.photos

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** What the photo service answered. */
internal sealed interface UploadReply {
    data class Saved(val link: String) : UploadReply

    /** Not possible right now, for example the report has not reached the server yet. */
    data object TryLater : UploadReply

    /** Will never work, for example the report belongs to someone else. */
    data object Refused : UploadReply
}

/**
 * Sends a photo to the team's Google Drive photo service (tools/drive-photos).
 *
 * The service checks [send]'s ID token and the report before it saves anything, and
 * saves at most one photo per report, so sending the same photo twice is safe.
 */
internal class DrivePhotoUploader(private val serviceUrl: String) {
    suspend fun send(record: PhotoRecord, reportId: String, idToken: String, jpeg: ByteArray): UploadReply =
        withContext(Dispatchers.IO) {
            val photo = Base64.encodeToString(jpeg, Base64.NO_WRAP)
            val body = uploadBody(record, reportId, idToken, photo).toByteArray()
            // Apps Script runs the request, then answers with a redirect to the reply text.
            // The reply must be fetched with a plain GET, so the redirect is followed by hand.
            val replyUrl = open(serviceUrl).run {
                try {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setFixedLengthStreamingMode(body.size)
                    outputStream.use { it.write(body) }
                    if (responseCode in REDIRECTS) getHeaderField("Location") else null
                } finally {
                    disconnect()
                }
            }
            if (replyUrl == null || !isGoogleReply(replyUrl)) return@withContext UploadReply.TryLater
            open(replyUrl).run {
                try {
                    if (responseCode != HttpURLConnection.HTTP_OK) return@run UploadReply.TryLater
                    parseReply(inputStream.bufferedReader().use { it.readText() })
                } finally {
                    disconnect()
                }
            }
        }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
    }

    private companion object {
        const val TIMEOUT_MS = 60_000
        val REDIRECTS = setOf(HttpURLConnection.HTTP_MOVED_TEMP, HttpURLConnection.HTTP_SEE_OTHER)
    }
}

/** Every value is a fixed name, a UUID, a token or Base64, so none needs JSON escaping. */
internal fun uploadBody(record: PhotoRecord, reportId: String, idToken: String, base64Photo: String): String =
    """{"collection":"${record.collection}","id":"$reportId","token":"$idToken","photo":"$base64Photo"}"""

/** The service only ever redirects to Google. Anything else is not our reply. */
internal fun isGoogleReply(url: String): Boolean {
    val address = runCatching { URL(url) }.getOrNull() ?: return false
    return address.protocol == "https" && address.host == "script.googleusercontent.com"
}

/** Reads "OK link", "WAIT reason" or "NO reason". A Google error page counts as "try later". */
internal fun parseReply(text: String): UploadReply {
    val line = text.trim()
    val link = line.removePrefix("OK ")
    return when {
        line.startsWith("OK ") && link.startsWith(DRIVE_LINK) && link.none(Char::isWhitespace) -> UploadReply.Saved(link)
        line.startsWith("NO ") -> UploadReply.Refused
        else -> UploadReply.TryLater
    }
}

private const val DRIVE_LINK = "https://drive.google.com/"
