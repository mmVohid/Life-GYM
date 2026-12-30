@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package uz.vohid.lifegym

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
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
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent {
            val dark = when (store.data.theme) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            // Ranglar o‘qilishidan oldin o‘rnatiladi.
            darkTheme = dark
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(TRANSPARENT) else SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            val scheme = if (dark) {
                darkColorScheme(primary = Ink, onPrimary = OnInk, background = Bg, surface = Bg, onSurface = Ink)
            } else {
                lightColorScheme(primary = Ink, onPrimary = OnInk, background = Bg, surface = Bg, onSurface = Ink)
            }
            MaterialTheme(scheme) {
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

private val tabs = listOf("Bugun", "Kalendar", "Progress", "Profil")

@Composable
private fun App(store: Store) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // "" = tab ekrani, "settings", "plan", "body" yoki "workout"
    var screen by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableIntStateOf(-1) }
    var dayDate by rememberSaveable { mutableStateOf("") }
    var exercise by rememberSaveable { mutableStateOf("") }
    BackHandler(screen != "") { screen = if (screen == "plan") "settings" else "" }

    val holder = rememberSaveableStateHolder()
    val selectedDay = if (dayDate == today() && day in store.data.plan.indices) day else todayIndex()

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp)) {
        AnimatedContent(
            targetState = screen.ifEmpty { tabs[tab] },
            modifier = Modifier.weight(1f),
            transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(90)) },
            label = "screen",
        ) { key ->
            holder.SaveableStateProvider(key) {
                when (key) {
                    "settings" -> SettingsScreen(store, { screen = "plan" }) { screen = "" }
                    "plan" -> PlanScreen(store) { screen = "settings" }
                    "body" -> HistoryScreen(store) { screen = "" }
                    "workout" -> WorkoutScreen(store, selectedDay, exercise, { exercise = it }) { screen = "" }
                    tabs[0] -> HomeScreen(store, selectedDay, { day = it; dayDate = today() }) {
                        exercise = it
                        screen = "workout"
                    }
                    tabs[1] -> CalendarScreen(store)
                    tabs[2] -> ProgressScreen(store) {
                        val first = store.data.plan[todayIndex()].exercises.firstOrNull()
                        day = -1
                        tab = 0
                        if (first != null) { exercise = first; screen = "workout" }
                    }
                    else -> ProfileScreen(store, { screen = "body" }) { screen = "settings" }
                }
            }
        }
        if (screen == "") NavBar(tab) { tab = it }
    }
}

private val tabIcons = listOf(R.drawable.nav_home, R.drawable.nav_calendar, R.drawable.nav_progress, R.drawable.nav_body)

/** Qora kapsulalar: chapda uch bo‘lim, o‘ngda Profil. Ikonkalar joyi o‘zgarmaydi. */
@Composable
private fun NavBar(current: Int, onSelect: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
) {
    Capsule(0 until tabs.lastIndex, current, onSelect)
    Capsule(tabs.lastIndex..tabs.lastIndex, current, onSelect)
}

@Composable
private fun Capsule(items: IntRange, current: Int, onSelect: (Int) -> Unit) = Row(
    Modifier.clip(CircleShape).background(Night).padding(6.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    items.forEach { i ->
        val name = tabs[i]
        val active = i == current
        Column(
            Modifier.semantics(mergeDescendants = true) { selected = active }
                .tap { onSelect(i) }.size(64.dp, 52.dp).clip(CircleShape)
                .background(if (active) Color.White else Color.Transparent),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val color = if (active) Night else Color(0xFFAEAEB2)
            Icon(painterResource(tabIcons[i]), contentDescription = null, tint = color)
            Text(name, color = color, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}
