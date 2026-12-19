// 3D geometry and projection (web/public/js/geometry.js).
//
// Space frame: the xy plane is the orbital plane and +z is its north normal.
// Earth frame: +z is the north pole and +x is the prime meridian on the equator.
package io.github.circleratio.daynight.model

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun times(k: Double) = Vec3(x * k, y * k, z * k)
    infix fun dot(other: Vec3) = x * other.x + y * other.y + z * other.z
}

/** Camera looking from yaw (around +z, 0 = from +x) and pitch (above the orbital plane). */
data class Camera(val yaw: Double, val pitch: Double, val zoom: Double = 1.0)

data class Arcs(val day: List<Vec3>, val night: List<Vec3>)

private const val ARC_STEPS = 90

/** Unit vector from the earth to the sun. */
fun sunDirection(longitude: Double) = Vec3(cos(longitude), sin(longitude), 0.0)

/** Unit vector to the north pole; fixed in space all year round. */
fun axisDirection(tiltDeg: Double): Vec3 {
    val tilt = radians(tiltDeg)
    return Vec3(0.0, sin(tilt), cos(tilt))
}

/** Unit vector in the earth frame. */
fun earthPoint(latDeg: Double, lonDeg: Double): Vec3 {
    val lat = radians(latDeg)
    val lon = radians(lonDeg)
    return Vec3(cos(lat) * cos(lon), cos(lat) * sin(lon), sin(lat))
}

/** Returns a function that spins earth-frame points eastward, then tilts the axis. */
fun earthToSpace(tiltDeg: Double, rotation: Double): (Vec3) -> Vec3 {
    val c = cos(rotation)
    val s = sin(rotation)
    val ct = cos(radians(tiltDeg))
    val st = sin(radians(tiltDeg))
    return { (x, y, z) ->
        val spun = s * x + c * y
        Vec3(c * x - s * y, ct * spun + st * z, ct * z - st * spun)
    }
}

/** Spin that puts a meridian at the hour angle (0 = noon, positive = afternoon). */
fun rotationForHourAngle(lonDeg: Double, tiltDeg: Double, longitude: Double, hourAngle: Double): Double {
    val solarAzimuth = atan2(sin(longitude) * cos(radians(tiltDeg)), cos(longitude))
    return solarAzimuth + hourAngle - radians(lonDeg)
}

/** Day and night parts of a parallel; a part is empty if it does not exist. */
fun latitudeArcs(latDeg: Double, tiltDeg: Double, longitude: Double): Arcs {
    val sunset = dayLength(latDeg, tiltDeg, longitude).sunsetHourAngle
    val toSpace = earthToSpace(tiltDeg, rotationForHourAngle(0.0, tiltDeg, longitude, 0.0))
    fun arc(start: Double, end: Double): List<Vec3> {
        if (end <= start) return emptyList()
        return (0..ARC_STEPS).map { i ->
            val hourAngle = start + (end - start) * i / ARC_STEPS
            toSpace(earthPoint(latDeg, degrees(hourAngle)))
        }
    }
    return Arcs(day = arc(-sunset, sunset), night = arc(sunset, 2 * PI - sunset))
}

/**
 * Parallel projection seen from the camera. Returns a function that maps a point
 * to (right, up, depth); depth is positive on the viewer's side.
 */
fun projection(camera: Camera): (Vec3) -> Vec3 {
    val cy = cos(camera.yaw)
    val sy = sin(camera.yaw)
    val cp = cos(camera.pitch)
    val sp = sin(camera.pitch)
    return { (x, y, z) ->
        val toward = cy * x + sy * y
        Vec3(cy * y - sy * x, cp * z - sp * toward, cp * toward + sp * z)
    }
}
