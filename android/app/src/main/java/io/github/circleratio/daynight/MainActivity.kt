package io.github.circleratio.daynight

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.circleratio.daynight.model.Vec3
import io.github.circleratio.daynight.ui.AppState
import io.github.circleratio.daynight.ui.DayAndNightTheme
import io.github.circleratio.daynight.ui.Screen
import io.github.circleratio.daynight.view3d.loadCoastline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val state: AppState by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App(state) }
    }
}

@androidx.compose.runtime.Composable
fun App(state: AppState) {
    val context = LocalContext.current
    var coastline by remember { mutableStateOf(emptyList<List<Vec3>>()) }
    LaunchedEffect(Unit) {
        coastline = withContext(Dispatchers.IO) { loadCoastline(context) }
    }
    DayAndNightTheme { Screen(state, coastline) }
}
