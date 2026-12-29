@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package uz.vohid.lifegym

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.animateContentSize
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
        if (screen == "") NavBar(tab) { tab = it }
    }
}

private val tabIcons = listOf(R.drawable.nav_home, R.drawable.nav_calendar, R.drawable.nav_progress, R.drawable.nav_body)

/** Qora kapsula: faqat tanlangan bo‘limning nomi ko‘rinadi. */
@Composable
private fun ColumnScope.NavBar(current: Int, onSelect: (Int) -> Unit) = Row(
    Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 8.dp)
        .clip(CircleShape).background(Ink).padding(8.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    tabs.forEachIndexed { i, name ->
        val active = i == current
        Row(
            Modifier.semantics { contentDescription = name; this.selected = active }
                .tap { onSelect(i) }.height(52.dp).widthIn(min = 52.dp).clip(CircleShape)
                .background(if (active) Color.White else Color.Transparent)
                .animateContentSize(tween(220)).padding(horizontal = if (active) 18.dp else 0.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(tabIcons[i]), contentDescription = null, tint = if (active) Ink else Color(0xFFAEAEB2))
            if (active) Text(name, Modifier.padding(start = 8.dp), color = Ink, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
