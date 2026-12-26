package my.edu.um.waterwatch.core.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The contract with tools/drive-photos/Code.gs. */
class DrivePhotoReplyTest {
    @Test
    fun aSavedPhoto_givesItsLink() {
        val link = "https://drive.google.com/thumbnail?id=abc_123&sz=w1600#" + "0a".repeat(32)
        assertEquals(UploadReply.Saved(link), parseReply("OK $link\n"))
    }

    @Test
    fun aLinkToAnywhereElse_isNeverStored() {
        assertEquals(UploadReply.TryLater, parseReply("OK https://example.com/photo.jpg"))
        assertEquals(UploadReply.TryLater, parseReply("OK http://drive.google.com/x"))
        assertEquals(UploadReply.TryLater, parseReply("OK "))
    }

    @Test
    fun aLinkWithoutASignature_isTriedAgain() {
        // An older version of the script. The rules would refuse its link.
        assertEquals(UploadReply.TryLater, parseReply("OK https://drive.google.com/thumbnail?id=abc_123&sz=w1600"))
    }

    @Test
    fun aRefusal_isFinal() {
        assertEquals(UploadReply.Refused, parseReply("NO not yours"))
    }

    @Test
    fun waitingAndGoogleErrorPages_areTriedAgain() {
        assertEquals(UploadReply.TryLater, parseReply("WAIT report 404"))
        assertEquals(UploadReply.TryLater, parseReply("<!DOCTYPE html><html>Service unavailable</html>"))
        assertEquals(UploadReply.TryLater, parseReply(""))
    }

    @Test
    fun onlyGooglesReplyAddress_isFollowed() {
        assertTrue(isGoogleReply("https://script.googleusercontent.com/macros/echo?user_content_key=x"))
        assertFalse(isGoogleReply("http://script.googleusercontent.com/macros/echo"))
        assertFalse(isGoogleReply("https://script.googleusercontent.com.example.com/echo"))
        assertFalse(isGoogleReply("https://accounts.google.com/ServiceLogin"))
        assertFalse(isGoogleReply("not a link"))
    }

    @Test
    fun theRequest_namesTheReportAndCarriesThePhoto() {
        assertEquals(
            """{"collection":"sightings","id":"id-1","token":"a.b.c","photo":"/9j/"}""",
            uploadBody(PhotoRecord.SIGHTING, "id-1", "a.b.c", "/9j/"),
        )
    }
}
