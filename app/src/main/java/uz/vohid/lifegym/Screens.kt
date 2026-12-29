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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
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
fun HomeScreen(store: Store, day: Int, onDay: (Int) -> Unit, onSettings: () -> Unit, onExercise: (String) -> Unit) {
    val data = store.data
    val now = LocalDate.now()
    val monday = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
    val todaySets = data.sets.filter { it.date == today() }
    val week = data.sets.filter { it.date >= monday }
    val plan = data.plan[day]
    val done = plan.exercises.count { name -> todaySets.any { it.exercise == name } }
    val setGoal = plan.exercises.size * 3
    val days = week.map { it.date }.distinct().size

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Title("${weekdays[now.dayOfWeek.value - 1]}, ${now.dayOfMonth}-${months[now.monthValue - 1].lowercase()}", "Life")
        }
        TextButton(onSettings) { Text("Sozlamalar", color = Muted) }
    }
    Box22 {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Rings(
                listOf(
                    todaySets.size.toFloat() / setGoal.coerceAtLeast(1) to Pink,
                    done.toFloat() / plan.exercises.size.coerceAtLeast(1) to Green,
                    days.toFloat() / data.weeklyGoal to Blue,
                ),
                Modifier.size(140.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${todaySets.size}/$setGoal set", color = Pink, fontWeight = FontWeight.SemiBold)
                Text("$done/${plan.exercises.size} mashq", color = Green, fontWeight = FontWeight.SemiBold)
                Text("$days/${data.weeklyGoal} kun", color = Blue, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Chips(List(data.plan.size) { "${it + 1}-kun" }, day, onDay)
    Box22 {
        Text(plan.name.uppercase(), color = Muted, fontSize = 13.sp)
        if (plan.exercises.isEmpty()) Text("Mashq yo‘q. Sozlamalardan qo‘shing.", color = Muted)
        plan.exercises.forEach { name ->
            val n = todaySets.count { it.exercise == name }
            Line(name, if (n == 0) "›" else "$n set ✓", if (n == 0) Muted else Green) { onExercise(name) }
        }
    }
    Box22 { Line("Haftalik hajm", "${num(week.sumOf { it.weight * it.reps })} kg", Blue) }
    if (plan.exercises.isNotEmpty()) {
        BigButton("Mashqni boshlash", Green) {
            onExercise(plan.exercises.firstOrNull { name -> todaySets.none { it.exercise == name } } ?: plan.exercises.first())
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, minus: () -> Unit, plus: () -> Unit, onType: (String) -> Unit, decimal: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun round(sign: String, what: String, onClick: () -> Unit) = Box(
            Modifier.size(56.dp).clip(CircleShape).background(Card).clickable(onClick = onClick)
                .semantics { contentDescription = "$label: $what" },
            contentAlignment = Alignment.Center,
        ) { Text(sign, fontSize = 28.sp) }
        round("−", "kamaytirish", minus)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            TextField(
                value, onType,
                textStyle = LocalTextStyle.current.copy(fontSize = 56.sp, fontWeight = FontWeight.Light, textAlign = TextAlign.Center),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Black, unfocusedContainerColor = Color.Black,
                    focusedIndicatorColor = Green, unfocusedIndicatorColor = Color.Black),
                modifier = Modifier.width(200.dp),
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
    TextButton(onDone) { Text("‹ Orqaga", color = Muted) }
    Title(
        "${todayMine.size + 1}-set" + (previous?.let { " · O‘tgan safar ${num(it.weight)} kg × ${it.reps}" } ?: ""),
        exercise,
    )
    Stepper("Vazn, kg", weight,
        { weight = num(((weight.toNumber() ?: 0.0) - 2.5).coerceAtLeast(0.0)) },
        { weight = num((weight.toNumber() ?: 0.0) + 2.5) },
        { weight = it.take(6) }, true)
    Stepper("Takror", reps,
        { reps = ((reps.toIntOrNull() ?: 1) - 1).coerceAtLeast(1).toString() },
        { reps = ((reps.toIntOrNull() ?: 0) + 1).toString() },
        { reps = it.take(3) }, false)
    if (left > 0) {
        Box22 {
            Line("Dam olish", "%02d:%02d".format(left / 60, left % 60), Blue)
            LinearProgressIndicator(progress = { left.toFloat() / data.restSeconds.coerceAtLeast(1) }, Modifier.fillMaxWidth(), color = Blue)
            TextButton({ restEnd = 0; left = 0 }) { Text("O‘tkazib yuborish") }
        }
    }
    BigButton("Setni saqlash", Green) {
        val w = weight.toNumber()
        val r = reps.toIntOrNull()
        if (w == null || w < 0 || r == null || r <= 0) {
            Toast.makeText(context, "Vazn va takrorni to‘g‘ri kiriting", Toast.LENGTH_SHORT).show()
        } else {
            store.update { it.copy(sets = it.sets + SetLog(today(), exercise, w, r)) }
            restEnd = SystemClock.elapsedRealtime() + data.restSeconds * 1000L
        }
    }
    if (position >= 0 && position < list.lastIndex) BigButton("Keyingi mashq", Card, Color.White) { onExercise(list[position + 1]) }
    else BigButton("Tugatish", Card, Color.White, onDone)
    if (todayMine.isNotEmpty()) {
        Box22 {
            todayMine.forEachIndexed { i, s -> Line("${i + 1}-set", "${num(s.weight)} × ${s.reps} ✓", Green) }
            TextButton({ store.update { d -> d.copy(sets = d.sets.toMutableList().apply { removeAt(lastIndexOf(todayMine.last())) }) } }) {
                Text("Oxirgi setni o‘chirish", color = Pink)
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

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Title(month.year.toString(), months[month.monthValue - 1]) }
        TextButton({ monthText = month.minusMonths(1).toString() }) { Text("‹", fontSize = 28.sp) }
        TextButton({ monthText = month.plusMonths(1).toString() }) { Text("›", fontSize = 28.sp) }
    }
    Box22 {
        Row { listOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya").forEach { Text(it, Modifier.weight(1f), color = Muted, textAlign = TextAlign.Center, fontSize = 13.sp) } }
        val cells = List(month.atDay(1).dayOfWeek.value - 1) { 0 } + (1..month.lengthOfMonth())
        cells.chunked(7).forEach { week ->
            Row {
                for (i in 0 until 7) {
                    val n = week.getOrElse(i) { 0 }
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (n > 0) {
                            val date = month.atDay(n).toString()
                            Box(
                                Modifier.fillMaxSize().clip(CircleShape)
                                    .background(if (date in trained) Green else Color.Transparent)
                                    .border(2.dp, if (date == selected) Color.White else Color.Transparent, CircleShape)
                                    .clickable { selected = date },
                                contentAlignment = Alignment.Center,
                            ) { Text("$n", color = if (date in trained) Color.Black else Color.White, fontSize = 14.sp) }
                        }
                    }
                }
            }
        }
    }
    Box22 { Line("Shu oyda", "${trained.count { it.startsWith(monthText) }} mashg‘ulot", Green) }
    Box22 {
        Text(pretty(selected).uppercase(), color = Muted, fontSize = 13.sp)
        val sets = store.data.sets.filter { it.date == selected }
        if (sets.isEmpty()) Text("Bu kuni yozuv yo‘q", color = Muted)
        sets.groupBy { it.exercise }.forEach { (name, list) ->
            Line(name, list.joinToString("\n") { "${num(it.weight)} kg × ${it.reps}" })
        }
    }
}

@Composable
fun ProgressScreen(store: Store) {
    val sets = store.data.sets
    val names = sets.map { it.exercise }.distinct()
    var chosen by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }

    Title("Natijalar", "Progress")
    if (names.isEmpty()) {
        Box22 { Text("Hali yozuv yo‘q. Birinchi setni saqlang.", color = Muted) }
        return
    }
    val name = if (chosen in names) chosen else names.first()
    Box {
        BigButton("$name ▾", Card, Color.White) { menu = true }
        DropdownMenu(menu, { menu = false }) {
            names.forEach { DropdownMenuItem({ Text(it) }, { chosen = it; menu = false }) }
        }
    }
    Chips(listOf("1 oy", "3 oy", "1 yil"), period) { period = it }
    val from = LocalDate.now().minusMonths(listOf(1L, 3L, 12L)[period]).toString()
    val byDay = sets.filter { it.exercise == name && it.date >= from }.groupBy { it.date }.toSortedMap().values
    val top = byDay.map { day -> day.maxOf { it.weight } }
    Box22 {
        Text("ENG YUQORI VAZN", color = Muted, fontSize = 13.sp)
        Text(top.maxOrNull()?.let { "${num(it)} kg" } ?: "—", fontSize = 48.sp, fontWeight = FontWeight.Bold)
        Chart(top, Green)
    }
    Box22 {
        Text("HAJM, KG", color = Muted, fontSize = 13.sp)
        Chart(byDay.map { day -> day.sumOf { it.weight * it.reps } }, Blue)
    }
    Box22 {
        Text("REKORDLAR", color = Muted, fontSize = 13.sp)
        names.forEach { n -> Line(n, "${num(sets.filter { it.exercise == n }.maxOf { it.weight })} kg", Pink) }
    }
}

@Composable
fun BodyScreen(store: Store) {
    val list = store.data.measures.sortedBy { it.date }
    val last = list.lastOrNull()
    val before = list.getOrNull(list.size - 2)
    var adding by rememberSaveable { mutableStateOf(false) }

    Title(last?.let { "Oxirgi o‘lchov: ${pretty(it.date)}" } ?: "Hali o‘lchov yo‘q", "Tana")
    val weights = list.filter { it.weight > 0 }
    Box22 {
        Text("VAZN", color = Muted, fontSize = 13.sp)
        Text(weights.lastOrNull()?.let { "${num(it.weight)} kg" } ?: "—", fontSize = 48.sp, fontWeight = FontWeight.Bold)
        Chart(weights.map { it.weight }, Pink)
    }
    Box22 {
        listOf<Pair<String, (Measure) -> Double>>("Ko‘krak" to { it.chest }, "Bel" to { it.waist }, "Biceps" to { it.biceps }, "Son" to { it.thigh })
            .forEach { (label, get) ->
                val v = last?.let(get) ?: 0.0
                val old = before?.let(get) ?: 0.0
                val diff = if (v > 0 && old > 0) Math.round((v - old) * 10) / 10.0 else 0.0
                val extra = if (diff == 0.0) "" else "  (${if (diff > 0) "+" else ""}${num(diff)})"
                Line(label, if (v > 0) "${num(v)} sm$extra" else "—")
            }
    }
    BigButton("Yangi o‘lchov qo‘shish") { adding = true }

    if (adding) {
        val labels = listOf("Vazn, kg", "Ko‘krak, sm", "Bel, sm", "Biceps, sm", "Son, sm")
        val old = listOf(last?.weight, last?.chest, last?.waist, last?.biceps, last?.thigh)
        val values = remember { old.map { mutableStateOf(it?.takeIf { v -> v > 0 }?.let(::num) ?: "") } }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Bugungi o‘lchov") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    labels.forEachIndexed { i, label ->
                        OutlinedTextField(values[i].value, { values[i].value = it.take(6) }, label = { Text(label) },
                            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                }
            },
            confirmButton = {
                TextButton({
                    val v = values.map { it.value.toNumber()?.coerceAtLeast(0.0) ?: 0.0 }
                    if (v.any { it > 0 }) store.update { d ->
                        d.copy(measures = d.measures.filter { it.date != today() } + Measure(today(), v[0], v[1], v[2], v[3], v[4]))
                    }
                    adding = false
                }) { Text("Saqlash") }
            },
            dismissButton = { TextButton({ adding = false }) { Text("Bekor qilish") } },
        )
    }
}

@Composable
fun SettingsScreen(store: Store, onBack: () -> Unit) {
    val data = store.data
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Data?>(null) }
    var editDay by rememberSaveable { mutableIntStateOf(0) }
    var newName by rememberSaveable { mutableStateOf("") }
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

    TextButton(onBack) { Text("‹ Orqaga", color = Muted) }
    Title("Ma’lumotlar telefonda saqlanadi", "Sozlamalar")
    Box22 {
        @Composable
        fun number(label: String, value: String, minus: () -> Unit, plus: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            TextButton(minus) { Text("−", fontSize = 22.sp) }
            Text(value)
            TextButton(plus) { Text("+", fontSize = 22.sp) }
        }
        number("Dam olish", "${data.restSeconds} s",
            { store.update { it.copy(restSeconds = (it.restSeconds - 15).coerceAtLeast(15)) } },
            { store.update { it.copy(restSeconds = (it.restSeconds + 15).coerceAtMost(600)) } })
        number("Haftalik maqsad", "${data.weeklyGoal} kun",
            { store.update { it.copy(weeklyGoal = (it.weeklyGoal - 1).coerceAtLeast(1)) } },
            { store.update { it.copy(weeklyGoal = (it.weeklyGoal + 1).coerceAtMost(7)) } })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Taymer tovushi", Modifier.weight(1f))
            Switch(data.sound, { on -> store.update { it.copy(sound = on) } })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tebranish", Modifier.weight(1f))
            Switch(data.vibrate, { on -> store.update { it.copy(vibrate = on) } })
        }
    }

    val index = editDay.coerceIn(data.plan.indices)
    fun changeDay(change: (Day) -> Day) = store.update { d -> d.copy(plan = d.plan.mapIndexed { i, x -> if (i == index) change(x) else x }) }
    Text("MASHG‘ULOT REJASI", color = Muted, fontSize = 13.sp)
    Chips(List(data.plan.size) { "${it + 1}-kun" }, index) { editDay = it }
    Box22 {
        Text(data.plan[index].name, fontWeight = FontWeight.SemiBold)
        data.plan[index].exercises.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                TextButton({ changeDay { it.copy(exercises = it.exercises - name) } }) { Text("O‘chirish", color = Pink) }
            }
        }
        OutlinedTextField(newName, { newName = it.take(40) }, Modifier.fillMaxWidth(), label = { Text("Yangi mashq") }, singleLine = true)
        TextButton({
            val name = newName.trim()
            if (name.isNotEmpty() && name !in data.plan[index].exercises) {
                changeDay { it.copy(exercises = it.exercises + name) }
                newName = ""
            }
        }) { Text("+ Qo‘shish") }
    }

    Text("ZAXIRA NUSXA", color = Muted, fontSize = 13.sp)
    BigButton("Eksport qilish", Green) { export.launch("life-${today()}.json") }
    BigButton("Fayldan tiklash", Card, Color.White) { import.launch(arrayOf("*/*")) }

    pending?.let { backup ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Tiklansinmi?") },
            text = { Text("Hozirgi ma’lumotlar o‘rniga nusxadagi ${backup.sets.size} ta set va ${backup.measures.size} ta o‘lchov yoziladi.") },
            confirmButton = { TextButton({ store.update { backup }; pending = null; toast("Tiklandi") }) { Text("Tiklash") } },
            dismissButton = { TextButton({ pending = null }) { Text("Bekor qilish") } },
        )
    }
}
