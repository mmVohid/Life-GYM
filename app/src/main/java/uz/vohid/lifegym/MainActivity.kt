@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package uz.vohid.lifegym

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent {
            MaterialTheme(lightColorScheme(primary = Ink, onPrimary = Color.White, background = Bg, surface = Bg, onSurface = Ink)) {
                CompositionLocalProvider(
                    LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = Inter, fontSize = 16.sp, color = Ink),
                    // Android'ning cho‘zilish effekti o‘chiriladi.
                    LocalOverscrollConfiguration provides null,
                ) {
                    Box(Modifier.fillMaxSize().background(Bg)) { App(store) }
                }
            }
        }
    }
}

private val tabs = listOf("Bugun", "Kalendar", "Progress", "Tana")

@Composable
private fun App(store: Store) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // "" = tab ekrani, "settings" yoki "workout"
    var screen by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableIntStateOf(-1) }
    var exercise by rememberSaveable { mutableStateOf("") }
    BackHandler(screen != "") { screen = "" }

    val holder = rememberSaveableStateHolder()
    val selectedDay = if (day in store.data.plan.indices) day else suggestedDay(store.data)

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp)) {
        AnimatedContent(
            targetState = screen.ifEmpty { tabs[tab] },
            modifier = Modifier.weight(1f),
            transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(90)) },
            label = "screen",
        ) { key ->
            holder.SaveableStateProvider(key) {
                when (key) {
                    "settings" -> SettingsScreen(store) { screen = "" }
                    "workout" -> WorkoutScreen(store, selectedDay, exercise, { exercise = it }) { screen = "" }
                    tabs[0] -> HomeScreen(store, selectedDay, { day = it }, { screen = "settings" }) {
                        exercise = it
                        screen = "workout"
                    }
                    tabs[1] -> CalendarScreen(store)
                    tabs[2] -> ProgressScreen(store)
                    else -> BodyScreen(store)
                }
            }
        }
        if (screen == "") {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                tabs.forEachIndexed { i, name ->
                    Box(Modifier.tap { tab = i }.heightIn(min = 48.dp).widthIn(min = 56.dp), contentAlignment = Alignment.Center) {
                        Text(name, color = if (i == tab) Ink else Muted, fontSize = 13.sp,
                            fontWeight = if (i == tab) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}
