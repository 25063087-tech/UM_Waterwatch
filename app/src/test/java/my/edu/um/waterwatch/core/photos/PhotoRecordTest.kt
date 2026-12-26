package my.edu.um.waterwatch.core.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The app, Code.gs and firestore.rules must agree on where each report's photo goes. */
class PhotoRecordTest {
    private val script = repositoryFile("tools/drive-photos/Code.gs")
    private val rules = repositoryFile("firestore.rules")

    @Test
    fun anIncidentPhoto_belongsToItsReporter() {
        assertEquals("incidents", PhotoRecord.INCIDENT.collection)
        assertEquals("reporterUid", PhotoRecord.INCIDENT.ownerField)
        assertEquals("photoUrl", PhotoRecord.INCIDENT.linkField)
    }

    @Test
    fun thePhotoService_acceptsTheSameReportsAndOwners() {
        val declaration = script.lines().single { it.startsWith("const OWNER_FIELDS") }
        val accepted = Regex("""(\w+): '(\w+)'""").findAll(declaration)
            .associate { it.groupValues[1] to it.groupValues[2] }
        assertEquals(PhotoRecord.entries.associate { it.collection to it.ownerField }, accepted)
    }

    @Test
    fun theSecurityRules_letEachOwnerAddThePhoto() {
        PhotoRecord.entries.forEach { record ->
            val block = rules.substringAfter("match /${record.collection}/{").substringBefore("allow delete")
            assertTrue(record.name, "isOwnerAddingPhoto('${record.ownerField}', '${record.collection}/' + " in block)
        }
    }

    /** Unit tests run in the app folder; both files live in the folder above it. */
    private fun repositoryFile(path: String): String =
        listOf(File(path), File("../$path")).first { it.isFile }.readText()
}
