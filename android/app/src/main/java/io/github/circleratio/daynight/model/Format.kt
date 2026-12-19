// Text formatting for the user interface (web/public/js/format.js).
package io.github.circleratio.daynight.model

import kotlin.math.abs

fun kindLabel(length: DayLength): String = when (length.kind) {
    Kind.NORMAL -> ""
    Kind.POLAR_DAY -> "白夜"
    Kind.POLAR_NIGHT -> "極夜"
}

fun formatDuration(minutes: Int): String =
    "${minutes / 60}時間${(minutes % 60).toString().padStart(2, '0')}分"

fun formatDifference(minutes: Int): String {
    val sign = if (minutes > 0) "+" else if (minutes < 0) "-" else "±"
    return sign + formatDuration(abs(minutes))
}

/** Day length with a polar day/night note when it applies. */
fun formatDay(length: DayLength): String {
    val label = kindLabel(length)
    return formatDuration(length.dayMinutes) + if (label.isEmpty()) "" else "（$label）"
}

/** Number as JavaScript prints it: 45, 23.44, 0.5 (no trailing ".0"). */
fun formatNumber(value: Double): String {
    val v = if (value == 0.0) 0.0 else value // -0 prints as 0
    return if (v == Math.rint(v) && abs(v) < 1e15) v.toLong().toString()
    else java.math.BigDecimal(v.toString()).stripTrailingZeros().toPlainString()
}

fun formatTilt(tiltDeg: Double): String = "${formatNumber(tiltDeg)}度"

fun formatDate(dayIndex: Int): String {
    val (month, day) = fromDayIndex(dayIndex)
    return "${month}月${day}日"
}

fun formatPlace(latDeg: Double, lonDeg: Double): String =
    "${if (latDeg >= 0) "北緯" else "南緯"}${formatNumber(abs(latDeg))}度、" +
        "${if (lonDeg >= 0) "東経" else "西経"}${formatNumber(abs(lonDeg))}度"
