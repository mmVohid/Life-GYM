package uz.vohid.lifegym

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

private val months = listOf("Yanvar", "Fevral", "Mart", "Aprel", "May", "Iyun", "Iyul", "Avgust", "Sentabr", "Oktabr", "Noyabr", "Dekabr")
val weekdays = listOf("Dushanba", "Seshanba", "Chorshanba", "Payshanba", "Juma", "Shanba", "Yakshanba")

fun pretty(date: String): String = LocalDate.parse(date).let { "${it.dayOfMonth}-${months[it.monthValue - 1].lowercase()} ${it.year}" }
fun today() = LocalDate.now().toString()

/** Reja hafta kunlariga bog‘langan: 0 – Dushanba. */
fun todayIndex() = LocalDate.now().dayOfWeek.value - 1

val dayLabels = listOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya")

@Composable
private fun Stat(value: String, label: String) = Column {
    Text(value, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
    Text(label, color = Muted, fontSize = 13.sp)
}

@Composable
fun HomeScreen(store: Store, day: Int, onDay: (Int) -> Unit, onExercise: (String) -> Unit) {
    val data = store.data
    val now = LocalDate.now()
    val monday = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
    val todaySets = data.sets.filter { it.date == today() }
    val week = data.sets.filter { it.date >= monday }
    val plan = data.plan[day]
    val done = plan.exercises.count { name -> todaySets.any { it.exercise == name } }
    val next = plan.exercises.firstOrNull { name -> todaySets.none { it.exercise == name } } ?: plan.exercises.firstOrNull()

    Screen(bottom = { if (next != null) BigButton(if (todaySets.isEmpty()) "Boshlash" else "Davom etish") { onExercise(next) } }) {
        Title("${weekdays[now.dayOfWeek.value - 1]}, ${now.dayOfMonth}-${months[now.monthValue - 1].lowercase()}", plan.name)
        Segmented(dayLabels, day, todayIndex(), week.map { LocalDate.parse(it.date).dayOfWeek.value - 1 }.toSet(), onDay)
        Group {
            if (plan.exercises.isEmpty()) Line("Dam olish kuni. Mashqni rejadan qo‘shsa bo‘ladi.")
            plan.exercises.forEachIndexed { i, name ->
                if (i > 0) Divider()
                val n = todaySets.count { it.exercise == name }
                Line(name, if (n == 0) "›" else "$n set ✓") { onExercise(name) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("${todaySets.size}", "bugungi set")
            Stat("$done/${plan.exercises.size}", "mashq")
            Stat("${week.map { it.date }.distinct().size}/${data.weeklyGoal}", "hafta, kun")
        }
        Group { Line("Haftalik hajm", "${num(week.sumOf { it.weight * it.reps })} kg") }
    }
}

@Composable
private fun Stepper(label: String, value: String, minus: () -> Unit, plus: () -> Unit, onType: (String) -> Unit, decimal: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun round(sign: String, what: String, onClick: () -> Unit) = Box(
            Modifier.semantics { contentDescription = "$label: $what" }.tap(onClick)
                .size(56.dp).clip(CircleShape).background(Surface),
            contentAlignment = Alignment.Center,
        ) { Text(sign, fontSize = 26.sp) }
        round("−", "kamaytirish", minus)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicTextField(
                value, onType, Modifier.fillMaxWidth(),
                textStyle = LocalTextStyle.current.copy(fontSize = 80.sp, fontWeight = FontWeight.ExtraLight,
                    letterSpacing = (-3).sp, textAlign = TextAlign.Center),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
                cursorBrush = SolidColor(Ink),
            )
            Text(label, color = Muted, fontSize = 13.sp)
        }
        round("+", "oshirish", plus)
    }
}

fun String.toNumber() = replace(',', '.').toDoubleOrNull()

@Composable
fun WorkoutScreen(store: Store, day: Int, exercise: String, onExercise: (String) -> Unit, onDone: () -> Unit) {
    val data = store.data
    val list = data.plan[day].exercises
    val mine = data.sets.filter { it.exercise == exercise }
    val todayMine = mine.filter { it.date == today() }
    val previous = mine.filter { it.date < today() }.maxByOrNull { it.date }
    val last = todayMine.lastOrNull() ?: previous
    var weight by rememberSaveable(exercise) { mutableStateOf(num(last?.weight ?: 20.0)) }
    var reps by rememberSaveable(exercise) { mutableStateOf((last?.reps ?: 10).toString()) }
    var restEnd by rememberSaveable { mutableLongStateOf(0L) }
    var left by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val view = LocalView.current

    // Dam olish paytida ekran o‘chmasin.
    DisposableEffect(left > 0) {
        view.keepScreenOn = left > 0
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(restEnd) {
        if (restEnd <= SystemClock.elapsedRealtime()) {
            left = 0
            return@LaunchedEffect
        }
        while (SystemClock.elapsedRealtime() < restEnd) {
            left = ((restEnd - SystemClock.elapsedRealtime() + 999) / 1000).toInt()
            delay(200)
        }
        left = 0
        restEnd = 0
        if (store.data.vibrate) {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(600, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        if (store.data.sound) {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
            try {
                tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
                delay(600)
            } finally {
                tone.release()
            }
        }
    }

    val position = list.indexOf(exercise)
    Screen(bottom = {
        if (left > 0) {
            Group {
                Line("Setlar orasi", "%02d:%02d".format(left / 60, left % 60), Ink)
                val part = (left.toFloat() / data.restSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Sep)) {
                    Box(Modifier.fillMaxWidth(part).height(4.dp).background(Ink))
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextLink("O‘tkazib yuborish") { restEnd = 0; left = 0 }
                }
            }
        }
        BigButton("Saqlash") {
            val w = weight.toNumber()
            val r = reps.toIntOrNull()
            if (w == null || w < 0 || r == null || r <= 0) {
                Toast.makeText(context, "Vazn va takrorni to‘g‘ri kiriting", Toast.LENGTH_SHORT).show()
            } else {
                store.update { it.copy(sets = it.sets + SetLog(today(), exercise, w, r)) }
                restEnd = SystemClock.elapsedRealtime() + data.restSeconds * 1000L
            }
        }
        if (position >= 0 && position < list.lastIndex) BigButton("Keyingi mashq", Surface, Ink) { onExercise(list[position + 1]) }
        else BigButton("Tugatish", Surface, Ink, onDone)
    }) {
        TextLink("‹ Orqaga") { onDone() }
        Title(
            "${todayMine.size + 1}-set" + (previous?.let { " · O‘tgan safar ${num(it.weight)} kg × ${it.reps}" } ?: ""),
            exercise,
        )
        Stepper("kg", weight,
            { weight = num(((weight.toNumber() ?: 0.0) - 2.5).coerceAtLeast(0.0)) },
            { weight = num((weight.toNumber() ?: 0.0) + 2.5) },
            { weight = it.take(6) }, true)
        Stepper("takror", reps,
            { reps = ((reps.toIntOrNull() ?: 1) - 1).coerceAtLeast(1).toString() },
            { reps = ((reps.toIntOrNull() ?: 0) + 1).toString() },
            { reps = it.take(3) }, false)
        if (todayMine.isNotEmpty()) {
            Group {
                todayMine.forEachIndexed { i, s ->
                    if (i > 0) Divider()
                    Line("${i + 1}-set", "${num(s.weight)} × ${s.reps}")
                }
            }
            TextLink("Oxirgi setni o‘chirish", Red) {
                store.update { d -> d.copy(sets = d.sets.toMutableList().apply { removeAt(lastIndexOf(todayMine.last())) }) }
            }
        }
    }
}

@Composable
fun CalendarScreen(store: Store) {
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selected by rememberSaveable { mutableStateOf(today()) }
    val month = YearMonth.parse(monthText)
    val trained = store.data.sets.map { it.date }.toSet()

    Screen {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Title(month.year.toString(), months[month.monthValue - 1]) }
            TextLink("‹", Ink, 32) { monthText = month.minusMonths(1).toString() }
            TextLink("›", Ink, 32) { monthText = month.plusMonths(1).toString() }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Surface).padding(10.dp)) {
            Row(Modifier.padding(vertical = 8.dp)) {
                listOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya").forEach { Text(it, Modifier.weight(1f), color = Muted, textAlign = TextAlign.Center, fontSize = 12.sp) }
            }
            val cells = List(month.atDay(1).dayOfWeek.value - 1) { 0 } + (1..month.lengthOfMonth())
            cells.chunked(7).forEach { week ->
                Row {
                    for (i in 0 until 7) {
                        val n = week.getOrElse(i) { 0 }
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                            if (n > 0) {
                                val date = month.atDay(n).toString()
                                Box(
                                    Modifier.fillMaxSize().tap { selected = date }.clip(CircleShape)
                                        .background(if (date in trained) Ink else Color.Transparent)
                                        .border(1.5.dp, if (date == selected) Ink else Color.Transparent, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) { Text("$n", color = if (date in trained) OnInk else Ink, fontSize = 15.sp) }
                            }
                        }
                    }
                }
            }
        }
        Group { Line("Shu oyda", "${trained.count { it.startsWith(monthText) }} mashg‘ulot") }
        val weekday = LocalDate.parse(selected).dayOfWeek.value - 1
        Caption("${pretty(selected)} · ${weekdays[weekday]}: ${store.data.plan[weekday].name}")
        val sets = store.data.sets.filter { it.date == selected }
        Group {
            if (sets.isEmpty()) Line("Bu kuni yozuv yo‘q")
            sets.groupBy { it.exercise }.entries.forEachIndexed { i, (name, list) ->
                if (i > 0) Divider()
                Line(name, list.joinToString("\n") { "${num(it.weight)} kg × ${it.reps}" })
            }
        }
    }
}

@Composable
private fun BigNumber(label: String, value: String, points: List<Double>) = Group {
    Column(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
        Text(label, color = Muted, fontSize = 13.sp)
        Text(value, fontSize = 44.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (-1).sp)
        Chart(points)
    }
}

@Composable
fun ProgressScreen(store: Store, onStart: () -> Unit) {
    val sets = store.data.sets
    val names = sets.map { it.exercise }.distinct()
    var chosen by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    val name = if (chosen in names) chosen else names.firstOrNull()

    Screen {
        Title("Natijalar", "Progress")
        if (name == null) {
            Group { Line("Hali yozuv yo‘q. Birinchi setni saqlang.") }
            BigButton("Birinchi mashqni boshlash", onClick = onStart)
        } else {
            Group { Line(name, "O‘zgartirish ›") { menu = true } }
            Segmented(listOf("1 oy", "3 oy", "1 yil"), period) { period = it }
            val from = LocalDate.now().minusMonths(listOf(1L, 3L, 12L)[period]).toString()
            val byDay = sets.filter { it.exercise == name && it.date >= from }.groupBy { it.date }.toSortedMap().values
            val top = byDay.map { day -> day.maxOf { it.weight } }
            val volume = byDay.map { day -> day.sumOf { it.weight * it.reps } }
            BigNumber("Eng yuqori vazn", top.maxOrNull()?.let { "${num(it)} kg" } ?: "—", top)
            BigNumber("Oxirgi hajm", volume.lastOrNull()?.let { "${num(it)} kg" } ?: "—", volume)
            Caption("Rekordlar")
            Group {
                names.forEachIndexed { i, n ->
                    if (i > 0) Divider()
                    Line(n, "${num(sets.filter { it.exercise == n }.maxOf { it.weight })} kg")
                }
            }
        }
    }
    if (menu) Sheet({ menu = false }) {
        Group {
            names.forEachIndexed { i, n ->
                if (i > 0) Divider()
                Line(n, if (n == name) "✓" else "", Ink) { chosen = n; menu = false }
            }
        }
    }
}
