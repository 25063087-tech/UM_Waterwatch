package my.edu.um.waterwatch.core.photos

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrivePhotoLinkTest {
    private val thumbnail = "https://drive.google.com/thumbnail?id=abc_1-2&sz=w1600"
    private val signature = "#" + "0a".repeat(32)

    @Test
    fun acceptsPhotoServiceThumbnail() {
        assertTrue(isDriveThumbnailLink(thumbnail + signature))
    }

    @Test
    fun stillShowsLinksSavedBeforeSignatures() {
        assertTrue(isDriveThumbnailLink(thumbnail))
        assertFalse(isSignedPhotoLink(thumbnail))
    }

    @Test
    fun aSignatureIs64HexDigits() {
        assertTrue(isSignedPhotoLink(thumbnail + signature))
        for (bad in listOf("#", "#extra", signature.dropLast(1), signature + "0", signature.uppercase())) {
            assertFalse(isSignedPhotoLink(thumbnail + bad))
            assertFalse(isDriveThumbnailLink(thumbnail + bad))
        }
    }

    @Test
    fun excludesLegacyLinksOutsideThePhotoServiceFormat() {
        assertFalse(isDriveThumbnailLink("https://example.com/photo.jpg"))
        assertFalse(isDriveThumbnailLink("https://drive.google.com/file/d/abc_1-2/view"))
        assertFalse(isDriveThumbnailLink(thumbnail + "0"))
    }
}
