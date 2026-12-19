// Calendar, solar position, day length and input validation.
// Mirrors web/public/js/model.js; angles are in radians unless the name ends in Deg.
package io.github.circleratio.daynight.model

import java.text.Normalizer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

val DAYS_IN_MONTH = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
const val DAYS_PER_YEAR = 365
const val REAL_TILT_DEG = 23.44
const val MINUTES_PER_DAY = 24 * 60

/** Dates closest to each solar longitude in this model (see doc/spec.md). */
val SEASON_DATES: Map<String, Pair<Int, Int>> = linkedMapOf(
    "春分" to (3 to 20),
    "夏至" to (6 to 21),
    "秋分" to (9 to 22),
    "冬至" to (12 to 21),
)

fun radians(degrees: Double): Double = degrees * PI / 180
fun degrees(radians: Double): Double = radians * 180 / PI
fun modulo(value: Double, size: Double): Double = ((value % size) + size) % size

/** Convert a date to a day index (Jan 1 = 0, Dec 31 = 364). */
fun toDayIndex(month: Int, day: Int): Int {
    require(month in 1..12 && day >= 1 && day <= DAYS_IN_MONTH[month - 1]) {
        "invalid date: $month/$day"
    }
    return DAYS_IN_MONTH.take(month - 1).sum() + day - 1
}

/** Convert a day index back to (month, day). */
fun fromDayIndex(index: Int): Pair<Int, Int> {
    require(index in 0 until DAYS_PER_YEAR) { "invalid day index: $index" }
    var month = 0
    var rest = index
    while (rest >= DAYS_IN_MONTH[month]) rest -= DAYS_IN_MONTH[month++]
    return (month + 1) to (rest + 1)
}

private const val ECCENTRICITY = 0.0167
private val PERIHELION = radians(283.0) // Solar longitude at perihelion
private val EQUINOX_INDEX = toDayIndex(3, 20)
private const val TOLERANCE = 1e-12

private val MEAN_ANOMALY_AT_EQUINOX: Double = run {
    val e = ECCENTRICITY
    val eccentric = 2 * atan2(
        sqrt(1 - e) * sin(-PERIHELION / 2), sqrt(1 + e) * cos(-PERIHELION / 2),
    )
    eccentric - e * sin(eccentric)
}

/** Ecliptic longitude of the sun in [0, 2*PI); the day may be fractional. */
fun solarLongitude(day: Double): Double {
    val days = modulo(day - EQUINOX_INDEX, DAYS_PER_YEAR.toDouble())
    if (days == 0.0) return 0.0 // Avoid a rounding error wrapping around to 2*PI
    val e = ECCENTRICITY
    val mean = MEAN_ANOMALY_AT_EQUINOX + 2 * PI * days / DAYS_PER_YEAR
    // Fixed-point iteration converges quickly because e is small
    var eccentric = mean
    repeat(20) { eccentric = mean + e * sin(eccentric) }
    val trueAnomaly = 2 * atan2(
        sqrt(1 + e) * sin(eccentric / 2), sqrt(1 - e) * cos(eccentric / 2),
    )
    return modulo(trueAnomaly + PERIHELION, 2 * PI)
}

fun solarLongitude(day: Int): Double = solarLongitude(day.toDouble())

enum class Kind { NORMAL, POLAR_DAY, POLAR_NIGHT }

data class DayLength(
    val hours: Double,
    val kind: Kind,
    val dayMinutes: Int,
    val nightMinutes: Int,
    val sunsetHourAngle: Double,
)

private fun dayLengthOf(hours: Double, kind: Kind = Kind.NORMAL): DayLength {
    // Night is derived from the rounded day so that both always add up to 24 hours
    val dayMinutes = floor(hours * 60 + 0.5).toInt()
    return DayLength(hours, kind, dayMinutes, MINUTES_PER_DAY - dayMinutes, hours * PI / 24)
}

/** Time the center of the sun spends above the horizon in one day. */
fun dayLength(latDeg: Double, tiltDeg: Double, longitude: Double): DayLength {
    require(latDeg in -90.0..90.0) { "latitude out of range: $latDeg" }
    require(tiltDeg in 0.0..90.0) { "tilt out of range: $tiltDeg" }
    val lat = radians(latDeg)
    val declination = asin(sin(radians(tiltDeg)) * sin(longitude))
    // sin(solar altitude) = a + b * cos(hour angle)
    val a = sin(lat) * sin(declination)
    val b = cos(lat) * cos(declination)
    // The sun stays on the horizon all day
    if (abs(a) <= TOLERANCE && b <= TOLERANCE) return dayLengthOf(12.0)
    if (a >= b) return dayLengthOf(24.0, Kind.POLAR_DAY)
    if (a <= -b) return dayLengthOf(0.0, Kind.POLAR_NIGHT)
    return dayLengthOf(24 * acos(-a / b) / PI)
}

/** Tilt in degrees at which polar day/night begins, or null. */
fun polarThreshold(latDeg: Double, longitude: Double): Double? {
    val season = abs(sin(longitude))
    val limit = cos(radians(latDeg))
    return if (limit > 0 && limit <= season) degrees(asin(limit / season)) else null
}

private val NUMBER = Regex("""^[+-]?(\d+\.?\d*|\.\d+)$""")

/** Parse a number within [low, high]; return null if it is not valid. */
fun parseNumber(text: String, low: Double, high: Double): Double? {
    // Full-width digits are common with Japanese keyboards
    val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).trim()
    if (!NUMBER.matches(normalized) || normalized.any { it !in "+-.0123456789" }) return null
    val value = normalized.toDouble()
    return if (value in low..high) value else null
}
