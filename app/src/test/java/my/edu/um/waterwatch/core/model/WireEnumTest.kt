package my.edu.um.waterwatch.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WireEnumTest {
    private val allEnums: Map<String, List<WireEnum>> = mapOf(
        "UserRole" to UserRole.entries,
        "AppLanguage" to AppLanguage.entries,
        "WaterBodyType" to WaterBodyType.entries,
        "SiteCondition" to SiteCondition.entries,
        "ConditionReason" to ConditionReason.entries,
        "WaterColour" to WaterColour.entries,
        "WaterClarity" to WaterClarity.entries,
        "WaterSmell" to WaterSmell.entries,
        "LitterLevel" to LitterLevel.entries,
        "Species" to Species.entries,
        "IncidentType" to IncidentType.entries,
        "IncidentStatus" to IncidentStatus.entries,
        "IncidentAssignee" to IncidentAssignee.entries,
        "EventType" to EventType.entries,
    )

    @Test
    fun everyStoredValue_isLowercaseSnakeCase() {
        val pattern = Regex("^[a-z][a-z0-9_]*$")
        allEnums.forEach { (name, entries) ->
            entries.forEach { entry ->
                assertTrue("$name.${entry.wire} is not lowercase snake_case", pattern.matches(entry.wire))
            }
        }
    }

    @Test
    fun storedValues_areUniqueWithinEachEnum() {
        allEnums.forEach { (name, entries) ->
            val wires = entries.map { it.wire }
            assertEquals("$name has duplicate stored values", wires.size, wires.toSet().size)
        }
    }

    /** Values written in proposal section 6.6 and the work division. Changing one breaks stored data. */
    @Test
    fun valuesFromTheProposal_areStoredExactly() {
        assertEquals(listOf("member", "steward", "admin"), UserRole.entries.map { it.wire })
        assertEquals(listOf("lake", "stream"), WaterBodyType.entries.map { it.wire })
        assertEquals(listOf("none", "some", "alot"), LitterLevel.entries.map { it.wire })
        assertEquals(
            listOf("new", "assigned", "in_progress", "resolved"),
            IncidentStatus.entries.map { it.wire },
        )
        assertEquals(listOf("water_warriors", "jpphb"), IncidentAssignee.entries.map { it.wire })
        assertEquals(
            listOf("good", "watch", "concern", "no_data"),
            SiteCondition.entries.map { it.wire },
        )
        assertEquals(
            listOf("bird", "monitor_lizard", "turtle", "fish", "other"),
            Species.entries.map { it.wire },
        )
        assertEquals(
            listOf(
                "discharge",
                "oil_chemical_film",
                "litter_buildup",
                "blocked_trash_trap",
                "dead_fish",
                "animal_release",
                "other",
            ),
            IncidentType.entries.map { it.wire },
        )
    }

    @Test
    fun wireValueOf_findsTheConstant() {
        assertEquals(LitterLevel.A_LOT, wireValueOf<LitterLevel>("alot"))
        assertEquals(IncidentStatus.IN_PROGRESS, wireValueOf<IncidentStatus>("in_progress"))
        assertEquals(AppLanguage.MALAY, wireValueOf<AppLanguage>("ms"))
    }

    @Test
    fun wireValueOf_returnsNullForUnknownOrWrongCase() {
        assertNull(wireValueOf<LitterLevel>("A_LOT"))
        assertNull(wireValueOf<IncidentStatus>("closed"))
    }

    @Test
    fun conditionInputs_markTheAnswersThatCountTowardWatch() {
        assertEquals(
            setOf(WaterColour.GREY_BLACK, WaterColour.OTHER),
            WaterColour.entries.filter { it.unusual }.toSet(),
        )
        assertEquals(setOf(WaterSmell.BAD), WaterSmell.entries.filter { it.bad }.toSet())
    }
}
