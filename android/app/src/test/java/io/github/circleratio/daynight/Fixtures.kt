package io.github.circleratio.daynight

import org.json.JSONObject
import java.io.File

/** Values calculated by the desktop version (testdata/fixtures.json). */
object Fixtures {
    // Unit tests run in the module directory (android/app)
    val text: String by lazy { File("../../testdata/fixtures.json").readText() }
    val json: JSONObject by lazy { JSONObject(text) }
}
