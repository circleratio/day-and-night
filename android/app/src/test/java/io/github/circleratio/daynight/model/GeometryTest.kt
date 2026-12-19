package io.github.circleratio.daynight.model

import io.github.circleratio.daynight.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class GeometryTest {
    private fun assertVector(actual: Vec3, expected: Vec3, tolerance: Double = 1e-7) {
        val ok = abs(actual.x - expected.x) < tolerance &&
            abs(actual.y - expected.y) < tolerance && abs(actual.z - expected.z) < tolerance
        assertTrue("$actual != $expected", ok)
    }

    @Test
    fun placePositionMatchesDesktop() {
        val cases = Fixtures.json.getJSONArray("place")
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val tilt = c.getDouble("tilt")
            val rotation = rotationForHourAngle(
                c.getDouble("lon"), tilt, solarLongitude(c.getInt("day")), c.getDouble("hourAngle"),
            )
            val p = c.getJSONArray("point")
            assertVector(
                earthToSpace(tilt, rotation)(earthPoint(c.getDouble("lat"), c.getDouble("lon"))),
                Vec3(p.getDouble(0), p.getDouble(1), p.getDouble(2)),
            )
        }
    }

    @Test
    fun latitudeArcsMeetOnTheBoundary() {
        val longitude = solarLongitude(171)
        val sun = sunDirection(longitude)
        val (day, night) = latitudeArcs(35.68, 45.0, longitude)
        for (end in listOf(day.first(), day.last(), night.first(), night.last())) {
            assertTrue(abs(end dot sun) < 1e-9)
        }
        assertTrue(day.subList(1, day.size - 1).all { (it dot sun) > 0 })
        assertTrue(night.subList(1, night.size - 1).all { (it dot sun) < 0 })
    }

    @Test
    fun polarDayAndNightHaveASingleArc() {
        assertEquals(0, latitudeArcs(35.68, 60.0, solarLongitude(171)).night.size)
        assertEquals(0, latitudeArcs(35.68, 60.0, solarLongitude(354)).day.size)
    }

    @Test
    fun projectionAxes() {
        val front = projection(Camera(yaw = 0.0, pitch = 0.0))
        assertVector(front(Vec3(1.0, 0.0, 0.0)), Vec3(0.0, 0.0, 1.0)) // Toward the viewer
        assertVector(front(Vec3(0.0, 1.0, 0.0)), Vec3(1.0, 0.0, 0.0)) // Right
        assertVector(front(Vec3(0.0, 0.0, 1.0)), Vec3(0.0, 1.0, 0.0)) // Up
        assertVector(projection(Camera(yaw = 1.0, pitch = PI / 2))(Vec3(0.0, 0.0, 1.0)), Vec3(0.0, 0.0, 1.0))
    }
}
