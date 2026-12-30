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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlin.math.abs
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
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
fun HomeScreen(store: Store, day: Int, onDay: (Int) -> Unit, onExercise: (String) -> Unit) {
    val data = store.data
    val now = LocalDate.now()
    val date = today()
    val monday = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
    val todaySets = data.sets.filter { it.date == date }
    val week = data.sets.filter { it.date >= monday }
    val list = data.exercisesFor(day, date)
    val done = list.count { name -> todaySets.any { it.exercise == name } }
    val next = list.firstOrNull { name -> todaySets.none { it.exercise == name } }

    // Tahrirlanayotgan ro‘yxat (qatorma-qator); null – oddiy ko‘rinish.
    var draftText by rememberSaveable(day) { mutableStateOf<String?>(null) }
    var asking by rememberSaveable(day) { mutableStateOf(false) }
    var adding by rememberSaveable(day) { mutableStateOf(false) }
    var newName by rememberSaveable(day) { mutableStateOf("") }
    var needsMuscle by rememberSaveable(day) { mutableStateOf("") }
    val draft = draftText?.split("\n")?.filter { it.isNotEmpty() }
    fun setDraft(x: List<String>) { draftText = x.joinToString("\n") }
    fun finish() { asking = false; draftText = null }
    var removingName by rememberSaveable(day) { mutableStateOf("") }

    BackHandler(draft != null) { finish() }

    // Chapga-o‘ngga surilsa hafta kuni almashadi (tahrirlashda emas). Mazmun barmoqqa ergashadi.
    val shownDay by rememberUpdatedState(day)
    val selectDay by rememberUpdatedState(onDay)
    val editing by rememberUpdatedState(draft != null)
    val slide = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var width by remember { mutableFloatStateOf(1f) }
    val settle = spring<Float>(dampingRatio = .9f, stiffness = Spring.StiffnessLow)
    /** Eski kun yumshoq chiqib ketadi, yangisi qarshi tomondan kirib keladi. */
    fun goTo(target: Int) {
        if (target == shownDay) return
        val out = width * if (target > shownDay) -.35f else .35f
        scope.launch {
            slide.animateTo(out, tween(150, easing = FastOutLinearInEasing))
            selectDay(target)
            slide.snapTo(-out)
            slide.animateTo(0f, settle)
        }
    }
    val sliding = Modifier.graphicsLayer {
        translationX = slide.value
        alpha = (1f - abs(slide.value) / (width * .4f)).coerceIn(0f, 1f)
    }

    Box(
        Modifier.fillMaxSize().onSizeChanged { width = it.width.toFloat() }.pointerInput(Unit) {
            var moved = 0f
            detectHorizontalDragGestures(
                onDragStart = { moved = 0f },
                onDragEnd = {
                    val target = shownDay + if (moved < 0) 1 else -1
                    if (!editing && abs(moved) > 56.dp.toPx() && target in dayLabels.indices) goTo(target)
                    else scope.launch { slide.animateTo(0f, settle) }
                },
                onDragCancel = { scope.launch { slide.animateTo(0f, settle) } },
            ) { _, amount ->
                moved += amount
                if (!editing) {
                    // Chetki kunda tortilish sezilib turadi.
                    val edge = shownDay + (if (moved < 0) 1 else -1) !in dayLabels.indices
                    scope.launch { slide.snapTo((moved * if (edge) .08f else .3f)) }
                }
            }
        },
    ) {
        Screen(bottom = {
            if (draft != null) BigButton("+ Mashq qo‘shish") { newName = ""; adding = true }
            else (next ?: list.firstOrNull())?.let { name ->
                BigButton("${if (todaySets.isEmpty()) "Boshlash" else "Davom etish"} · $name") { onExercise(name) }
            }
        }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).padding(end = 12.dp).then(sliding)) {
                    Title(
                        if (draft != null) "Tahrirlash · ${weekdays[day]}" else "${weekdays[now.dayOfWeek.value - 1]}, ${now.dayOfMonth}-${months[now.monthValue - 1].lowercase()}",
                        data.plan[day].name,
                    )
                }
                if (draft == null) RoundButton(R.drawable.ic_edit, "Mashqlarni tahrirlash", Surface, Ink, { setDraft(list) })
                else RoundButton(R.drawable.ic_check, "Tayyor", Ink, OnInk, { if (draft == list) finish() else asking = true })
            }

            if (draft == null) {
                if (list.isNotEmpty()) Column(sliding) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("$done / ${list.size} mashq", color = Muted, fontSize = 13.sp)
                        Text("${todaySets.size} set", color = Muted, fontSize = 13.sp)
                    }
                    val part by animateFloatAsState(done.toFloat() / list.size, label = "done")
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Sep)) {
                        Box(Modifier.fillMaxWidth(part).height(6.dp).clip(CircleShape).background(Ink))
                    }
                }
                Segmented(dayLabels, day, todayIndex(), week.map { weekdayOf(it.date) }.toSet()) { goTo(it) }
            }

            Box(sliding) {
                Group {
                    val shown = draft ?: list
                    if (shown.isEmpty()) Line(if (draft == null) "Dam olish kuni. Mashq qo‘shish uchun qalamni bosing." else "Hali mashq yo‘q")
                    if (draft != null) {
                        DragList(draft, onMove = { from, to -> setDraft(draft.moved(from, to)) }) { removingName = it }
                    } else shown.forEachIndexed { i, name ->
                        if (i > 0) Divider()
                        val sets = todaySets.count { it.exercise == name }
                        ExerciseRow(name, sets, lastBest(data.sets, name, date), name == next) { onExercise(name) }
                    }
                }
            }
        }
    }

    if (draft != null && asking) Sheet({ asking = false }) {
        Column {
            Text("O‘zgarishni saqlaymizmi?", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text("${data.plan[day].name} · ${weekdays[day].lowercase()}", color = Muted, fontSize = 13.sp)
        }
        if (day == todayIndex()) {
            Choice("Faqat bugunga", "Keyingi ${weekdays[day].lowercase()} avvalgidek", Ink, OnInk) {
                store.update { it.saveForToday(date, draft) }
                finish()
            }
        }
        Choice("Har ${weekdays[day].lowercase()}ga", "Reja yangilanadi", Surface, Ink) {
            store.update { it.saveForWeek(day, draft) }
            finish()
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TextLink("Bekor qilish", Red) { finish() } }
    }

    if (draft != null && removingName.isNotEmpty()) Sheet({ removingName = "" }) {
        Column {
            Text("$removingName o‘chirilsinmi?", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text("Mashq tarixi saqlanib qoladi.", color = Muted, fontSize = 13.sp)
        }
        // Shoshib bosilmasin: tugma 5 soniyadan keyin ochiladi.
        var wait by remember(removingName) { mutableIntStateOf(5) }
        LaunchedEffect(removingName) {
            while (wait > 0) {
                delay(1000)
                wait--
            }
        }
        BigButton(
            if (wait > 0) "O‘chirish · $wait" else "O‘chirish",
            if (wait > 0) Red.copy(alpha = .35f) else Red,
            if (darkTheme) Color.Black else Color.White,
        ) {
            if (wait == 0) {
                setDraft(draft - removingName)
                removingName = ""
            }
        }
        BigButton("Bekor qilish", Sep, Ink) { removingName = "" }
    }

    if (draft != null && adding) Sheet({ adding = false }) {
        val name = newName.trim()
        val taken = draft.any { it.equals(name, ignoreCase = true) }
        Text("Yangi mashq", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Group {
            Field("Nomi", newName, hint = "masalan, Gantel jimi", note = if (taken) "Ro‘yxatda bor" else "", error = true) { newName = it.take(40) }
        }
        BigButton("Qo‘shish") {
            if (name.isNotEmpty() && !taken) {
                setDraft(draft + name)
                adding = false
                if (musclesOf(name, data.muscles).isEmpty()) needsMuscle = name
            }
        }
    }

    if (needsMuscle.isNotEmpty()) Sheet({ needsMuscle = "" }) {
        Text("$needsMuscle: qaysi mushak?", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Group {
            Muscle.entries.forEachIndexed { i, muscle ->
                if (i > 0) Divider()
                Line(muscle.title) {
                    val exercise = needsMuscle
                    store.update { it.copy(muscles = it.muscles + (exercise to muscle.name)) }
                    needsMuscle = ""
                }
            }
        }
    }
}

/** Oldingi mashg‘ulotdagi eng og‘ir set. */
fun lastBest(sets: List<SetLog>, exercise: String, date: String): SetLog? {
    val before = sets.filter { it.exercise == exercise && it.date < date }
    val day = before.maxOfOrNull { it.date } ?: return null
    return before.filter { it.date == day }.maxWith(compareBy<SetLog>({ it.weight }, { it.reps }))
}

@Composable
private fun ExerciseRow(name: String, sets: Int, last: SetLog?, next: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().tap(onClick).heightIn(min = 60.dp).padding(vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val done = sets > 0
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(name, color = if (done) Muted else Ink, fontWeight = if (next) FontWeight.SemiBold else FontWeight.Normal)
        val info = when {
            done -> "Bugun: $sets set"
            last != null -> "Oxirgi: ${num(last.weight)} kg × ${last.reps}"
            else -> "Hali yozilmagan"
        }
        Text(info, color = Muted, fontSize = 12.sp)
    }
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(if (done) Sep else Color.Transparent)
            .border(if (next) 2.dp else 1.5.dp, if (done) Color.Transparent else if (next) Ink else Sep, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (done) Text("✓", color = Ink, fontSize = 13.sp) }
}

/** Surilayotgan qator [offset] piksel siljiganda boradigan o‘rni. */
fun dragTarget(from: Int, offset: Float, row: Float, count: Int): Int =
    (from + (offset / row).roundToInt()).coerceIn(0, count - 1)

/**
 * Tahrirlash ro‘yxati: dastakni ushlab suriladi, minus o‘chirishni so‘raydi.
 * Surish paytida tartib o‘zgarmaydi (aks holda barmoq ostidagi qator qayta yaratiladi):
 * qatorlar faqat ko‘rinishda siljiydi, yangi tartib qo‘yib yuborilganda saqlanadi.
 */
@Composable
private fun DragList(items: List<String>, onMove: (Int, Int) -> Unit, onRemove: (String) -> Unit) {
    var from by remember { mutableIntStateOf(-1) }
    var offset by remember { mutableFloatStateOf(0f) }
    val row = with(LocalDensity.current) { 61.dp.toPx() }
    val current by rememberUpdatedState(items)
    val move by rememberUpdatedState(onMove)
    val target = if (from < 0) -1 else dragTarget(from, offset, row, items.size)

    Column {
        items.forEachIndexed { i, name ->
            key(name) {
                val dragged = i == from
                val gap = when {
                    from < 0 || dragged -> 0f
                    i in (from + 1)..target -> -row
                    i in target until from -> row
                    else -> 0f
                }
                val smooth by animateFloatAsState(gap, tween(150), label = "gap")
                val index by rememberUpdatedState(i)
                Column(Modifier.zIndex(if (dragged) 1f else 0f)) {
                    if (i > 0) Divider()
                    Row(
                        Modifier.fillMaxWidth()
                            .graphicsLayer { translationY = if (dragged) offset else if (from < 0) 0f else smooth }
                            .clip(RoundedCornerShape(14.dp)).background(if (dragged) Sep else Color.Transparent).height(60.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(44.dp)
                                .semantics {
                                    contentDescription = "$name: surish"
                                    customActions = listOf(
                                        CustomAccessibilityAction("Yuqoriga") { move(index, index - 1); true },
                                        CustomAccessibilityAction("Pastga") { move(index, index + 1); true },
                                    )
                                }
                                .pointerInput(name) {
                                    fun stop() { from = -1; offset = 0f }
                                    detectVerticalDragGestures(
                                        onDragStart = { offset = 0f; from = index },
                                        onDragEnd = {
                                            if (from >= 0) {
                                                val to = dragTarget(from, offset, row, current.size)
                                                if (to != from) move(from, to)
                                            }
                                            stop()
                                        },
                                        onDragCancel = { stop() },
                                    ) { pointer, amount ->
                                        pointer.consume()
                                        offset = (offset + amount).coerceIn(-index * row, (current.lastIndex - index) * row)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) { Icon(painterResource(R.drawable.ic_drag), contentDescription = null, tint = Muted) }
                        Text(name, Modifier.weight(1f).padding(horizontal = 4.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Box(
                            Modifier.semantics { contentDescription = "$name: o‘chirish" }.tap { onRemove(name) }.size(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(Red), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(12.dp, 2.dp).background(if (darkTheme) Color.Black else Color.White))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Choice(title: String, note: String, color: Color, content: Color, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().tap(onClick).clip(CircleShape).background(color).padding(vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(title, color = content, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    Text(note, color = content.copy(alpha = .65f), fontSize = 12.sp)
}

/** Raqam: barmoq bilan yuqoriga/pastga suriladi yoki bosib yoziladi. Tepa va pastda qo‘shni qiymatlar. */
@Composable
private fun Wheel(
    label: String, value: String, step: Double, min: Double, decimal: Boolean, modifier: Modifier,
    onChange: (String) -> Unit,
) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val focus = LocalFocusManager.current
    fun shifted(from: String, n: Int) = num(((from.toNumber() ?: 0.0) + n * step).coerceAtLeast(min))
    Column(
        modifier
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("$label: oshirish") { change(shifted(current, 1)); true },
                    CustomAccessibilityAction("$label: kamaytirish") { change(shifted(current, -1)); true },
                )
            }
            .pointerInput(Unit) {
                var moved = 0f
                var latest = ""
                detectVerticalDragGestures(
                    onDragStart = { moved = 0f; latest = current; focus.clearFocus() },
                ) { pointer, amount ->
                    pointer.consume()
                    moved -= amount
                    val notches = (moved / 20.dp.toPx()).toInt()
                    if (notches != 0) {
                        moved -= notches * 20.dp.toPx()
                        latest = shifted(latest, notches)
                        change(latest)
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        @Composable
        fun neighbor(n: Int) {
            val text = shifted(value, n)
            Box(
                Modifier.fillMaxWidth().height(36.dp).tap { focus.clearFocus(); onChange(text) },
                contentAlignment = Alignment.Center,
            ) { if (text != value) Text(text, color = Muted.copy(alpha = .5f), fontSize = 17.sp) }
        }
        neighbor(1)
        BasicTextField(
            value, { onChange(it.take(if (decimal) 6 else 3)) }, Modifier.fillMaxWidth(),
            textStyle = LocalTextStyle.current.copy(fontSize = 36.sp, textAlign = TextAlign.Center),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
            cursorBrush = SolidColor(Ink),
        )
        neighbor(-1)
        // Yozuv alohida kichik shisha kartada.
        val tint = if (darkTheme) Color.White else Color.Black
        Text(
            label,
            Modifier.padding(top = 8.dp).clip(CircleShape).background(tint.copy(alpha = if (darkTheme) .10f else .05f))
                .border(
                    1.dp, Brush.verticalGradient(listOf(tint.copy(alpha = if (darkTheme) .40f else .08f), tint.copy(alpha = if (darkTheme) .12f else .14f))),
                    CircleShape,
                )
                .padding(horizontal = 18.dp, vertical = 3.dp),
            fontSize = 16.sp,
        )
    }
}

fun String.toNumber() = replace(',', '.').toDoubleOrNull()

@Composable
fun WorkoutScreen(store: Store, day: Int, exercise: String, onExercise: (String) -> Unit, onDone: () -> Unit) {
    val data = store.data
    val list = data.exercisesFor(day, today())
    val todayMine = data.sets.filter { it.exercise == exercise && it.date == today() }
    val previous = lastBest(data.sets, exercise, today())
    val last = todayMine.lastOrNull() ?: previous
    var weight by rememberSaveable(exercise) { mutableStateOf(num(last?.weight ?: 20.0)) }
    var reps by rememberSaveable(exercise) { mutableStateOf((last?.reps ?: 10).toString()) }
    var removing by remember(exercise) { mutableStateOf<SetLog?>(null) }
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
        // Shisha karta: yarim shaffof qatlam va tepasi yorug‘ ingichka hoshiya.
        val glass = RoundedCornerShape(28.dp)
        val fill = if (darkTheme) listOf(Color.White.copy(alpha = .08f), Color.White.copy(alpha = .06f))
            else listOf(Color.White.copy(alpha = .95f), Color.White.copy(alpha = .55f))
        val edge = if (darkTheme) listOf(Color.White.copy(alpha = .45f), Color.White.copy(alpha = .16f))
            else listOf(Color.White, Color.Black.copy(alpha = .10f))
        Row(
            Modifier.padding(top = 8.dp, bottom = 20.dp).fillMaxWidth().clip(glass)
                .background(Brush.verticalGradient(fill)).border(1.dp, Brush.verticalGradient(edge), glass)
                .padding(vertical = 10.dp),
        ) {
            Wheel("kg", weight, 2.5, 0.0, true, Modifier.weight(1f)) { weight = it }
            Wheel("marta", reps, 1.0, 1.0, false, Modifier.weight(1f)) { reps = it }
        }
        // Dam paytida tugma taymerga aylanadi; bosilsa o‘tkazib yuboradi.
        val resting = left > 0
        Box(
            Modifier.fillMaxWidth().tap {
                val w = weight.toNumber()
                val r = reps.toIntOrNull()
                if (resting) {
                    restEnd = 0
                    left = 0
                } else if (w == null || w < 0 || r == null || r <= 0) {
                    Toast.makeText(context, "Vazn va necha marta ekanini to‘g‘ri kiriting", Toast.LENGTH_SHORT).show()
                } else {
                    store.update { it.copy(sets = it.sets + SetLog(today(), exercise, w, r)) }
                    restEnd = SystemClock.elapsedRealtime() + data.restSeconds * 1000L
                }
            }.height(52.dp).clip(CircleShape).background(Ink),
            contentAlignment = Alignment.Center,
        ) {
            if (resting) {
                val part = (1f - left.toFloat() / data.restSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
                Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(part).fillMaxHeight().background(OnInk.copy(alpha = .22f)))
            }
            Text(
                if (resting) "%d:%02d · o‘tkazish".format(left / 60, left % 60) else "${todayMine.size + 1}-setni saqlash",
                color = OnInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        val next = list.getOrNull(position + 1).takeIf { position >= 0 }
        Box(
            Modifier.fillMaxWidth().tap { if (next != null) onExercise(next) else onDone() }
                .height(52.dp).clip(CircleShape).background(Surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (next != null) "Keyingi mashq: $next ›" else "Tugatish",
                Modifier.padding(horizontal = 20.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.tap(onDone).height(48.dp).clip(CircleShape).background(Surface).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text("‹ Orqaga", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            // Dumaloq shisha ichida tartib raqami.
            if (position >= 0) {
                val tint = if (darkTheme) Color.White else Color.Black
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(tint.copy(alpha = if (darkTheme) .08f else .04f))
                        .border(
                            1.dp, Brush.verticalGradient(listOf(tint.copy(alpha = if (darkTheme) .45f else .08f), tint.copy(alpha = if (darkTheme) .16f else .14f))),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) { Text("${position + 1} / ${list.size}", fontSize = 13.sp) }
            }
        }
        Column {
            Text(exercise, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            val count = if (todayMine.isEmpty()) "Birinchi set" else "${todayMine.size} set qilindi"
            Text(
                count + (previous?.let { " · Oxirgi: ${num(it.weight)} kg × ${it.reps}" } ?: ""),
                color = Muted, fontSize = 13.sp,
            )
        }
        if (todayMine.isNotEmpty()) Group {
            todayMine.forEachIndexed { i, set ->
                if (i > 0) Divider()
                Row(
                    Modifier.fillMaxWidth().tap { removing = set }.heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${i + 1}-set", Modifier.weight(1f), color = Muted, fontSize = 13.sp)
                    Text("${num(set.weight)} kg × ${set.reps} marta ✓", fontSize = 14.sp)
                }
            }
        }
    }

    removing?.let { set ->
        Sheet({ removing = null }) {
            Text("${num(set.weight)} kg × ${set.reps}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            BigButton("Setni o‘chirish", Surface, Red) {
                store.update { it.copy(sets = it.sets - set) }
                removing = null
            }
            BigButton("Bekor qilish", Sep, Ink) { removing = null }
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

/** Bitta mashg‘ulot natijasi: eng og‘ir set va umumiy hajm. */
data class Session(val date: String, val top: Double, val volume: Double)

/** Mashqning mashg‘ulotlari, eskisidan yangisiga. */
fun sessions(sets: List<SetLog>, exercise: String): List<Session> =
    sets.filter { it.exercise == exercise }.groupBy { it.date }.toSortedMap()
        .map { (date, day) -> Session(date, day.maxOf { it.weight }, day.sumOf { it.weight * it.reps }) }

private const val BARS = 6

private fun shortDate(date: String) = LocalDate.parse(date).let { "${it.dayOfMonth}-${months[it.monthValue - 1].take(3).lowercase()}" }

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) =
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(Surface).padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(label, color = Muted, fontSize = 13.sp)
        Text(value, fontSize = 24.sp, maxLines = 1)
    }

@Composable
fun ProgressScreen(store: Store, onStart: () -> Unit) {
    val sets = store.data.sets
    val names = sets.map { it.exercise }.distinct()
    var chosen by rememberSaveable { mutableStateOf("") }
    var metric by rememberSaveable { mutableIntStateOf(0) }
    // Bo‘sh – eng oxirgi mashg‘ulot.
    var picked by rememberSaveable { mutableStateOf("") }
    val name = if (chosen in names) chosen else names.firstOrNull()

    Screen {
        Title("Natijalar", "Progress")
        if (name == null) {
            Group { Line("Hali yozuv yo‘q. Birinchi setni saqlang.") }
            BigButton("Birinchi mashqni boshlash", onClick = onStart)
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                names.forEach { item ->
                    Box(
                        Modifier.tap { chosen = item; picked = "" }.height(40.dp).clip(CircleShape)
                            .background(if (item == name) Ink else Surface).padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(item, color = if (item == name) OnInk else Muted, fontSize = 14.sp) }
                }
            }
            val all = sessions(sets, name)
            val shown = all.takeLast(BARS)
            val values = shown.map { if (metric == 0) it.top else it.volume }
            val index = shown.indexOfFirst { it.date == picked }.takeIf { it >= 0 } ?: shown.lastIndex
            val max = values.max().takeIf { it > 0 } ?: 1.0
            Group {
                Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${num(values[index])} kg", Modifier.weight(1f), fontSize = 44.sp, fontWeight = FontWeight.ExtraLight)
                            Text(shortDate(shown[index].date), Modifier.padding(bottom = 10.dp), color = Muted, fontSize = 13.sp)
                        }
                        Text(if (metric == 0) "Eng og‘ir set" else "Umumiy hajm", color = Muted, fontSize = 13.sp)
                    }
                    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(BARS) { i ->
                            val session = shown.getOrNull(i)
                            val height by animateFloatAsState(
                                if (session == null) 6f else (values[i] / max * 120).toFloat().coerceAtLeast(6f),
                                tween(300), label = "bar",
                            )
                            val press = if (session == null) Modifier else Modifier.tap { picked = session.date }
                                .semantics { contentDescription = "${shortDate(session.date)}: ${num(values[i])} kg" }
                            Box(Modifier.weight(1f).fillMaxHeight().then(press), contentAlignment = Alignment.BottomCenter) {
                                Box(
                                    Modifier.widthIn(max = 26.dp).fillMaxWidth().height(height.dp).clip(RoundedCornerShape(8.dp))
                                        .background(if (session == null) Sep.copy(alpha = .5f) else if (i == index) Ink else Sep),
                                )
                            }
                        }
                    }
                    Segmented(listOf("Vazn", "Hajm"), metric) { metric = it }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Rekord", "${num(all.maxOf { it.top })} kg", Modifier.weight(1f))
                Stat("O‘sish", if (shown.size > 1) "${signed(shown.last().top - shown.first().top)} kg" else "—", Modifier.weight(1f))
            }
            Caption("Tarix")
            Group {
                all.takeLast(3).reversed().forEachIndexed { i, session ->
                    if (i > 0) Divider()
                    Line(shortDate(session.date), "${num(session.top)} kg · ${num(session.volume)} kg hajm")
                }
            }
        }
    }
}
