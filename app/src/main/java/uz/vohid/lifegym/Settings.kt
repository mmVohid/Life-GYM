package uz.vohid.lifegym

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun StepperRow(label: String, value: String, minus: () -> Unit, plus: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun sign(text: String, what: String, onClick: () -> Unit) = Box(
            Modifier.semantics { contentDescription = "$label: $what" }.tap(onClick).size(40.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, fontSize = 22.sp) }
        Text(label, Modifier.weight(1f).padding(end = 8.dp))
        Row(Modifier.clip(CircleShape).background(Bg), verticalAlignment = Alignment.CenterVertically) {
            sign("−", "kamaytirish", minus)
            Text(value, Modifier.widthIn(min = 56.dp), textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            sign("+", "oshirish", plus)
        }
    }

@Composable
fun SettingsScreen(store: Store, onPlan: () -> Unit, onBack: () -> Unit) {
    val data = store.data
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Data?>(null) }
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

    Screen {
        TextLink("‹ Orqaga") { onBack() }
        Title("", "Sozlamalar")
        Caption("Ko‘rinish")
        val themes = listOf("system", "light", "dark")
        Segmented(listOf("Tizim", "Oq", "Qora"), themes.indexOf(data.theme).coerceAtLeast(0)) { i ->
            store.update { it.copy(theme = themes[i]) }
        }
        Caption("Mashg‘ulot")
        Group {
            Line("Mashg‘ulot rejasi", "${data.plan.size} kun ›", onClick = onPlan)
            Divider()
            StepperRow("Dam olish", "${data.restSeconds} s",
                { store.update { it.copy(restSeconds = (it.restSeconds - 15).coerceAtLeast(15)) } },
                { store.update { it.copy(restSeconds = (it.restSeconds + 15).coerceAtMost(600)) } })
            Divider()
            StepperRow("Haftalik maqsad", "${data.weeklyGoal} kun",
                { store.update { it.copy(weeklyGoal = (it.weeklyGoal - 1).coerceAtLeast(1)) } },
                { store.update { it.copy(weeklyGoal = (it.weeklyGoal + 1).coerceAtMost(7)) } })
        }
        Caption("Taymer")
        Group {
            Toggle("Tovush", data.sound) { on -> store.update { it.copy(sound = on) } }
            Divider()
            Toggle("Tebranish", data.vibrate) { on -> store.update { it.copy(vibrate = on) } }
        }
        Caption("Ma’lumotlar telefonda saqlanadi")
        Group {
            Line("Zaxira nusxa olish", "›") { export.launch("life-${today()}.json") }
            Divider()
            Line("Fayldan tiklash", "›") { import.launch(arrayOf("*/*")) }
        }
    }

    pending?.let { backup ->
        Sheet({ pending = null }) {
            Text("Tiklansinmi?", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Hozirgi ma’lumotlar o‘rniga nusxadagi ${backup.sets.size} ta set va ${backup.measures.size} ta o‘lchov yoziladi.", color = Muted)
            BigButton("Tiklash") { store.update { backup }; pending = null; toast("Tiklandi") }
            BigButton("Bekor qilish", Surface, Ink) { pending = null }
        }
    }
}

@Composable
private fun SheetHeading(text: String) =
    Text(text, Modifier.fillMaxWidth(), fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

private enum class Panel { NONE, MENU, RENAME, MUSCLE, ADD, DAY, DELETE_DAY }

@Composable
fun PlanScreen(store: Store, onBack: () -> Unit) {
    val data = store.data
    var editDay by rememberSaveable { mutableIntStateOf(0) }
    var panel by rememberSaveable { mutableStateOf(Panel.NONE) }
    var selected by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }

    val index = editDay.coerceIn(data.plan.indices)
    val day = data.plan[index]
    fun changeDay(change: (Day) -> Day) = store.update { d -> d.copy(plan = d.plan.mapIndexed { i, x -> if (i == index) change(x) else x }) }
    fun close() { panel = Panel.NONE }
    fun muscleOf(name: String) = musclesOf(name, store.data.muscles).maxByOrNull { it.value }?.key

    Screen(bottom = { BigButton("+ Mashq qo‘shish") { text = ""; panel = Panel.ADD } }) {
        TextLink("‹ Orqaga") { onBack() }
        Title("", "Reja")
        Segmented(dayLabels(data.plan.size), index) { editDay = it }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(day.name, Modifier.weight(1f).padding(end = 12.dp), color = Muted, fontSize = 13.sp)
            TextLink("Kunni tahrirlash", Ink, 13) { text = day.name; panel = Panel.DAY }
        }
        Group {
            if (day.exercises.isEmpty()) Line("Hali mashq yo‘q")
            day.exercises.forEachIndexed { i, name ->
                if (i > 0) Divider()
                Row(
                    Modifier.fillMaxWidth().tap { selected = name; panel = Panel.MENU }.heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(name)
                        val muscle = muscleOf(name)
                        Text(muscle?.title ?: "Mushak tanlanmagan", color = if (muscle == null) Red else Muted, fontSize = 12.sp)
                    }
                    Text("⋯", color = Muted, fontSize = 20.sp)
                }
            }
        }
    }

    if (panel != Panel.NONE) Sheet({ close() }) {
        when (panel) {
            Panel.MENU -> {
                val at = day.exercises.indexOf(selected)
                SheetHeading(selected)
                Group {
                    Line("Yuqoriga ko‘chirish", "↑", if (at > 0) Ink else Sep) { changeDay { it.copy(exercises = it.exercises.moved(at, at - 1)) } }
                    Divider()
                    Line("Pastga ko‘chirish", "↓", if (at < day.exercises.lastIndex) Ink else Sep) {
                        changeDay { it.copy(exercises = it.exercises.moved(at, at + 1)) }
                    }
                }
                BigButton("Nomini o‘zgartirish", Surface, Ink) { text = selected; panel = Panel.RENAME }
                BigButton("Mushak · ${muscleOf(selected)?.title ?: "tanlanmagan"}", Surface, Ink) { panel = Panel.MUSCLE }
                BigButton("Rejadan o‘chirish", Surface, Red) { changeDay { it.copy(exercises = it.exercises - selected) }; close() }
                BigButton("Tayyor", Sep, Ink) { close() }
            }
            Panel.RENAME -> {
                val name = text.trim()
                val taken = name != selected && data.isTaken(name)
                SheetHeading("Nomini o‘zgartirish")
                Group {
                    Field("Nomi", text, note = if (taken) "Bu nom band" else "", error = true) { text = it.take(40) }
                }
                BigButton("Saqlash") {
                    if (name.isNotEmpty() && !taken) { store.update { it.renameExercise(selected, name) }; close() }
                }
            }
            Panel.MUSCLE -> {
                SheetHeading("$selected: qaysi mushak?")
                Group {
                    Muscle.entries.forEachIndexed { i, muscle ->
                        if (i > 0) Divider()
                        Line(muscle.title, if (muscleOf(selected) == muscle) "✓" else "", Ink) {
                            val exercise = selected
                            store.update { it.copy(muscles = it.muscles + (exercise to muscle.name)) }
                            close()
                        }
                    }
                }
            }
            Panel.ADD -> {
                val name = text.trim()
                SheetHeading("Yangi mashq")
                Group { Field("Nomi", text, hint = "masalan, Gantel jimi") { text = it.take(40) } }
                BigButton("Qo‘shish") {
                    if (name.isNotEmpty()) {
                        if (name !in day.exercises) changeDay { it.copy(exercises = it.exercises + name) }
                        selected = name
                        if (musclesOf(name, data.muscles).isEmpty()) panel = Panel.MUSCLE else close()
                    }
                }
            }
            Panel.DAY -> {
                SheetHeading("${index + 1}-kun")
                Group { Field("Nomi", text) { text = it.take(30) } }
                BigButton("Saqlash") {
                    val name = text.trim()
                    if (name.isNotEmpty()) { changeDay { it.copy(name = name) }; close() }
                }
                if (data.plan.size < MAX_DAYS) BigButton("Yangi kun qo‘shish", Surface, Ink) {
                    editDay = data.plan.size
                    store.update { it.copy(plan = it.plan + Day("${it.plan.size + 1}-kun mashqi", emptyList())) }
                    close()
                }
                if (data.plan.size > 1) BigButton("Kunni o‘chirish", Surface, Red) { panel = Panel.DELETE_DAY }
            }
            Panel.DELETE_DAY -> {
                SheetHeading("Kun o‘chirilsinmi?")
                Text("“${day.name}” rejadan o‘chadi. Yozilgan natijalar saqlanib qoladi.", color = Muted)
                BigButton("O‘chirish", Red) {
                    store.update { it.copy(plan = it.plan.filterIndexed { i, _ -> i != index }) }
                    editDay = (index - 1).coerceAtLeast(0)
                    close()
                }
                BigButton("Bekor qilish", Surface, Ink) { close() }
            }
            Panel.NONE -> Unit
        }
    }
}
