package my.edu.um.waterwatch.core.photos

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** discard() may only ever delete the app's own photo copies. */
class PhotoFolderGuardTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun aCopyInThePhotosFolder_mayBeDeleted() {
        val photos = temp.newFolder("photos")

        assertTrue(isInside(photos, File(photos, "a.jpg")))
    }

    @Test
    fun aFileOutsideThePhotosFolder_isNeverDeleted() {
        val photos = temp.newFolder("photos")

        assertFalse(isInside(photos, File(temp.root, "notes.txt")))
        assertFalse(isInside(photos, File(File(photos, "nested"), "a.jpg")))
    }

    @Test
    fun aPathThatClimbsOutOfThePhotosFolder_isNeverDeleted() {
        val photos = temp.newFolder("photos")

        assertFalse(isInside(photos, File(photos, "../secret.txt")))
    }
}
