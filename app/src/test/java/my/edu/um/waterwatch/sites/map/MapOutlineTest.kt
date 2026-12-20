package my.edu.um.waterwatch.sites.map

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.WaterBody
import my.edu.um.waterwatch.core.model.WaterBodyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** FR4.1: which stored outlines the map can draw, and in what shape. */
class MapOutlineTest {
    private val a = Coordinates(3.1222, 101.6530)
    private val b = Coordinates(3.1226, 101.6548)
    private val c = Coordinates(3.1214, 101.6556)

    private fun lake(vararg points: Coordinates) = WaterBody("lake", "Lake", WaterBodyType.LAKE, points.toList())

    private fun stream(vararg points: Coordinates) = WaterBody("stream", "Stream", WaterBodyType.STREAM, points.toList())

    @Test
    fun lake_isClosedIntoARing() {
        val outline = lake(a, b, c).toMapOutlineOrNull()!!

        assertEquals(listOf(a, b, c, a), outline.points)
        assertEquals(WaterBodyType.LAKE, outline.type)
    }

    @Test
    fun lakeThatIsAlreadyClosed_isNotClosedTwice() {
        assertEquals(listOf(a, b, c, a), lake(a, b, c, a).toMapOutlineOrNull()!!.points)
    }

    @Test
    fun lakeWithFewerThanThreeDistinctPoints_isSkipped() {
        assertNull(lake().toMapOutlineOrNull())
        assertNull(lake(a, b).toMapOutlineOrNull())
        assertNull(lake(a, b, a).toMapOutlineOrNull())
    }

    @Test
    fun stream_isDrawnAsTheLineItWasTracedAs() {
        assertEquals(listOf(a, b, c), stream(a, b, c).toMapOutlineOrNull()!!.points)
    }

    @Test
    fun untracedOrSinglePointStream_isSkipped() {
        assertNull(stream().toMapOutlineOrNull())
        assertNull(stream(a).toMapOutlineOrNull())
        assertNull(stream(a, a).toMapOutlineOrNull())
    }
}
