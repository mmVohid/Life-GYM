package uz.vohid.lifegym

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
private val weekdays = listOf("Dushanba", "Seshanba", "Chorshanba", "Payshanba", "Juma", "Shanba", "Yakshanba")

private fun pretty(date: String): String = LocalDate.parse(date).let { "${it.dayOfMonth}-${months[it.monthValue - 1].lowercase()} ${it.year}" }
private fun today() = LocalDate.now().toString()

/** Bugun boshlangan kun, bo‘lmasa oxirgi mashqdan keyingisi. */
fun suggestedDay(data: Data): Int {
    val last = data.sets.maxByOrNull { it.date } ?: return 0
    val index = data.plan.indexOfFirst { last.exercise in it.exercises }
    if (index < 0) return 0
    return if (last.date == today()) index else (index + 1) % data.plan.size
}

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
        Segmented(List(data.plan.size) { "${it + 1}-kun" }, day, onDay)
        Group {
            if (plan.exercises.isEmpty()) Line("Mashq yo‘q. Profil sozlamalarida qo‘shing.")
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
                .size(56.dp).clip(CircleShape).background(Color.White),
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

private fun String.toNumber() = replace(',', '.').toDoubleOrNull()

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
                Line("Dam olish", "%02d:%02d".format(left / 60, left % 60), Ink)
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
        if (position >= 0 && position < list.lastIndex) BigButton("Keyingi mashq", Color.White, Ink) { onExercise(list[position + 1]) }
        else BigButton("Tugatish", Color.White, Ink, onDone)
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
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(10.dp)) {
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
                                ) { Text("$n", color = if (date in trained) Color.White else Ink, fontSize = 15.sp) }
                            }
                        }
                    }
                }
            }
        }
        Group { Line("Shu oyda", "${trained.count { it.startsWith(monthText) }} mashg‘ulot") }
        Caption(pretty(selected))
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
fun ProgressScreen(store: Store) {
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

@Composable
fun BodyScreen(store: Store, onBack: () -> Unit) {
    val list = store.data.measures.sortedBy { it.date }
    val last = list.lastOrNull()
    val before = list.getOrNull(list.size - 2)
    var adding by rememberSaveable { mutableStateOf(false) }
    val weights = list.filter { it.weight > 0 }

    Screen(bottom = { BigButton("Yangi o‘lchov") { adding = true } }) {
        TextLink("‹ Orqaga") { onBack() }
        Title(last?.let { "Oxirgi o‘lchov: ${pretty(it.date)}" } ?: "Hali o‘lchov yo‘q", "Tana")
        Group {
            Field("Bo‘y, sm", store.data.height.takeIf { it > 0 }?.toString() ?: "", KeyboardType.Number) { text ->
                store.update { it.copy(height = text.filter(Char::isDigit).take(3).toIntOrNull() ?: 0) }
            }
            Divider()
            Field("Yosh", store.data.age.takeIf { it > 0 }?.toString() ?: "", KeyboardType.Number) { text ->
                store.update { it.copy(age = text.filter(Char::isDigit).take(2).toIntOrNull() ?: 0) }
            }
        }
        BigNumber("Vazn", weights.lastOrNull()?.let { "${num(it.weight)} kg" } ?: "—", weights.map { it.weight })
        Group {
            listOf<Pair<String, (Measure) -> Double>>("Ko‘krak" to { it.chest }, "Bel" to { it.waist }, "Biceps" to { it.biceps }, "Son" to { it.thigh })
                .forEachIndexed { i, (label, get) ->
                    if (i > 0) Divider()
                    val v = last?.let(get) ?: 0.0
                    val old = before?.let(get) ?: 0.0
                    val diff = if (v > 0 && old > 0) Math.round((v - old) * 10) / 10.0 else 0.0
                    val extra = if (diff == 0.0) "" else "  (${if (diff > 0) "+" else ""}${num(diff)})"
                    Line(label, if (v > 0) "${num(v)} sm$extra" else "—")
                }
        }
    }

    if (adding) {
        val labels = listOf("Vazn, kg", "Ko‘krak, sm", "Bel, sm", "Biceps, sm", "Son, sm")
        val old = listOf(last?.weight, last?.chest, last?.waist, last?.biceps, last?.thigh)
        val values = remember { old.map { mutableStateOf(it?.takeIf { v -> v > 0 }?.let(::num) ?: "") } }
        Sheet({ adding = false }) {
            Text("Bugungi o‘lchov", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Group {
                labels.forEachIndexed { i, label ->
                    if (i > 0) Divider()
                    Field(label, values[i].value, KeyboardType.Decimal) { values[i].value = it.take(6) }
                }
            }
            BigButton("Saqlash") {
                val v = values.map { it.value.toNumber()?.coerceAtLeast(0.0) ?: 0.0 }
                if (v.any { it > 0 }) store.update { d ->
                    d.copy(measures = d.measures.filter { it.date != today() } + Measure(today(), v[0], v[1], v[2], v[3], v[4]))
                }
                adding = false
            }
        }
    }
}

@Composable
private fun NumberRow(label: String, value: String, minus: () -> Unit, plus: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        TextLink("−", Ink, 22) { minus() }
        Text(value, Modifier.widthIn(min = 56.dp), textAlign = TextAlign.Center, color = Muted)
        TextLink("+", Ink, 22) { plus() }
    }

@Composable
fun SettingsScreen(store: Store, onBack: () -> Unit) {
    val data = store.data
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Data?>(null) }
    var editDay by rememberSaveable { mutableIntStateOf(0) }
    var newName by rememberSaveable { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf("") }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(store.data.toJson().toByteArray()) }
        }.onSuccess { toast("Nusxa saqlandi") }.onFailure { toast("Saqlab bo‘lmadi") }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            parseData(context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() })
        }.onSuccess { pending = it }.onFailure { toast("Bu Life nusxasi emas") }
    }

    val index = editDay.coerceIn(data.plan.indices)
    fun changeDay(change: (Day) -> Day) = store.update { d -> d.copy(plan = d.plan.mapIndexed { i, x -> if (i == index) change(x) else x }) }

    Screen {
        TextLink("‹ Orqaga") { onBack() }
        Title("Ma’lumotlar telefonda saqlanadi", "Sozlamalar")
        Group {
            NumberRow("Dam olish", "${data.restSeconds} s",
                { store.update { it.copy(restSeconds = (it.restSeconds - 15).coerceAtLeast(15)) } },
                { store.update { it.copy(restSeconds = (it.restSeconds + 15).coerceAtMost(600)) } })
            Divider()
            NumberRow("Haftalik maqsad", "${data.weeklyGoal} kun",
                { store.update { it.copy(weeklyGoal = (it.weeklyGoal - 1).coerceAtLeast(1)) } },
                { store.update { it.copy(weeklyGoal = (it.weeklyGoal + 1).coerceAtMost(7)) } })
            Divider()
            Toggle("Taymer tovushi", data.sound) { on -> store.update { it.copy(sound = on) } }
            Divider()
            Toggle("Tebranish", data.vibrate) { on -> store.update { it.copy(vibrate = on) } }
        }

        Caption("Mashg‘ulot rejasi · ${data.plan[index].name}")
        Segmented(List(data.plan.size) { "${it + 1}-kun" }, index) { editDay = it }
        Group {
            data.plan[index].exercises.forEach { name ->
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).tap { picking = name }.padding(vertical = 8.dp)) {
                        Text(name)
                        val muscle = musclesOf(name, data.muscles).maxByOrNull { it.value }?.key
                        Text(muscle?.title ?: "Mushak tanlang ›", color = if (muscle == null) Red else Muted, fontSize = 12.sp)
                    }
                    TextLink("O‘chirish", Red) { changeDay { it.copy(exercises = it.exercises - name) } }
                }
                Divider()
            }
            Field("Yangi mashq", newName) { newName = it.take(40) }
            if (newName.isNotBlank()) {
                Divider()
                Line("Qo‘shish", "+", Ink) {
                    val name = newName.trim()
                    if (name !in data.plan[index].exercises) changeDay { it.copy(exercises = it.exercises + name) }
                    if (musclesOf(name, data.muscles).isEmpty()) picking = name
                    newName = ""
                }
            }
        }

        Caption("Zaxira nusxa")
        BigButton("Eksport qilish") { export.launch("life-${today()}.json") }
        BigButton("Fayldan tiklash", Color.White, Ink) { import.launch(arrayOf("*/*")) }
    }

    if (picking.isNotEmpty()) Sheet({ picking = "" }) {
        Text("$picking: qaysi mushak?", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Group {
            Muscle.entries.forEachIndexed { i, muscle ->
                if (i > 0) Divider()
                Line(muscle.title, if (data.muscles[picking] == muscle.name) "✓" else "", Ink) {
                    val name = picking
                    store.update { it.copy(muscles = it.muscles + (name to muscle.name)) }
                    picking = ""
                }
            }
        }
    }

    pending?.let { backup ->
        Sheet({ pending = null }) {
            Text("Tiklansinmi?", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Hozirgi ma’lumotlar o‘rniga nusxadagi ${backup.sets.size} ta set va ${backup.measures.size} ta o‘lchov yoziladi.", color = Muted)
            BigButton("Tiklash") { store.update { backup }; pending = null; toast("Tiklandi") }
            BigButton("Bekor qilish", Color.White, Ink) { pending = null }
        }
    }
}
