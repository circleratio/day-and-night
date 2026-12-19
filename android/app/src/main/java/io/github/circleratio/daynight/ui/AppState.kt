// Screen state and the links between inputs (input part of web/public/js/app.js).
package io.github.circleratio.daynight.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import io.github.circleratio.daynight.chart.DEFAULT_COMPARE
import io.github.circleratio.daynight.model.CITIES
import io.github.circleratio.daynight.model.Camera
import io.github.circleratio.daynight.model.DAYS_IN_MONTH
import io.github.circleratio.daynight.model.DEFAULT_CITY
import io.github.circleratio.daynight.model.REAL_TILT_DEG
import io.github.circleratio.daynight.model.SEASON_DATES
import io.github.circleratio.daynight.model.formatNumber
import io.github.circleratio.daynight.model.fromDayIndex
import io.github.circleratio.daynight.model.parseNumber
import io.github.circleratio.daynight.model.toDayIndex
import io.github.circleratio.daynight.view3d.ViewMode
import io.github.circleratio.daynight.view3d.initialCamera
import kotlin.math.abs
import kotlin.math.roundToInt

/** The last valid inputs, which every result is drawn from. */
data class Scene(val tilt: Double, val lat: Double, val lon: Double, val day: Int)

enum class Panel(val label: String) { TILT("傾き"), PLACE("地点"), DATE("日付") }

enum class AnimationKind { ROTATION, ORBIT }

/** progress runs from 0 to 1 over one day of rotation or one year of orbit. */
data class Animation(val kind: AnimationKind, val progress: Double = 0.0, val playing: Boolean = true)

class AppState(private val saved: SavedStateHandle) : ViewModel() {
    /** A value kept in the saved state, so that it survives the app being closed by the system. */
    private inner class Saved<T>(private val key: String, initial: T) {
        @Suppress("UNCHECKED_CAST")
        var value by mutableStateOf((saved.get<Any?>(key) as T?) ?: initial)
            private set

        fun set(newValue: T) {
            value = newValue
            saved[key] = newValue
        }
    }

    private val tiltTextState = Saved("tiltText", formatNumber(REAL_TILT_DEG))
    private val latTextState = Saved("latText", "")
    private val latSouthState = Saved("latSouth", false)
    private val lonTextState = Saved("lonText", "")
    private val lonWestState = Saved("lonWest", false)
    private val dayState = Saved("day", 0)
    private val compareState = Saved("compare", ArrayList(DEFAULT_COMPARE))
    private val modeState = Saved("mode", ViewMode.GLOBE.name)
    private val panelState = Saved("panel", Panel.TILT.name)
    private val sceneState = Saved("scene", doubleArrayOf(REAL_TILT_DEG, 0.0, 0.0, 0.0))

    val tiltText get() = tiltTextState.value
    val latText get() = latTextState.value
    val latSouth get() = latSouthState.value
    val lonText get() = lonTextState.value
    val lonWest get() = lonWestState.value
    val day get() = dayState.value
    val compare: List<Int> get() = compareState.value
    val mode get() = ViewMode.valueOf(modeState.value)
    val panel get() = Panel.valueOf(panelState.value)
    val scene: Scene get() = sceneState.value.let { Scene(it[0], it[1], it[2], it[3].toInt()) }

    /** Slider position; follows the text field while it holds a valid tilt. */
    var tiltSlider by mutableStateOf(REAL_TILT_DEG.toFloat())
        private set

    // Not saved: the view and the animation start afresh when the app is restored
    var cameras by mutableStateOf(ViewMode.entries.associateWith(::initialCamera))
        private set
    var animation by mutableStateOf<Animation?>(null)
        private set
    var chartCursor by mutableStateOf<Int?>(null)

    val tiltError get() = parseNumber(tiltText, 0.0, 90.0) == null
    val latError get() = readPosition(latText, latSouth, 90.0) == null
    val lonError get() = readPosition(lonText, lonWest, 180.0) == null

    /** Name of the city at the position typed by the user, or null. */
    val city: String?
        get() {
            val lat = readPosition(latText, latSouth, 90.0)
            val lon = readPosition(lonText, lonWest, 180.0)
            return CITIES.entries.firstOrNull { it.value.first == lat && it.value.second == lon }?.key
        }

    init {
        if (!saved.contains("scene")) {
            setPlace(CITIES.getValue(DEFAULT_CITY))
            val (month, date) = SEASON_DATES.getValue("夏至")
            setDay(toDayIndex(month, date))
            setTilt(REAL_TILT_DEG)
        }
        parseNumber(tiltText, 0.0, 90.0)?.let { tiltSlider = it.toFloat() }
    }

    // ---- Inputs ----

    /** Signed latitude or longitude, or null. Adding 0 turns -0 into 0. */
    private fun readPosition(text: String, negative: Boolean, limit: Double): Double? =
        parseNumber(text, 0.0, limit)?.let { (if (negative) -it else it) + 0.0 }

    /** Read every field; keep the previous scene while any of them is invalid. */
    private fun readInputs() {
        stopAnimation()
        val tilt = parseNumber(tiltText, 0.0, 90.0) ?: return
        val lat = readPosition(latText, latSouth, 90.0) ?: return
        val lon = readPosition(lonText, lonWest, 180.0) ?: return
        // The tilt is handled in steps of 0.01 degrees
        val rounded = (tilt * 100).roundToInt() / 100.0
        sceneState.set(doubleArrayOf(rounded, lat, lon, day.toDouble()))
    }

    fun typeTilt(text: String) {
        tiltTextState.set(text)
        parseNumber(text, 0.0, 90.0)?.let { tiltSlider = it.toFloat() }
        readInputs()
    }

    fun setTilt(tilt: Double) {
        tiltTextState.set(formatNumber(tilt))
        tiltSlider = tilt.toFloat()
        readInputs()
    }

    /** The slider moves in steps of 0.1 degrees. */
    fun slideTilt(value: Float) = setTilt((value * 10).roundToInt() / 10.0)

    fun setPlace(place: Pair<Double, Double>) {
        latTextState.set(formatNumber(abs(place.first)))
        latSouthState.set(place.first < 0)
        lonTextState.set(formatNumber(abs(place.second)))
        lonWestState.set(place.second < 0)
        readInputs()
    }

    fun typeLat(text: String) { latTextState.set(text); readInputs() }
    fun typeLon(text: String) { lonTextState.set(text); readInputs() }
    fun setLatSouth(south: Boolean) { latSouthState.set(south); readInputs() }
    fun setLonWest(west: Boolean) { lonWestState.set(west); readInputs() }

    fun setDay(day: Int) {
        dayState.set(day.coerceIn(0, 364))
        readInputs()
    }

    /** Month and day from the drop-down lists; the day is cut down to the length of the month. */
    fun setDate(month: Int, date: Int) = setDay(toDayIndex(month, minOf(date, DAYS_IN_MONTH[month - 1])))

    val month get() = fromDayIndex(day).first
    val date get() = fromDayIndex(day).second

    fun toggleCompare(tilt: Int) {
        val list = if (tilt in compare) compare - tilt else compare + tilt
        compareState.set(ArrayList(list))
    }

    fun showView(mode: ViewMode) = modeState.set(mode.name)
    fun showPanel(panel: Panel) = panelState.set(panel.name)

    // ---- 3D view ----

    val camera: Camera get() = cameras.getValue(mode)

    /** Apply a change to the latest camera; several moves can arrive before the next frame. */
    fun moveCamera(change: (Camera) -> Camera) {
        cameras = cameras + (mode to change(camera))
    }

    fun resetCamera() = moveCamera { initialCamera(mode) }

    // ---- Animation ----

    fun play(kind: AnimationKind) {
        animation = Animation(kind)
        // Rotation is visible only on the globe
        if (kind == AnimationKind.ROTATION) showView(ViewMode.GLOBE)
    }

    fun togglePause() {
        animation = animation?.let { it.copy(playing = !it.playing) }
    }

    fun pause() {
        animation = animation?.copy(playing = false)
    }

    fun stopAnimation() {
        animation = null
    }

    /** Move a playing animation forward by elapsed milliseconds. */
    fun advance(elapsedMs: Double) {
        val current = animation ?: return
        if (!current.playing) return
        animation = current.copy(progress = (current.progress + elapsedMs / PLAY_MS) % 1.0)
    }

    companion object {
        const val PLAY_MS = 6000.0 // One day of rotation, or one year of orbit
        const val MAX_FRAME_MS = 100.0 // Do not jump after the app was in the background
    }
}
