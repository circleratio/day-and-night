// Coordinates of the day length charts (the numeric part of web/public/js/charts.js).
// Units are dp; the chart is CHART_HEIGHT high and as wide as its container.
package io.github.circleratio.daynight.chart

import io.github.circleratio.daynight.model.DAYS_PER_YEAR
import io.github.circleratio.daynight.model.dayLength
import io.github.circleratio.daynight.model.polarThreshold
import io.github.circleratio.daynight.model.solarLongitude
import io.github.circleratio.daynight.model.toDayIndex
import kotlin.math.roundToInt

const val CHART_HEIGHT = 220f

object Margin {
    const val LEFT = 30f
    const val RIGHT = 12f
    const val TOP = 10f
    const val BOTTOM = 26f
}

/** Tilts that can be compared in the annual chart, in display order. */
val COMPARE_TILTS = listOf(0, 10, 45, 60, 90)
val DEFAULT_COMPARE = listOf(0, 45)

val GRID_HOURS = listOf(0, 6, 12, 18, 24)
private val LONGITUDES = DoubleArray(DAYS_PER_YEAR) { solarLongitude(it) }

data class Point(val x: Float, val y: Float)

fun longitudeOf(day: Int): Double = LONGITUDES[day]

fun toY(hours: Double): Float =
    Margin.TOP + (1 - hours.toFloat() / 24) * (CHART_HEIGHT - Margin.TOP - Margin.BOTTOM)

fun toX(fraction: Float, width: Float): Float =
    Margin.LEFT + fraction * (width - Margin.LEFT - Margin.RIGHT)

/** Horizontal position of a day in the annual chart. */
fun annualX(day: Int, width: Float): Float = toX(day.toFloat() / (DAYS_PER_YEAR - 1), width)

/** Day nearest to a horizontal position in the annual chart. */
fun dayAt(x: Float, width: Float): Int {
    val fraction = (x - Margin.LEFT) / (width - Margin.LEFT - Margin.RIGHT)
    return (fraction.coerceIn(0f, 1f) * (DAYS_PER_YEAR - 1)).roundToInt()
}

/** Day length through the year at one tilt. */
fun annualCurve(latDeg: Double, tiltDeg: Double, width: Float): List<Point> =
    List(DAYS_PER_YEAR) { day ->
        Point(annualX(day, width), toY(dayLength(latDeg, tiltDeg, LONGITUDES[day]).hours))
    }

/** Ticks of the annual chart: (x, label). */
fun annualTicks(width: Float): List<Pair<Float, String>> =
    listOf(1, 3, 5, 7, 9, 11).map { month -> annualX(toDayIndex(month, 1), width) to "${month}月" }

fun tiltPoint(latDeg: Double, tiltDeg: Double, day: Int, width: Float): Point =
    Point(toX((tiltDeg / 90).toFloat(), width), toY(dayLength(latDeg, tiltDeg, LONGITUDES[day]).hours))

/** Day length against tilt; includes the tilt where polar day/night begins, so the corner is sharp. */
fun tiltCurve(latDeg: Double, day: Int, width: Float): List<Point> {
    val tilts = MutableList(181) { it / 2.0 }
    polarThreshold(latDeg, LONGITUDES[day])?.let { tilts.add(it) }
    tilts.sort()
    return tilts.map { tiltPoint(latDeg, it, day, width) }
}

fun tiltTicks(width: Float): List<Pair<Float, String>> =
    listOf(0, 15, 30, 45, 60, 75, 90).map { t -> toX(t / 90f, width) to "$t" }
