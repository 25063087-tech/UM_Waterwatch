package my.edu.um.waterwatch.core.photos

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** NFR2: a report is never lost or held up because of its photo. */
class PhotoUploadQueueTest {
    private val log = mutableListOf<String>()
    private var queueWorks = true

    private val queue = object : PhotoUploadQueue {
        override suspend fun add(record: PhotoRecord, reportId: String, uid: String, keptUri: String) {
            log += "add ${record.collection}/$reportId $uid $keptUri"
            check(queueWorks) { "WorkManager is unavailable" }
        }

        override suspend fun cancel(record: PhotoRecord, reportId: String) {
            log += "cancel ${record.collection}/$reportId"
            check(queueWorks) { "WorkManager is unavailable" }
        }
    }

    private suspend fun submit(photo: String?, save: suspend () -> String) =
        queue.uploadingPhoto(PhotoRecord.OBSERVATION, "obs-1", "user-1", photo) {
            log += "save"
            save()
        }

    @Test
    fun aPhotoIsQueuedBeforeTheReportIsSaved() = runTest {
        assertEquals("saved", submit(PHOTO) { "saved" })
        assertEquals(listOf("add observations/obs-1 user-1 $PHOTO", "save"), log)
    }

    @Test
    fun aReportWithoutAPhoto_queuesNothing() = runTest {
        assertEquals("saved", submit(photo = null) { "saved" })
        assertEquals(listOf("save"), log)
    }

    @Test
    fun aFailedSave_dropsTheUpload_andStillReportsTheFailure() {
        val refused = IllegalStateException("refused")
        val thrown = assertThrows(IllegalStateException::class.java) {
            runBlocking { submit(PHOTO) { throw refused } }
        }
        assertEquals("refused", thrown.message)
        assertEquals("cancel observations/obs-1", log.last())
    }

    @Test
    fun closingTheScreenWhileSaving_keepsTheUpload() {
        assertThrows(CancellationException::class.java) {
            runBlocking { submit(PHOTO) { throw CancellationException("screen closed") } }
        }
        assertTrue(log.none { it.startsWith("cancel") })
    }

    @Test
    fun aPhotoThatCannotBeQueued_neverStopsTheReport() = runTest {
        queueWorks = false
        assertEquals("saved", submit(PHOTO) { "saved" })
    }

    private companion object {
        const val PHOTO = "file:///app/files/photos/1.jpg"
    }
}
