// Rotation and orbit playback (animation part of web/public/js/app.js).
package io.github.circleratio.daynight.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.circleratio.daynight.model.DAYS_PER_YEAR
import io.github.circleratio.daynight.model.dayLength
import io.github.circleratio.daynight.model.formatDate
import io.github.circleratio.daynight.model.formatDay
import io.github.circleratio.daynight.model.formatDuration
import io.github.circleratio.daynight.model.solarLongitude
import io.github.circleratio.daynight.view3d.Scene3d
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.min

const val VIEW_HINT = "ドラッグで回転、ピンチで拡大、2回タップで戻す"

/** Advances the animation once per frame while it plays; pauses it when the app is hidden. */
@Composable
fun AnimationDriver(state: AppState) {
    val playing = state.animation?.playing == true
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = -1L
        while (true) {
            withFrameNanos { now ->
                val elapsed = if (last < 0) 0.0 else min((now - last) / 1e6, AppState.MAX_FRAME_MS)
                last = now
                state.advance(elapsed)
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { state.pause() }
}

/** What the 3D view shows now, and the caption under it. */
fun viewFrame(scene: Scene, animation: Animation?): Pair<Scene3d, String> {
    var day = scene.day.toDouble()
    var hourAngle = 0.0
    var label = VIEW_HINT
    when (animation?.kind) {
        AnimationKind.ORBIT -> {
            day = (scene.day + animation.progress * DAYS_PER_YEAR) % DAYS_PER_YEAR
            val date = floor(day).toInt()
            val length = dayLength(scene.lat, scene.tilt, solarLongitude(date))
            label = "${formatDate(date)}　昼 ${formatDay(length)}　夜 ${formatDuration(length.nightMinutes)}"
        }
        AnimationKind.ROTATION -> {
            hourAngle = animation.progress * 2 * PI
            val sunset = dayLength(scene.lat, scene.tilt, solarLongitude(scene.day)).sunsetHourAngle
            val isDay = min(hourAngle, 2 * PI - hourAngle) < sunset
            // Steps of 10 minutes; a faster clock cannot be read
            val minutes = (floor(animation.progress * 144).toInt() * 10 + 12 * 60) % (24 * 60)
            val time = "%02d:%02d".format(minutes / 60, minutes % 60)
            label = "${formatDate(scene.day)}　太陽時 $time　指定地点は${if (isDay) "昼" else "夜"}"
        }
        null -> Unit
    }
    return Scene3d(scene.tilt, scene.lat, scene.lon, solarLongitude(day), hourAngle) to label
}
