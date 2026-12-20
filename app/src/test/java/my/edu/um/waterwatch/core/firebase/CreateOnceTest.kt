package my.edu.um.waterwatch.core.firebase

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a refused create counts as "already saved" (NFR2). See [createOnce]. */
class CreateOnceTest {
    @Test
    fun documentStoredByThisUser_isAlreadySaved() {
        assertTrue(isAlreadySavedBy(exists = true, storedOwner = "uid-1", ownerUid = "uid-1"))
    }

    @Test
    fun noDocumentOnTheServer_isARealRefusal() {
        assertFalse(isAlreadySavedBy(exists = false, storedOwner = null, ownerUid = "uid-1"))
    }

    @Test
    fun documentOwnedBySomeoneElse_isARealRefusal() {
        assertFalse(isAlreadySavedBy(exists = true, storedOwner = "uid-2", ownerUid = "uid-1"))
    }

    @Test
    fun documentWithoutAnOwner_isARealRefusal() {
        assertFalse(isAlreadySavedBy(exists = true, storedOwner = null, ownerUid = "uid-1"))
    }
}
