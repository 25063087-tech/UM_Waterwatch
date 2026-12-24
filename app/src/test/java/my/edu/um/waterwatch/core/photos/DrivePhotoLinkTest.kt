package my.edu.um.waterwatch.core.photos

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrivePhotoLinkTest {
    private val thumbnail = "https://drive.google.com/thumbnail?id=abc_1-2&sz=w1600"

    @Test
    fun acceptsPhotoServiceThumbnail() {
        assertTrue(isDriveThumbnailLink(thumbnail))
    }

    @Test
    fun excludesLegacyLinksOutsideThePhotoServiceFormat() {
        assertFalse(isDriveThumbnailLink("https://example.com/photo.jpg"))
        assertFalse(isDriveThumbnailLink("https://drive.google.com/file/d/abc_1-2/view"))
        assertFalse(isDriveThumbnailLink(thumbnail + "0"))
    }
}
