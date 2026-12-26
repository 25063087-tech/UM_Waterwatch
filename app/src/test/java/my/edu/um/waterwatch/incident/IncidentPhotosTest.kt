package my.edu.um.waterwatch.incident

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.IncidentType
import my.edu.um.waterwatch.core.photos.FakePhotoStore
import my.edu.um.waterwatch.core.photos.PhotoRecord
import my.edu.um.waterwatch.core.photos.PhotoStore
import my.edu.um.waterwatch.core.photos.PhotoUploadQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class IncidentPhotosTest {
    private val report = IncidentForm(
        id = "report-1", type = IncidentType.LITTER_BUILDUP,
        position = Coordinates(3.12, 101.64), description = "Litter near drain",
    ).report("owner", Instant.EPOCH)
    private val picker = "content://picker/1.jpg"
    private val kept = FakePhotoStore.keptLinkFor(picker)
    private val store = FakePhotoStore()
    private val log = mutableListOf<String>()
    private var queueAvailable = true

    private val queue = object : PhotoUploadQueue {
        override suspend fun add(record: PhotoRecord, reportId: String, uid: String, keptUri: String) {
            assertEquals(PhotoRecord.INCIDENT, record)
            log += "add $reportId $uid $keptUri"
            check(queueAvailable)
        }

        override suspend fun cancel(record: PhotoRecord, reportId: String) {
            assertEquals(PhotoRecord.INCIDENT, record)
            log += "cancel $reportId"
        }
    }
    private val photos = IncidentPhotos(store, queue)

    @Test
    fun losingAccessToThePickerStillTracksOfflineConfirmation() = runTest {
        val revoked = object : PhotoStore by store {
            override suspend fun keep(pickedUri: String): String? = throw SecurityException("revoked")
        }
        val result = IncidentPhotos(revoked, queue).save(report, picker) { Receipt.QUEUED }
        assertEquals(Receipt.QUEUED_WITHOUT_PHOTO, result)
        assertTrue(result.pending)
        assertTrue(log.isEmpty())
    }

    @Test
    fun offlineSubmissionQueuesAPrivateCopyWithTheReportOwner() = runTest {
        val result = photos.save(report, picker) {
            log += "write"
            Receipt.QUEUED
        }
        assertEquals(Receipt.QUEUED, result)
        assertEquals(listOf("add report-1 owner $kept", "write"), log)
        assertTrue(store.discarded.isEmpty())
    }

    @Test
    fun missingOrUnreadablePhotoDoesNotBlockTheReport() = runTest {
        store.unreadable += picker
        val writes = mutableListOf<String>()
        assertEquals(Receipt.CONFIRMED, photos.save(report, null) { writes += "no photo"; Receipt.CONFIRMED })
        assertEquals(Receipt.QUEUED_WITHOUT_PHOTO, photos.save(report, picker) { writes += "unreadable"; Receipt.QUEUED })
        assertEquals(listOf("no photo", "unreadable"), writes)
        assertTrue(log.isEmpty())
    }

    @Test
    fun failedQueueDiscardsOnlyTheCopyAndSavesTheReport() = runTest {
        queueAvailable = false
        val result = photos.save(report, picker) {
            log += "write"
            Receipt.CONFIRMED
        }
        assertEquals(Receipt.CONFIRMED_WITHOUT_PHOTO, result)
        assertEquals("write", log.last())
        assertEquals(listOf(kept), store.discarded)
    }

    @Test
    fun failedCleanupDoesNotBlockAnOfflineReport() = runTest {
        queueAvailable = false
        val brokenStore = object : PhotoStore by store {
            override suspend fun discard(keptUri: String) = error("Cannot remove copy")
        }
        val result = IncidentPhotos(brokenStore, queue).save(report, picker) { Receipt.QUEUED }
        assertEquals(Receipt.QUEUED_WITHOUT_PHOTO, result)
    }

    @Test
    fun rejectedReportCancelsTheUploadAndDiscardsTheCopy() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { photos.save(report, picker) { error("write refused") } }
        }
        assertEquals("cancel report-1", log.last())
        assertEquals(listOf(kept), store.discarded)
    }

    @Test
    fun closingTheScreenLeavesThePendingUploadIntact() {
        assertThrows(CancellationException::class.java) {
            runBlocking { photos.save(report, picker) { throw CancellationException("closed") } }
        }
        assertEquals(listOf("add report-1 owner $kept"), log)
        assertTrue(store.discarded.isEmpty())
    }

    @Test
    fun acceptsOnlyDriveThumbnailsForSignedInUsersAndLocalPickerImagesForDemo() {
        val drive = "https://drive.google.com/thumbnail?id=abc_12-3&sz=w1600"
        val signed = drive + "#" + "0a".repeat(32)
        assertEquals(drive, report.copy(photoUrl = drive).displayPhotoUrl("owner"))
        assertEquals(signed, report.copy(photoUrl = signed).displayPhotoUrl("owner"))
        for (url in listOf(picker, kept, drive.replace(".com/", ".com.example.org/"), "$drive#extra")) {
            assertNull(report.copy(photoUrl = url, demo = true).displayPhotoUrl("owner"))
        }
        assertNull(report.copy(photoUrl = picker).displayPhotoUrl(null))
        assertEquals(picker, report.copy(photoUrl = picker, demo = true).displayPhotoUrl(null))
    }
}
