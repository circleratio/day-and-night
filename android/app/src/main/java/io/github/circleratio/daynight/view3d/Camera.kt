// Initial views and gestures of the 3D view (camera part of web/public/js/view3d.js).
package io.github.circleratio.daynight.view3d

import io.github.circleratio.daynight.model.Camera
import io.github.circleratio.daynight.model.radians
import kotlin.math.PI

enum class ViewMode { GLOBE, ORBIT }

val ZOOM_RANGE = 0.6..4.0
const val DRAG_SPEED = 0.008 // Radians per dp

/** Seen from +x, so the sun is to the side at the solstices. */
fun initialCamera(mode: ViewMode): Camera = when (mode) {
    ViewMode.GLOBE -> Camera(yaw = 0.0, pitch = radians(16.5))
    ViewMode.ORBIT -> Camera(yaw = 0.0, pitch = radians(33.0))
}

/** One finger moved by (dx, dy) dp. */
fun Camera.dragged(dx: Float, dy: Float): Camera = copy(
    yaw = yaw - dx * DRAG_SPEED,
    pitch = (pitch + dy * DRAG_SPEED).coerceIn(-PI / 2, PI / 2),
)

/** Two fingers moved apart by a factor. */
fun Camera.zoomed(factor: Float): Camera =
    copy(zoom = (zoom * factor).coerceIn(ZOOM_RANGE.start, ZOOM_RANGE.endInclusive))
