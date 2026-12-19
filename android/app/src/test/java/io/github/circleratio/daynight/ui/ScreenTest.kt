package io.github.circleratio.daynight.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.circleratio.daynight.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.lifecycle.ViewModelProvider
import kotlin.math.PI
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-port-xhdpi")
class ScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun result(row: String, column: Int) = rule.onNodeWithTag("result-$row-$column", useUnmergedTree = true)

    /** Save what the screen looks like, for checking by eye (build/screenshots). */
    private fun screenshot(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun SemanticsNodeInteraction.bottom() = getBoundsInRoot().bottom

    @Test
    fun startsWithTokyoAtTheJuneSolstice() {
        rule.onNodeWithText("6月21日　北緯35.68度、東経139.77度").assertIsDisplayed()
        result("昼", 0).assertTextEquals("14時間25分")
        result("夜", 0).assertTextEquals("9時間35分")
        result("昼", 2).assertTextEquals("±0時間00分")
        screenshot("start")
    }

    @Test
    fun tiltOf45DegreesMatchesTheExample() {
        rule.onNodeWithTag("tilt").performTextReplacement("45")
        result("昼", 0).assertTextEquals("18時間07分")
        result("夜", 0).assertTextEquals("5時間53分")
        result("昼", 1).assertTextEquals("14時間25分")
        result("昼", 2).assertTextEquals("+3時間42分")
        result("夜", 2).assertTextEquals("-3時間42分")
    }

    @Test
    fun polarDayIsShown() {
        rule.onNodeWithTag("tilt").performTextReplacement("60")
        rule.onNodeWithText("白夜").assertIsDisplayed()
        result("昼", 0).assertTextEquals("24時間00分")
    }

    @Test
    fun invalidInputKeepsThePreviousResult() {
        rule.onNodeWithText("地点").performClick()
        rule.onNodeWithTag("lat").performTextReplacement("100")
        rule.onNodeWithText("0～90の数値を入力").assertIsDisplayed()
        result("昼", 0).assertTextEquals("14時間25分")
        rule.onNodeWithTag("lat").performTextReplacement("")
        rule.onNodeWithText("0～90の数値を入力").assertIsDisplayed()
        // The error mark stays on the panel button after switching away
        rule.onNodeWithText("傾き").performClick()
        screenshot("error")
        rule.onNodeWithText("地点").performClick()
        rule.onNodeWithTag("lat").performTextReplacement("３５．６８")
        result("昼", 0).assertTextEquals("14時間25分")
    }

    @Test
    fun southernHemisphereAndSeasons() {
        rule.onNodeWithText("地点").performClick()
        rule.onNodeWithTag("lat-sign").performClick()
        rule.onNodeWithText("南緯").performClick()
        result("昼", 1).assertTextEquals("9時間35分")
        rule.onNodeWithText("日付").performClick()
        rule.onNodeWithText("冬至").performClick()
        rule.onNodeWithText("12月21日　南緯35.68度、東経139.77度").assertIsDisplayed()
        result("昼", 1).assertTextEquals("14時間25分")
    }

    @Test
    fun citySelection() {
        rule.onNodeWithText("地点").performClick()
        rule.onNodeWithTag("city").performClick()
        rule.onNodeWithText("トロムソ").performClick()
        rule.onNodeWithText("6月21日　北緯69.65度、東経18.96度").assertIsDisplayed()
        // Polar day with both the chosen and the real tilt
        rule.onAllNodesWithText("白夜").assertCountEquals(2)
        rule.onNodeWithTag("lon").performTextReplacement("19")
        rule.onNodeWithText("緯度・経度で指定中").assertIsDisplayed()
    }

    @Test
    fun firstScreenFitsWithoutScrolling() {
        val screen = 740.dp
        for (tag in listOf("result", "view3d")) {
            assertTrue("$tag is cut off", rule.onNodeWithTag(tag).bottom() <= screen)
        }
        for (text in listOf("自転を再生", "日付に戻す")) {
            assertTrue("$text is cut off", rule.onNodeWithText(text).bottom() <= screen)
        }
        // The tilt slider (error line and slider, 54dp) is the lowest part of the inputs
        val inputsBottom = rule.onNodeWithText("現実の値に戻す").bottom() + 54.dp
        assertTrue(inputsBottom <= screen)
        assertTrue("3D view is too small", rule.onNodeWithTag("view3d").getBoundsInRoot().let {
            it.bottom - it.top >= 200.dp
        })
    }

    @Test
    fun orbitViewAndAnimation() {
        rule.onNodeWithText("公転軌道").performClick()
        screenshot("orbit")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("自転を再生").performClick()
        rule.mainClock.advanceTimeBy(3100) // Half a day from noon
        rule.onNodeWithTag("view-label").assertTextContains("6月21日　太陽時 00:", substring = true)
        rule.onNodeWithTag("view-label").assertTextContains("指定地点は夜", substring = true)
        screenshot("rotation")
        rule.onNodeWithText("一時停止").performClick()
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithText("再開").assertIsDisplayed()
        // Changing an input stops the animation
        rule.onNodeWithTag("tilt").performTextReplacement("30")
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithTag("view-label").assertTextEquals(VIEW_HINT)
    }

    @Test
    fun touchingTheAnnualChartShowsThatDay() {
        rule.onNodeWithTag("tilt").performTextReplacement("45")
        rule.onNodeWithTag("annual-value").performScrollTo()
        rule.onNodeWithTag("annual-value").assertTextEquals("6月21日の昼: 指定 18時間07分、現実 14時間25分")
        // The left end of the plot is January 1st
        rule.onNodeWithTag("annual").performTouchInput {
            down(Offset(30.dp.toPx(), centerY))
            up()
        }
        rule.onNodeWithTag("annual-value").assertTextContains("1月1日の昼: 指定", substring = true)
        // Add a comparison: its line joins the legend
        rule.onAllNodesWithText("10度").assertCountEquals(1)
        rule.onNodeWithText("10度").performScrollTo().performClick()
        rule.onAllNodesWithText("10度").assertCountEquals(2)
        rule.onNodeWithTag("annual").performScrollTo()
        screenshot("charts")
    }

    @Test
    fun draggingTheViewTurnsItWithoutScrolling() {
        val before = rule.onNodeWithTag("result").getBoundsInRoot().top
        rule.onNodeWithTag("view3d").performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f) }
        assertTrue(rule.onNodeWithTag("result").getBoundsInRoot().top == before)
        // The whole move turns the view, up to looking from straight below
        val state = ViewModelProvider(rule.activity)[AppState::class.java]
        assertEquals(-PI / 2, state.camera.pitch, 1e-9)
        screenshot("dragged")
        // Elsewhere the same move scrolls the page
        rule.onNodeWithTag("result").performTouchInput { swipeUp() }
        assertTrue(rule.onNodeWithTag("result").getBoundsInRoot().top < before)
    }

    @Test
    fun inputsSurviveRecreation() {
        rule.onNodeWithTag("tilt").performTextReplacement("45")
        rule.activityRule.scenario.recreate()
        result("昼", 0).assertTextEquals("18時間07分")
        rule.onNodeWithTag("tilt").assertTextEquals("45")
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h360dp-land-xhdpi")
class WideScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun viewIsBesideTheInputs() {
        val view = rule.onNodeWithTag("view3d").getBoundsInRoot()
        val result = rule.onNodeWithTag("result").getBoundsInRoot()
        assertTrue(view.left >= result.right)
        val dir = File("build/screenshots").apply { mkdirs() }
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "wide.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
