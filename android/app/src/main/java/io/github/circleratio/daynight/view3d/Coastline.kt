package io.github.circleratio.daynight.view3d

import android.content.Context
import android.util.Log
import io.github.circleratio.daynight.model.Vec3
import io.github.circleratio.daynight.model.earthPoint
import org.json.JSONArray

/**
 * Coastline in the earth frame, from the asset shared with the web version.
 * Lines are flat [lon, lat, lon, lat, ...] arrays in degrees. Returns no lines
 * if the data cannot be read: the globe is drawn without them.
 */
fun loadCoastline(context: Context): List<List<Vec3>> = try {
    val lines = JSONArray(context.assets.open("coastline.json").bufferedReader().use { it.readText() })
    List(lines.length()) { i ->
        val line = lines.getJSONArray(i)
        List(line.length() / 2) { j -> earthPoint(line.getDouble(2 * j + 1), line.getDouble(2 * j)) }
    }
} catch (error: Exception) {
    Log.w("DayAndNight", "Coastline is not available", error)
    emptyList()
}
