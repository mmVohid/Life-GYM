package uz.vohid.lifegym

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.abs
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private val quotes = listOf(
    "Bugungi bitta set ham hisob.",
    "Kichik qadam ham oldinga.",
    "Kecha kuningizdan bir takror ko‘proq.",
    "Intizom kayfiyatdan kuchli.",
    "Texnika avval, vazn keyin.",
    "Dam olish ham mashqning bir qismi.",
    "Boshlaganingiz eng muhimi.",
)

@Composable
fun ProfileScreen(store: Store, onBody: () -> Unit, onSettings: () -> Unit) {
    val data = store.data
    val today = LocalDate.now()
    val muscles = remember(data.sets, data.muscles, today) { progress(data.sets, data.muscles, today) }
    val levels = muscles.mapValues { it.value.level }
    var measuring by rememberSaveable { mutableStateOf(false) }
    var showLevels by rememberSaveable { mutableStateOf(false) }

    Screen {
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Profil", Modifier.weight(1f), fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
            RoundButton(R.drawable.ic_settings, "Sozlamalar", Color.White, Ink, onSettings)
        }
        BodyCard(store, levels, onLevels = { showLevels = true }, onMeasure = { measuring = true })

        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
        val days = data.sets.filter { it.date >= monday }.map { it.date }.distinct().size
        val remaining = data.weeklyGoal - days
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Ink).padding(20.dp)) {
            Text(quotes[today.dayOfYear % quotes.size], color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(
                "Bu hafta $days/${data.weeklyGoal} mashg‘ulot. " + if (remaining > 0) "Yana $remaining ta qoldi." else "Maqsad bajarildi.",
                color = Color(0xFFAEAEB2), fontSize = 13.sp, textAlign = TextAlign.Start,
            )
        }
    }

    if (showLevels) {
        val unknown = data.sets.map { it.exercise }.distinct().count { musclesOf(it, data.muscles).isEmpty() }
        LevelSheet(muscles, unknown) { showLevels = false }
    }
    if (measuring) MeasureSheet(store, { measuring = false }) { measuring = false; onBody() }
}

@Composable
private fun LevelSheet(muscles: Map<Muscle, Progress>, unknown: Int, onDismiss: () -> Unit) = Sheet(onDismiss) {
    Column {
        Text("Umumiy Lvl ${overallLevel(muscles.mapValues { it.value.level })}", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("${Muscle.entries.size} mushak darajasining o‘rtachasi, eng kami 1", color = Muted, fontSize = 13.sp)
    }
    val list = muscles.entries.sortedByDescending { it.value.points }
    Group {
        if (list.isEmpty()) Line("Hali daraja yo‘q. 1-daraja uchun 5 set.")
        list.forEachIndexed { i, (muscle, p) ->
            if (i > 0) Divider()
            Column(Modifier.padding(vertical = 14.dp)) {
                Row {
                    Text(muscle.title, Modifier.weight(1f))
                    Text("${p.level}-daraja", fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(Sep)) {
                    Box(Modifier.fillMaxWidth(p.part).height(6.dp).background(if (p.dropsIn != null) Red else Ink))
                }
                Text(
                    when {
                        p.dropsIn != null -> "${p.dropsIn} kundan keyin ${p.level - 1}-darajaga tushadi"
                        p.level >= MAX_LEVEL -> "Eng yuqori daraja"
                        else -> "Keyingi darajagacha ${p.next} set"
                    },
                    color = if (p.dropsIn != null) Red else Muted, fontSize = 12.sp,
                )
            }
        }
    }
    val rest = Muscle.entries.filter { it !in muscles }
    if (list.isNotEmpty() && rest.isNotEmpty()) {
        Group { Line("Hali boshlanmagan: " + rest.joinToString { it.title }) }
    }
    if (unknown > 0) {
        Text("$unknown ta mashq mushakka bog‘lanmagan. Sozlamalarda mashqni bosib mushagini tanlang.",
            Modifier.padding(horizontal = 20.dp), color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun RoundButton(icon: Int, label: String, color: Color, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.semantics { contentDescription = label }.tap(onClick).size(48.dp).clip(CircleShape).background(color),
    contentAlignment = Alignment.Center,
) { Icon(painterResource(icon), contentDescription = null, tint = tint) }

/** Tana chizmasi: barmoq bilan yon tomonga surilsa aylanadi. */
@Composable
private fun BodyCard(store: Store, levels: Map<Muscle, Int>, onLevels: () -> Unit, onMeasure: () -> Unit) {
    val data = store.data
    val shape = shapeOf({ latest(data.measures, it) }, data.height)
    val goalShape = if (data.showGoal && data.goals.isNotEmpty()) {
        shapeOf({ it.goalIn(data) ?: latest(data.measures, it) }, data.height)
    } else null
    var turns by rememberSaveable { mutableIntStateOf(0) }
    val angle by animateFloatAsState(turns * 180f, tween(500), label = "turn")
    val turned = ((angle % 360f) + 360f) % 360f
    val back = turned > 90f && turned < 270f
    var dragged by remember { mutableFloatStateOf(0f) }
    val weight = latest(data.measures, Metric.VAZN)?.let { "${num(it)} kg" } ?: "— kg"
    val height = if (data.height > 0) "${data.height} sm" else "— sm"

    Box(
        Modifier.fillMaxWidth().height(460.dp).clip(RoundedCornerShape(24.dp)).background(Color.White)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (abs(dragged) > 40.dp.toPx()) turns += if (dragged > 0) 1 else -1 },
                ) { _, amount -> dragged += amount }
            }
            .padding(8.dp),
    ) {
        BodyFigure(
            levels,
            Modifier.fillMaxSize().padding(top = 16.dp, bottom = 48.dp)
                // Ekran o‘quvchi uchun surish o‘rniga amal.
                .semantics { onClick("Aylantirish") { turns++; true } }
                .graphicsLayer {
                    rotationY = if (back) turned - 180f else if (turned >= 270f) turned - 360f else turned
                    cameraDistance = 14f * density
                },
            backSide = back, shape = shape, goal = goalShape,
        )
        TextLink("Lvl ${overallLevel(levels)} ›", Ink, 16, Modifier.align(Alignment.TopStart).padding(horizontal = 12.dp), onLevels)
        Box(
            Modifier.align(Alignment.TopEnd).semantics { contentDescription = "O‘lchovlar" }.tap(onMeasure).size(48.dp),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_ruler), contentDescription = null, tint = Ink) }
        Text(
            "$weight  ·  $height",
            Modifier.align(Alignment.BottomCenter).tap(onMeasure).padding(12.dp), fontWeight = FontWeight.SemiBold,
        )
    }
}
