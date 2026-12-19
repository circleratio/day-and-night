package io.github.circleratio.daynight.view3d

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI

class CameraTest {
    @Test
    fun dragTurnsAndTiltsWithinLimits() {
        val start = initialCamera(ViewMode.GLOBE)
        val moved = start.dragged(100f, 0f)
        assertEquals(start.yaw - 0.8, moved.yaw, 1e-9)
        assertEquals(PI / 2, start.dragged(0f, 10000f).pitch, 1e-9)
        assertEquals(-PI / 2, start.dragged(0f, -10000f).pitch, 1e-9)
    }

    @Test
    fun zoomStaysInRange() {
        val start = initialCamera(ViewMode.ORBIT)
        assertEquals(2.0, start.zoomed(2f).zoom, 1e-9)
        assertEquals(4.0, start.zoomed(100f).zoom, 1e-9)
        assertEquals(0.6, start.zoomed(0.01f).zoom, 1e-9)
    }
}
