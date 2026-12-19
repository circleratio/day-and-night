// Drawing of the day length charts (web/public/js/charts.js).
package io.github.circleratio.daynight.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.circleratio.daynight.model.REAL_TILT_DEG
import io.github.circleratio.daynight.model.formatDate
import io.github.circleratio.daynight.model.formatTilt
import kotlin.math.abs

val SELECTED_COLOR = Color(0xFFF47230)
val REAL_COLOR = Color(0xFF191919)
private val CURVE_COLOR = Color(0xFF257DE0)
private val GRID_COLOR = Color(0xFFE6E6E6)
private val TEXT_STYLE = TextStyle(color = Color(0xFF555555), fontSize = 12.sp)

/** Line style: color and dash pattern in dp (empty for a solid line). */
data class LineStyle(val color: Color, val dash: List<Float> = emptyList())

/** Fixed style per comparison tilt: one hue from light to dark, plus a dash pattern. */
val COMPARE_STYLES: Map<Int, LineStyle> = linkedMapOf(
    0 to LineStyle(Color(0xFF84B9F3), listOf(2f, 3f)),
    10 to LineStyle(Color(0xFF519CED), listOf(7f, 3f, 2f, 3f)),
    45 to LineStyle(Color(0xFF2370CD), listOf(10f, 4f)),
    60 to LineStyle(Color(0xFF1757AC), listOf(10f, 3f, 2f, 3f)),
    90 to LineStyle(Color(0xFF0E3D7E)),
)
val REAL_STYLE = LineStyle(REAL_COLOR, listOf(6f, 4f))
val SELECTED_STYLE = LineStyle(SELECTED_COLOR)

fun DrawScope.dashEffect(dash: List<Float>): PathEffect? =
    if (dash.isEmpty()) null else PathEffect.dashPathEffect(dash.map { it * density }.toFloatArray())

private fun DrawScope.at(p: Point) = Offset(p.x * density, p.y * density)

private fun DrawScope.curve(points: List<Point>, style: LineStyle, width: Float) {
    val path = Path()
    points.forEachIndexed { i, p ->
        val o = at(p)
        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    drawPath(
        path, style.color,
        style = Stroke(width * density, join = StrokeJoin.Round, pathEffect = dashEffect(style.dash)),
    )
}

private fun DrawScope.selectedMark(p: Point) {
    drawCircle(Color.White, 8 * density, at(p))
    drawCircle(SELECTED_COLOR, 6 * density, at(p))
}

private fun DrawScope.text(measurer: TextMeasurer, x: Float, y: Float, value: String, anchor: Float) {
    // anchor: 0 = start, 0.5 = middle, 1 = end; y is the baseline as in SVG
    val layout = measurer.measure(value, TEXT_STYLE)
    drawText(
        layout,
        topLeft = Offset(x * density - layout.size.width * anchor, y * density - layout.firstBaseline),
    )
}

private fun DrawScope.frame(measurer: TextMeasurer, width: Float, ticks: List<Pair<Float, String>>) {
    for (hours in GRID_HOURS) {
        val y = toY(hours.toDouble())
        drawLine(GRID_COLOR, Offset(Margin.LEFT * density, y * density),
            Offset((width - Margin.RIGHT) * density, y * density), density)
        text(measurer, Margin.LEFT - 6, y + 4, "$hours", 1f)
    }
    for ((x, label) in ticks) text(measurer, x, CHART_HEIGHT - 8, label, 0.5f)
}

/** Day length through the year, one curve per tilt; cursor is a day index or null. */
@Composable
fun AnnualChart(
    lat: Double,
    tilt: Double,
    day: Int,
    compare: List<Int>,
    cursor: Int?,
    onCursor: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val pointTo = rememberUpdatedState(onCursor)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(CHART_HEIGHT.dp)
            .semantics { contentDescription = "1年間の昼の長さ。選択中は${formatDate(day)}" }
            .pointerInput(Unit) {
                // Sideways moves pick a date; upward and downward ones scroll the screen
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width / density
                    pointTo.value(dayAt(down.position.x / density, width))
                    var sideways: Boolean? = null
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val total = change.position - down.position
                        if (sideways == null && total.getDistance() > viewConfiguration.touchSlop) {
                            sideways = abs(total.x) > abs(total.y)
                        }
                        if (sideways == true) {
                            pointTo.value(dayAt(change.position.x / density, width))
                            if (change.positionChange() != Offset.Zero) change.consume()
                        }
                    } while (change.pressed && sideways != false)
                }
            },
    ) {
        val width = size.width / density
        frame(measurer, width, annualTicks(width))
        fun vertical(index: Int, dash: List<Float>) {
            val x = annualX(index, width) * density
            drawLine(Color(0xFF666666), Offset(x, toY(24.0) * density), Offset(x, toY(0.0) * density),
                density, pathEffect = dashEffect(dash))
        }
        for (t in compare) curve(annualCurve(lat, t.toDouble(), width), COMPARE_STYLES.getValue(t), 1.8f)
        curve(annualCurve(lat, REAL_TILT_DEG, width), REAL_STYLE, 1.8f)
        val selected = annualCurve(lat, tilt, width)
        curve(selected, SELECTED_STYLE, 3f)
        vertical(day, emptyList())
        if (cursor != null) vertical(cursor, listOf(3f, 3f))
        selectedMark(selected[day])
    }
}

/** Day length against tilt for the selected place and date. */
@Composable
fun TiltChart(lat: Double, tilt: Double, day: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(
        modifier
            .fillMaxWidth()
            .height(CHART_HEIGHT.dp)
            .semantics { contentDescription = "地軸の傾きと昼の長さ。指定は${formatTilt(tilt)}" },
    ) {
        val width = size.width / density
        frame(measurer, width, tiltTicks(width))
        curve(tiltCurve(lat, day, width), LineStyle(CURVE_COLOR), 2f)
        val real = at(tiltPoint(lat, REAL_TILT_DEG, day, width))
        val r = 7 * density
        val diamond = Path().apply {
            moveTo(real.x, real.y - r)
            lineTo(real.x + r, real.y)
            lineTo(real.x, real.y + r)
            lineTo(real.x - r, real.y)
            close()
        }
        drawPath(diamond, REAL_COLOR)
        drawPath(diamond, Color.White, style = Stroke(density))
        selectedMark(tiltPoint(lat, tilt, day, width))
    }
}
