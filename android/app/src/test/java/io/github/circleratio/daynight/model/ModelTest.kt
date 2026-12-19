package io.github.circleratio.daynight.model

import io.github.circleratio.daynight.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ModelTest {
    private val fixtures = Fixtures.json

    private fun near(actual: Double, expected: Double, message: String) =
        assertTrue("$message: $actual != $expected", abs(actual - expected) < 1e-7)

    @Test
    fun solarLongitudeMatchesDesktop() {
        val values = fixtures.getJSONArray("solarLongitude")
        assertEquals(DAYS_PER_YEAR, values.length())
        for (day in 0 until DAYS_PER_YEAR) near(solarLongitude(day), values.getDouble(day), "day $day")
    }

    @Test
    fun dayLengthAndTextMatchDesktop() {
        val cases = fixtures.getJSONArray("dayLength")
        assertTrue(cases.length() > 0)
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val name = "tilt ${c.get("tilt")}, lat ${c.get("lat")}, day ${c.get("day")}"
            val length = dayLength(c.getDouble("lat"), c.getDouble("tilt"), solarLongitude(c.getInt("day")))
            near(length.hours, c.getDouble("hours"), name)
            assertEquals(name, c.getString("kind"), length.kind.name.lowercase())
            assertEquals(name, c.getString("dayText"), formatDay(length))
            assertEquals(name, c.getString("nightText"), formatDuration(length.nightMinutes))
        }
    }

    @Test
    fun acceptanceTableForTokyo() {
        fun minutes(hours: Int, rest: Int) = hours * 60 + rest
        for ((tilt, equinox, summer, winter) in listOf(
            listOf(0.0, minutes(12, 0), minutes(12, 0), minutes(12, 0)),
            listOf(10.0, minutes(12, 0), minutes(12, 58), minutes(11, 2)),
            listOf(23.44, minutes(12, 0), minutes(14, 25), minutes(9, 35)),
            listOf(45.0, minutes(12, 0), minutes(18, 7), minutes(5, 53)),
            listOf(60.0, minutes(12, 0), minutes(24, 0), minutes(0, 0)),
        )) {
            for ((angle, expected) in listOf(0 to equinox, 90 to summer, 180 to equinox, 270 to winter)) {
                val length = dayLength(35.68, tilt as Double, radians(angle.toDouble()))
                assertTrue("tilt $tilt, longitude $angle", abs(length.dayMinutes - (expected as Int)) <= 1)
            }
        }
    }

    @Test
    fun calendarRoundTripAndSeasons() {
        for (i in 0 until DAYS_PER_YEAR) {
            val (month, day) = fromDayIndex(i)
            assertEquals(i, toDayIndex(month, day))
        }
        val seasons = fixtures.getJSONObject("seasons")
        assertEquals(seasons.length(), SEASON_DATES.size)
        for ((name, date) in SEASON_DATES) {
            val expected = seasons.getJSONArray(name)
            assertEquals(expected.getInt(0) to expected.getInt(1), date)
        }
        assertEquals("12月31日", formatDate(364))
        for ((month, day) in listOf(2 to 29, 4 to 31, 0 to 1, 13 to 1, 1 to 0)) {
            assertThrows(IllegalArgumentException::class.java) { toDayIndex(month, day) }
        }
    }

    @Test
    fun citiesMatchDesktop() {
        val cities = fixtures.getJSONObject("cities")
        assertEquals(cities.keys().asSequence().toSet(), CITIES.keys)
        // JSONObject forgets the order, so compare where the names appear in the file
        val text = Fixtures.text.substringAfter("\"cities\"")
        assertEquals(CITIES.keys.toList(), CITIES.keys.sortedBy { text.indexOf("\"$it\"") })
        for ((name, place) in CITIES) {
            val expected = cities.getJSONArray(name)
            assertEquals(name, expected.getDouble(0), place.first, 0.0)
            assertEquals(name, expected.getDouble(1), place.second, 0.0)
        }
        assertTrue(DEFAULT_CITY in CITIES)
    }

    @Test
    fun otherTextsAndPolarThresholdMatchDesktop() {
        val difference = fixtures.getJSONArray("difference")
        for (i in 0 until difference.length()) {
            val pair = difference.getJSONArray(i)
            assertEquals(pair.getString(1), formatDifference(pair.getInt(0)))
        }
        assertEquals("南緯33.87度、西経68.3度", formatPlace(-33.87, -68.3))
        assertEquals("北緯90度、東経0度", formatPlace(90.0, -0.0))
        assertEquals("23.44度", formatTilt(23.44))
        assertEquals("45度", formatTilt(45.0))
        val thresholds = fixtures.getJSONArray("polarThreshold")
        for (i in 0 until thresholds.length()) {
            val pair = thresholds.getJSONArray(i)
            val actual = polarThreshold(pair.getDouble(0), solarLongitude(toDayIndex(6, 21)))
            if (pair.isNull(1)) assertNull(actual) else near(actual!!, pair.getDouble(1), "lat ${pair.get(0)}")
        }
    }

    @Test
    fun numberInput() {
        for ((text, expected) in listOf(
            "0" to 0.0, "90" to 90.0, " 23.44 " to 23.44, "４５．５" to 45.5, ".5" to 0.5, "5." to 5.0,
        )) assertEquals(text, expected, parseNumber(text, 0.0, 90.0))
        for (text in listOf("", " ", "abc", "-1", "90.01", "1e1", "Infinity", "NaN", "1,5", "0x10", "١٢")) {
            assertNull(text, parseNumber(text, 0.0, 90.0))
        }
    }
}
