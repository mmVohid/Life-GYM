package uz.vohid.lifegym

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.abs

private fun signed(diff: Double): String {
    val v = Math.round(diff * 10) / 10.0
    return if (v == 0.0) "0" else (if (v > 0) "+" else "−") + num(abs(v))
}

/** O‘lchovlar oynasi: faqat foydalanuvchi o‘zgartirgan maydonlar yoziladi. */
@Composable
fun MeasureSheet(store: Store, onDismiss: () -> Unit, onHistory: () -> Unit) {
    val data = store.data
    var tab by remember { mutableIntStateOf(0) }
    var opened by remember { mutableStateOf(emptySet<Size>()) }
    fun toggle(size: Size) { opened = if (size in opened) opened - size else opened + size }
    var goals by remember {
        mutableStateOf(Metric.entries.drop(1).associateWith { data.goals[it.name]?.let(::num) ?: "" })
    }
    val initial = remember {
        Metric.entries.associateWith { metric -> latest(data.measures, metric)?.let(::num) ?: "" }
    }
    var values by remember { mutableStateOf(initial) }
    var touched by remember { mutableStateOf(emptySet<Metric>()) }
    var height by remember { mutableStateOf(data.height.takeIf { it > 0 }?.toString() ?: "") }

    @Composable
    fun field(metric: Metric, label: String) =
        Field(
            label, values.getValue(metric), KeyboardType.Decimal, "kiriting",
            note = if (metric in touched && metric.isWrong(values.getValue(metric))) metric.hint else "", error = true,
        ) {
            values = values + (metric to it.take(6))
            touched = touched + metric
        }

    Sheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("O‘lchovlar", Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            TextLink("Tarix ›") { onHistory() }
        }
        Segmented(listOf("Hozirgi", "Maqsad"), tab) { tab = it }
        if (tab == 0) {
        Caption("Asosiy")
        Group {
            field(Metric.VAZN, "Vazn, kg")
            Divider()
            val wrongHeight = height.isNotBlank() && height.toIntOrNull()?.let { it in heightRange } != true
            Field(
                "Bo‘y, sm", height, KeyboardType.Number, "kiriting",
                note = if (wrongHeight) "${heightRange.first}–${heightRange.last} oralig‘ida" else "", error = true,
            ) { height = it.filter(Char::isDigit).take(3) }
        }
        Size.entries.forEach { size ->
            val items = Metric.entries.filter { it.size == size }
            val filled = items.count { values.getValue(it).isNotBlank() }
            val wrong = items.any { it in touched && it.isWrong(values.getValue(it)) }
            // Xato qiymatli bo‘lim yopilib qolmaydi.
            Accordion("${size.title} mushaklar", "$filled/${items.size}", size in opened || wrong, { toggle(size) }) {
                items.forEachIndexed { i, metric ->
                    if (i > 0) Divider()
                    field(metric, "${metric.title}, sm")
                }
            }
        }
        } else {
            Size.entries.forEach { size ->
            val items = goals.keys.filter { it.size == size }
            val filled = items.count { goals.getValue(it).isNotBlank() }
            val invalid = items.any { it.isWrong(goals.getValue(it)) }
            Accordion("${size.title} mushaklar", "$filled/${items.size}", size in opened || invalid, { toggle(size) }) {
                items.forEachIndexed { i, metric ->
                    if (i > 0) Divider()
                    val now = values.getValue(metric).toNumber()?.takeIf { it > 0 }
                    val goal = goals.getValue(metric).toNumber()?.takeIf { it > 0 }
                    val wrong = metric.isWrong(goals.getValue(metric))
                    val note = when {
                        wrong -> metric.hint
                        now == null -> ""
                        goal == null -> "Hozir ${num(now)}"
                        goal == now -> "Hozir ${num(now)} · maqsadda"
                        else -> "Hozir ${num(now)} · yana ${signed(goal - now)}"
                    }
                    Field("${metric.title}, sm", goals.getValue(metric), KeyboardType.Decimal, "kiriting", note, wrong) {
                        goals = goals + (metric to it.take(6))
                    }
                }
            }
            }
            Group { Toggle("Konturni ko‘rsatish", data.showGoal) { on -> store.update { it.copy(showGoal = on) } } }
            Text("Bo‘sh qolgan o‘lcham hozirgidek chiziladi.", Modifier.padding(horizontal = 20.dp), color = Muted, fontSize = 13.sp)
        }
        val wrongHeight = height.isNotBlank() && height.toIntOrNull()?.let { it in heightRange } != true
        val problem = when {
            wrongHeight || touched.any { it.isWrong(values.getValue(it)) } -> "Hozirgi bo‘limida noto‘g‘ri qiymat bor"
            goals.any { (metric, text) -> metric.isWrong(text) } -> "Maqsad bo‘limida noto‘g‘ri qiymat bor"
            else -> null
        }
        if (problem != null) Text(problem, Modifier.padding(horizontal = 20.dp), color = Red, fontSize = 13.sp)
        BigButton("Saqlash", if (problem == null) Ink else Sep, if (problem == null) Color.White else Muted) {
            if (problem != null) return@BigButton
            val changed = touched.mapNotNull { metric ->
                values.getValue(metric).toNumber()?.takeIf { it > 0 }?.let { metric to it }
            }.toMap()
            store.update {
                it.copy(
                    measures = record(it.measures, LocalDate.now().toString(), changed),
                    height = height.toIntOrNull() ?: 0,
                    goals = goals.mapNotNull { (metric, text) ->
                        text.toNumber()?.takeIf { v -> v > 0 }?.let { v -> metric.name to v }
                    }.toMap(),
                )
            }
            onDismiss()
        }
    }
}

@Composable
private fun SheetTitle(title: String, sub: String) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Text(sub, color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
}

@Composable
fun HistoryScreen(store: Store, onBack: () -> Unit) {
    var metricIndex by rememberSaveable { mutableIntStateOf(0) }
    var period by rememberSaveable { mutableIntStateOf(1) }
    var date by rememberSaveable { mutableStateOf("") }
    // 0 – menyu, 1 – tahrirlash, 2 – o‘chirish
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf("") }

    val metric = Metric.entries[metricIndex]
    val all = history(store.data.measures, metric)
    val from = LocalDate.now().minusMonths(listOf(1L, 3L, 12L)[period]).toString()
    val shown = all.filter { it.first >= from }

    Screen {
        TextLink("‹ Orqaga") { onBack() }
        Title("O‘lchovlar", "Tarix")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric.entries.forEachIndexed { i, item ->
                Box(
                    Modifier.tap { metricIndex = i }.height(40.dp).clip(CircleShape)
                        .background(if (i == metricIndex) Ink else Color.White).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(item.title, color = if (i == metricIndex) Color.White else Muted, fontSize = 13.sp) }
            }
        }
        Segmented(listOf("1 oy", "3 oy", "1 yil"), period) { period = it }
        Group {
            Column(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
                Text("Hozirgi qiymat", color = Muted, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(all.lastOrNull()?.let { "${num(it.second)} ${metric.unit}" } ?: "—", Modifier.weight(1f),
                        fontSize = 44.sp, fontWeight = FontWeight.ExtraLight)
                    if (shown.size > 1) {
                        Text("${listOf("1 oyda", "3 oyda", "1 yilda")[period]} ${signed(shown.last().second - shown.first().second)} ${metric.unit}",
                            Modifier.padding(bottom = 10.dp), color = Muted, fontSize = 13.sp)
                    }
                }
                Chart(shown.map { it.second })
            }
        }
        Caption("Yozuvlar")
        Group {
            if (shown.isEmpty()) Line("Bu davrda yozuv yo‘q")
            shown.indices.reversed().forEach { i ->
                val (day, value) = shown[i]
                if (i < shown.lastIndex) Divider()
                Row(
                    Modifier.fillMaxWidth().tap { date = day; mode = 0 }.heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(pretty(day), Modifier.weight(1f))
                    Text(if (i > 0) signed(value - shown[i - 1].second) else "", color = Muted, fontSize = 13.sp)
                    Text("${num(value)} ${metric.unit}", Modifier.padding(start = 12.dp), fontWeight = FontWeight.SemiBold)
                    Text("⋯", Modifier.padding(start = 12.dp), color = Muted, fontSize = 20.sp)
                }
            }
        }
    }

    val value = all.firstOrNull { it.first == date }?.second
    if (value != null) {
        fun save(v: Double) {
            store.update { it.copy(measures = record(it.measures, date, mapOf(metric to v))) }
            date = ""
        }
        Sheet({ date = "" }) {
            when (mode) {
                0 -> {
                    SheetTitle(pretty(date), "${metric.title} · ${num(value)} ${metric.unit}")
                    BigButton("Tahrirlash", Color.White, Ink) { text = num(value); mode = 1 }
                    BigButton("O‘chirish", Color.White, Red) { mode = 2 }
                    BigButton("Bekor qilish", Sep, Ink) { date = "" }
                }
                1 -> {
                    SheetTitle("Tahrirlash", pretty(date))
                    Group {
                        Field(
                            "${metric.title}, ${metric.unit}", text, KeyboardType.Decimal,
                            note = if (metric.isWrong(text)) metric.hint else "", error = true,
                        ) { text = it.take(6) }
                    }
                    BigButton("Saqlash") { text.toNumber()?.takeIf { metric.accepts(it) }?.let(::save) }
                }
                else -> {
                    SheetTitle("O‘chirilsinmi?", "${pretty(date)}: ${metric.title.lowercase()} yozuvi o‘chadi")
                    BigButton("O‘chirish", Red) { save(0.0) }
                    BigButton("Bekor qilish", Color.White, Ink) { date = "" }
                }
            }
        }
    }
}
