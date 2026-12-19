package io.github.circleratio.daynight.chart

import io.github.circleratio.daynight.model.DAYS_PER_YEAR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartDataTest {
    @Test
    fun dayAtIsTheInverseOfAnnualX() {
        for (width in listOf(300f, 342f, 640f)) {
            for (day in 0 until DAYS_PER_YEAR) assertEquals(day, dayAt(annualX(day, width), width))
            assertEquals(0, dayAt(-50f, width))
            assertEquals(DAYS_PER_YEAR - 1, dayAt(width + 50, width))
        }
    }

    @Test
    fun axesSpanTheChart() {
        assertEquals(Margin.TOP, toY(24.0), 1e-4f)
        assertEquals(CHART_HEIGHT - Margin.BOTTOM, toY(0.0), 1e-4f)
        assertEquals(Margin.LEFT, toX(0f, 300f), 1e-4f)
        assertEquals(300f - Margin.RIGHT, toX(1f, 300f), 1e-4f)
        assertEquals(listOf("1月", "3月", "5月", "7月", "9月", "11月"), annualTicks(300f).map { it.second })
    }

    @Test
    fun tiltCurveIncludesThePolarThreshold() {
        // Tokyo at the June solstice: polar day starts at about 54.32 degrees
        val curve = tiltCurve(35.68, 171, 300f)
        assertEquals(182, curve.size)
        assertTrue(curve.zipWithNext().all { (a, b) -> a.x <= b.x })
        assertEquals(toY(24.0), curve.last().y, 1e-4f)
    }

    @Test
    fun compareStylesCoverEveryTilt() {
        assertEquals(COMPARE_TILTS, COMPARE_STYLES.keys.toList())
        assertTrue(COMPARE_TILTS.containsAll(DEFAULT_COMPARE))
    }
}
