package uz.vohid.lifegym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent {
            MaterialTheme(darkColorScheme(primary = Green, onPrimary = Color.Black, background = Color.Black, surface = Card)) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) { App(store) }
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

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        Box(Modifier.weight(1f)) {
            val key = screen.ifEmpty { tabs[tab] }
            holder.SaveableStateProvider(key) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        screen == "settings" -> SettingsScreen(store) { screen = "" }
                        screen == "workout" -> WorkoutScreen(store, selectedDay, exercise, { exercise = it }) { screen = "" }
                        tab == 0 -> HomeScreen(store, selectedDay, { day = it }, { screen = "settings" }) {
                            exercise = it
                            screen = "workout"
                        }
                        tab == 1 -> CalendarScreen(store)
                        tab == 2 -> ProgressScreen(store)
                        else -> BodyScreen(store)
                    }
                }
            }
        }
        if (screen == "") {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(28.dp)).background(Card).padding(4.dp)) {
                tabs.forEachIndexed { i, name ->
                    TextButton(
                        { tab = i }, Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = if (i == tab) Card2 else Color.Transparent,
                            contentColor = if (i == tab) Color.White else Muted,
                        ),
                        contentPadding = PaddingValues(0.dp),
                    ) { Text(name, fontSize = 13.sp, maxLines = 1) }
                }
            }
        }
    }
}
