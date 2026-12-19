// Colors and text sizes, taken from web/public/style.css.
package io.github.circleratio.daynight.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

object Palette {
    val background = Color(0xFFF3F4F6)
    val card = Color.White
    val line = Color(0xFFDFE2E6)
    val accent = Color(0xFF1757AC)
    val text = Color(0xFF191919)
    val subText = Color(0xFF555555)
    val label = Color(0xFF444444)
    val note = Color(0xFF595959)
    val border = Color(0xFFA9B0B9)
    val disabled = Color(0xFF767676)
    val pressed = Color(0xFFE4EEFB)
    val segments = Color(0xFFE8EBEF)
    val error = Color(0xFFB42324)
}

object Type {
    val body = TextStyle(color = Palette.text, fontSize = 14.sp, lineHeight = 21.sp)
    val small = TextStyle(color = Palette.label, fontSize = 12.sp, lineHeight = 18.sp)
    val title = TextStyle(color = Palette.text, fontSize = 13.sp, lineHeight = 20.sp)
    val heading = TextStyle(color = Palette.text, fontSize = 15.sp, lineHeight = 22.sp)
    val button = TextStyle(color = Palette.text, fontSize = 13.sp)
    val field = TextStyle(color = Palette.text, fontSize = 16.sp)
}

@Composable
fun DayAndNightTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.accent,
            background = Palette.background,
            surface = Palette.card,
            onSurface = Palette.text,
            error = Palette.error,
        ),
        content = content,
    )
}
