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
private fun Value(label: String, value: Double?, unit: String, end: Boolean = false, goal: Double? = null) =
    Column(horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value?.takeIf { it > 0 }?.let { "${num(it)} $unit" } ?: "—", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (goal != null) Text("→ ${num(goal)} $unit", color = Muted, fontSize = 12.sp)
    }

@Composable
fun ProfileScreen(store: Store, onBody: () -> Unit, onSettings: () -> Unit) {
    val data = store.data
    val today = LocalDate.now()
    val muscles = remember(data.sets, data.muscles, today) { progress(data.sets, data.muscles, today) }
    val levels = muscles.mapValues { it.value.level }
    var measuring by rememberSaveable { mutableStateOf(false) }
    var goalTab by rememberSaveable { mutableStateOf(false) }
    var showGoal by rememberSaveable { mutableStateOf(false) }
    var showLevels by rememberSaveable { mutableStateOf(false) }

    Screen {
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Profil", Modifier.weight(1f), fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
            RoundButton(R.drawable.ic_settings, "Sozlamalar", Color.White, Ink, onSettings)
        }
        BodyCard(
            store, levels, showGoal && data.goals.isNotEmpty(),
            onLevels = { showLevels = true },
            // Maqsad hali yo‘q bo‘lsa, tugma uni kiritishni ochadi.
            onGoal = { if (data.goals.isEmpty()) { showGoal = true; goalTab = true; measuring = true } else showGoal = !showGoal },
            onMeasure = { goalTab = false; measuring = true },
        )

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
    if (measuring) MeasureSheet(store, goalTab, { measuring = false }) { measuring = false; onBody() }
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

/** Tana chizmasi: tugma yoki gorizontal surish bilan aylanadi. */
@Composable
private fun BodyCard(
    store: Store, levels: Map<Muscle, Int>, showGoal: Boolean,
    onLevels: () -> Unit, onGoal: () -> Unit, onMeasure: () -> Unit,
) {
    val data = store.data
    fun goalOf(metric: Metric) = if (showGoal) data.goals[metric.name] else null
    val shape = shapeOf({ latest(data.measures, it) }, data.height)
    val goalShape = if (showGoal) shapeOf({ data.goals[it.name] ?: latest(data.measures, it) }, data.height) else null
    var turns by rememberSaveable { mutableIntStateOf(0) }
    val angle by animateFloatAsState(turns * 180f, tween(500), label = "turn")
    val turned = ((angle % 360f) + 360f) % 360f
    val back = turned > 90f && turned < 270f
    var dragged by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(24.dp)).background(Color.White)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (abs(dragged) > 40.dp.toPx()) turns += if (dragged > 0) 1 else -1 },
                ) { _, amount -> dragged += amount }
            }
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(32.dp)) {
                Value("Ko‘krak", latest(data.measures, Metric.KOKRAK), "sm", goal = goalOf(Metric.KOKRAK))
                Value("Bel", latest(data.measures, Metric.BEL), "sm", goal = goalOf(Metric.BEL))
                Value("Son", latest(data.measures, Metric.SON), "sm", goal = goalOf(Metric.SON))
            }
            BodyFigure(
                levels,
                Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp).graphicsLayer {
                    rotationY = if (back) turned - 180f else if (turned >= 270f) turned - 360f else turned
                    cameraDistance = 14f * density
                },
                backSide = back, shape = shape, goal = goalShape,
            )
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(32.dp)) {
                Value("Vazn", latest(data.measures, Metric.VAZN), "kg", true)
                Value("Biceps", latest(data.measures, Metric.BICEPS), "sm", true, goalOf(Metric.BICEPS))
                Value("Bo‘y", data.height.toDouble(), "sm", true)
            }
        }
        Row(
            Modifier.align(Alignment.TopStart).tap(onLevels).height(48.dp).clip(CircleShape).background(Ink)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Lvl ${overallLevel(levels)}", color = Color.White, fontWeight = FontWeight.Bold)
            Text("›", Modifier.padding(start = 8.dp), color = Color(0xFFAEAEB2))
        }
        RoundButton(R.drawable.ic_ruler, "O‘lchovlarni kiritish", Bg, Ink, onMeasure, Modifier.align(Alignment.TopEnd))
        RoundButton(
            R.drawable.ic_target, "Maqsadni ko‘rsatish", if (showGoal) Ink else Bg, if (showGoal) Color.White else Ink,
            onGoal, Modifier.align(Alignment.TopEnd).padding(top = 56.dp),
        )
        RoundButton(R.drawable.ic_rotate, "Tanani aylantirish", Ink, Color.White, { turns++ }, Modifier.align(Alignment.BottomEnd))
        Text(if (back) "Orqa" else "Oldi", Modifier.align(Alignment.BottomStart).padding(8.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
