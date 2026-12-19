// Drawing of the globe and the orbit, and camera gestures (web/public/js/view3d.js).
//
// With a parallel projection a sphere is a circle and the boundary of day and
// night is half an ellipse, so no 3D library is needed. Coordinates below are
// in dp from the center of the view, with y pointing down.
package io.github.circleratio.daynight.view3d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import io.github.circleratio.daynight.model.Camera
import io.github.circleratio.daynight.model.Vec3
import io.github.circleratio.daynight.model.axisDirection
import io.github.circleratio.daynight.model.earthPoint
import io.github.circleratio.daynight.model.earthToSpace
import io.github.circleratio.daynight.model.latitudeArcs
import io.github.circleratio.daynight.model.projection
import io.github.circleratio.daynight.model.radians
import io.github.circleratio.daynight.model.rotationForHourAngle
import io.github.circleratio.daynight.model.sunDirection
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

object ViewColors {
    val day = Color(0xFF8EC9F0)
    val night = Color(0xFF1C2A4A)
    val sun = Color(0xFFF2A600)
    val dayArc = Color(0xFFF47230)
    val nightArc = Color(0xFFB9A7FF)
    val axis = Color(0xFFDC3C3D)
    val coast = Color(0xFF4F6B5C)
    val equator = Color(0xFF8C8C8C)
    val place = Color(0xFFEC4647)
    val orbit = Color(0xFFB0B0B0)
    val season = Color(0xFF9AA7B5)
    val seasonAxis = Color(0xFFE59A9B)
    val text = Color(0xFF191919)
}

/** What to draw: tilt, place and the sun's longitude, and the hour angle of the place. */
data class Scene3d(
    val tilt: Double,
    val lat: Double,
    val lon: Double,
    val longitude: Double,
    val hourAngle: Double,
)

private const val ORBIT_RADIUS = 3.0
private const val SMALL_EARTH_RADIUS = 0.38
private const val SUN_RADIUS = 0.55
private val SEASONS = listOf("春分" to 0.0, "夏至" to 90.0, "秋分" to 180.0, "冬至" to 270.0)
private val EQUATOR = List(121) { earthPoint(0.0, it * 3.0) }
private val ORBIT = EQUATOR.map { it * ORBIT_RADIUS }
private val HALO = listOf(-1.5f to 0f, 1.5f to 0f, 0f to -1.5f, 0f to 1.5f,
    -1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)
private val LABEL_STYLE = TextStyle(color = ViewColors.text, fontSize = 13.sp)

/** Screen point in dp from the center: right, down, and depth toward the viewer. */
private data class P(val x: Float, val y: Float, val depth: Double)

@Composable
fun View3d(
    scene: Scene3d,
    mode: ViewMode,
    camera: Camera,
    coastline: List<List<Vec3>>,
    onCameraChange: ((Camera) -> Camera) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val change = rememberUpdatedState(onCameraChange)
    Canvas(
        modifier
            .semantics { contentDescription = if (mode == ViewMode.GLOBE) "地球の昼夜" else "太陽と公転軌道" }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onReset() }) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            val zoom = event.calculateZoom()
                            if (zoom != 1f) change.value { it.zoomed(zoom) }
                        } else if (pressed.size == 1) {
                            val delta = pressed[0].positionChange()
                            if (delta != Offset.Zero) {
                                change.value { it.dragged(delta.x / density, delta.y / density) }
                            }
                        }
                        // Keep the screen from scrolling while the view is touched
                        event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Painter(this, measurer).run {
            if (mode == ViewMode.GLOBE) drawGlobe(scene, camera, coastline) else drawOrbit(scene, camera)
        }
    }
}

private class Painter(val scope: DrawScope, val measurer: TextMeasurer) {
    val d = scope.density
    val width = scope.size.width / d
    val height = scope.size.height / d
    val center = Offset(scope.size.width / 2, scope.size.height / 2)

    fun px(p: P) = Offset(center.x + p.x * d, center.y + p.y * d)
    fun px(x: Float, y: Float) = Offset(center.x + x * d, center.y + y * d)

    fun drawGlobe(scene: Scene3d, camera: Camera, coastline: List<List<Vec3>>) {
        val (tilt, lat, lon, longitude, hourAngle) = scene
        val project = projection(camera)
        val radius = (min(width / 2 / 1.7f, height / 2 / 1.5f) * camera.zoom).toFloat()
        fun toScreen(point: Vec3): P {
            val v = project(point)
            return P((v.x * radius).toFloat(), (-v.y * radius).toFloat(), v.z)
        }
        val north = axisDirection(tilt)
        val sun = sunDirection(longitude)

        // Parts outside the sphere; the hidden ones are painted over by the globe
        class Outside(val from: P, val to: P, val color: Color, val label: String?, val dot: Float)
        val outside = listOf(
            Outside(toScreen(north * 1.0), toScreen(north * 1.3), ViewColors.axis, "北", 0f),
            Outside(toScreen(north * -1.0), toScreen(north * -1.3), ViewColors.axis, null, 0f),
            Outside(toScreen(sun * 1.05), toScreen(sun * 1.45), ViewColors.sun, "太陽へ", 4f),
        )
        fun drawOutside(front: Boolean) {
            for (part in outside) {
                if ((part.to.depth >= 0) != front) continue
                line(listOf(part.from, part.to), part.color, 4f)
                if (part.dot > 0) dot(part.to, part.dot, part.color)
                part.label?.let { labelBeyond(it, part.to) }
            }
        }

        drawOutside(false)
        ball(0f, 0f, radius, project(sun))

        val toSpace = earthToSpace(tilt, rotationForHourAngle(lon, tilt, longitude, hourAngle))
        fun surface(points: List<Vec3>) = points.map { toScreen(toSpace(it)) }
        frontLines(coastline.map(::surface), ViewColors.coast, 1f)
        frontLines(listOf(surface(EQUATOR)), ViewColors.equator, 1.2f)
        val arcs = latitudeArcs(lat, tilt, longitude)
        frontLines(listOf(arcs.night.map(::toScreen)), ViewColors.nightArc, 3f)
        frontLines(listOf(arcs.day.map(::toScreen)), ViewColors.dayArc, 5f)
        drawOutside(true)

        val place = toScreen(toSpace(earthPoint(lat, lon)))
        // At noon the place may be just behind the edge, where it is still recognizable
        if (place.depth >= -0.1) {
            dot(place, 8f, Color.White)
            dot(place, 6f, ViewColors.place)
        } else {
            // Behind the globe: only a faint ring
            scope.drawCircle(ViewColors.place.copy(alpha = 0.6f), 6 * d, px(place), style = Stroke(2 * d))
        }
    }

    fun drawOrbit(scene: Scene3d, camera: Camera) {
        val (tilt, _, _, longitude) = scene
        val project = projection(camera)
        val unit = (min(
            width / 2 / (ORBIT_RADIUS + 0.9),
            height / 2 / (ORBIT_RADIUS * sin(abs(camera.pitch)) + 1.2),
        ) * camera.zoom).toFloat()
        fun toScreen(point: Vec3): P {
            val v = project(point)
            return P((v.x * unit).toFloat(), (-v.y * unit).toFloat(), v.z)
        }
        val axis = axisDirection(tilt)
        val earthRadius = (SMALL_EARTH_RADIUS * unit).toFloat()
        fun axisEnds(center: Vec3, length: Double) =
            listOf(1.0, -1.0).map { sign -> toScreen(center + axis * (sign * length * SMALL_EARTH_RADIUS)) }

        // The earths at the sides count as in front, despite rounding errors
        fun isBehind(depth: Double) = depth < -SMALL_EARTH_RADIUS

        class Item(val depth: Double, val draw: () -> Unit)
        val items = SEASONS.map { (name, angle) ->
            val center = sunDirection(radians(angle)) * -ORBIT_RADIUS
            val at = toScreen(center)
            Item(at.depth) {
                line(axisEnds(center, 1.6), ViewColors.seasonAxis, 2f)
                dot(at, earthRadius * 0.55f, ViewColors.season)
                // Outside the orbit, clear of the sun and of the current earth and its axis
                val side = if (isBehind(at.depth)) -1 else 1
                label(name, at.x, at.y + side * (earthRadius * 2 + 10))
            }
        }.toMutableList()
        val center = sunDirection(longitude) * -ORBIT_RADIUS
        val at = toScreen(center)
        items.add(Item(at.depth + SMALL_EARTH_RADIUS) { // Over a season mark at almost the same place
            val ends = axisEnds(center, 1.9)
            val (behind, front) = if (ends[0].depth < ends[1].depth) ends else ends.reversed()
            line(listOf(at, behind), ViewColors.axis, 4f)
            ball(at.x, at.y, earthRadius, project(sunDirection(longitude)))
            // The near half of the axis leaves the surface in front of the ball
            val pole = P(at.x + (front.x - at.x) / 1.9f, at.y + (front.y - at.y) / 1.9f, front.depth)
            line(listOf(pole, front), ViewColors.axis, 4f)
        })
        items.sortBy { it.depth }

        val orbit = ORBIT.map(::toScreen)
        frontLines(listOf(orbit.map { it.copy(depth = -it.depth) }), ViewColors.orbit, 2f)
        items.filter { isBehind(it.depth) }.forEach { it.draw() }
        dot(P(0f, 0f, 0.0), (SUN_RADIUS * unit).toFloat(), ViewColors.sun)
        label("太陽", 0f, 0f)
        frontLines(listOf(orbit), ViewColors.orbit, 2f)
        items.filter { !isBehind(it.depth) }.forEach { it.draw() }
    }

    /** Sphere split into day and night; sun is its direction in view coordinates. */
    fun ball(x: Float, y: Float, radius: Float, sun: Vec3) {
        val c = px(x, y)
        val r = radius * d
        scope.drawCircle(ViewColors.night, r, c)
        scope.translate(c.x, c.y) {
            // Now the sun is to the right, and toward or away from the viewer
            rotateRad(atan2(-sun.y, sun.x).toFloat(), pivot = Offset.Zero) {
                val towardViewer = sun.z > 0
                val rx = r * min(1.0, abs(sun.z)).toFloat()
                val ellipse = Rect(Offset(-rx, -r), Size(2 * rx, 2 * r))
                val sweep = if (towardViewer) 180f else -180f
                val lit = Path().apply {
                    arcTo(Rect(Offset(-r, -r), Size(2 * r, 2 * r)), -90f, 180f, true)
                    arcTo(ellipse, 90f, sweep, false)
                    close()
                }
                drawPath(lit, ViewColors.day)
                val boundary = Path().apply { arcTo(ellipse, 90f, sweep, true) }
                drawPath(boundary, Color.White, style = Stroke((radius / 50).coerceIn(1f, 2.5f) * d))
            }
        }
    }

    fun line(points: List<P>, color: Color, width: Float) {
        val path = Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(px(p).x, px(p).y) else path.lineTo(px(p).x, px(p).y) }
        stroke(path, color, width)
    }

    /** Draw only the parts on the viewer's side. */
    fun frontLines(lines: List<List<P>>, color: Color, width: Float) {
        val path = Path()
        for (points in lines) {
            var drawing = false
            for (p in points) {
                val o = px(p)
                if (p.depth < 0) {
                    drawing = false
                } else if (drawing) {
                    path.lineTo(o.x, o.y)
                } else {
                    path.moveTo(o.x, o.y)
                    drawing = true
                }
            }
        }
        stroke(path, color, width)
    }

    fun stroke(path: Path, color: Color, width: Float) = scope.drawPath(
        path, color, style = Stroke(width * d, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    fun dot(p: P, radius: Float, color: Color) = scope.drawCircle(color, radius * d, px(p))

    /** Centered label, moved inside the view if it would be cut off. */
    fun label(text: String, centerX: Float, centerY: Float) {
        val fill = measurer.measure(text, LABEL_STYLE)
        val w = fill.size.width / d
        val h = fill.size.height / d
        val limitX = (width / 2 - w / 2 - 2).coerceAtLeast(0f)
        val limitY = (height / 2 - 9).coerceAtLeast(0f)
        val x = centerX.coerceIn(-limitX, limitX)
        val y = centerY.coerceIn(-limitY, limitY)
        val topLeft = px(x - w / 2, y - h / 2)
        // White halo first, so that the label can be read over lines
        val halo = measurer.measure(text, LABEL_STYLE.copy(color = Color.White.copy(alpha = 0.8f)))
        for ((dx, dy) in HALO) scope.drawText(halo, topLeft = topLeft + Offset(dx * d, dy * d))
        scope.drawText(fill, topLeft = topLeft)
    }

    /** Label placed further out from the center than the given point. */
    fun labelBeyond(text: String, p: P) {
        val length = hypot(p.x, p.y).takeIf { it > 0 } ?: 1f
        label(text, p.x + p.x / length * 14, p.y + p.y / length * 14 - 10)
    }
}
