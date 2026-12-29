package uz.vohid.lifegym

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import kotlin.math.roundToInt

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
private fun Value(label: String, value: Double?, unit: String, end: Boolean = false) =
    Column(horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value?.takeIf { it > 0 }?.let { "${num(it)} $unit" } ?: "—", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }

@Composable
fun ProfileScreen(store: Store, onBody: () -> Unit, onSettings: () -> Unit) {
    val data = store.data
    val today = LocalDate.now()
    val muscles = remember(data.sets, data.muscles, today) { progress(data.sets, data.muscles, today) }
    val levels = muscles.mapValues { it.value.level }
    val measures = data.measures.sortedBy { it.date }
    val last = measures.lastOrNull()
    val weight = measures.lastOrNull { it.weight > 0 }?.weight
    val pager = rememberPagerState { 2 }

    Screen {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.weight(1f)) { Title("Profil", "Vohid") }
            Box(
                Modifier.semantics { contentDescription = "Sozlamalar" }.tap(onSettings)
                    .size(48.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_settings), contentDescription = null, tint = Ink) }
        }

        HorizontalPager(pager, pageSpacing = 16.dp) { page ->
            Column(
                Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).padding(16.dp),
            ) {
                if (page == 0) {
                    Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(verticalArrangement = Arrangement.spacedBy(32.dp)) {
                            Value("Ko‘krak", last?.chest, "sm")
                            Value("Bel", last?.waist, "sm")
                            Value("Son", last?.thigh, "sm")
                        }
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            BodyFigure(levels, Modifier.fillMaxSize())
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(32.dp)) {
                            Value("Vazn", weight, "kg", true)
                            Value("Biceps", last?.biceps, "sm", true)
                            Value("Bo‘y", data.height.toDouble(), "sm", true)
                        }
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TextLink("O‘lchovlarni kiritish ›", Ink) { onBody() } }
                } else {
                    Text("Mushak xaritasi")
                    Text("mashq qilgan sari to‘ladi", color = Muted, fontSize = 12.sp)
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        BodyFigure(levels, Modifier.weight(1f))
                        BodyFigure(levels, Modifier.weight(1f), backSide = true)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            repeat(2) { i ->
                Box(Modifier.height(6.dp).width(if (pager.currentPage == i) 18.dp else 6.dp).clip(CircleShape)
                    .background(if (pager.currentPage == i) Ink else Color(0xFFD1D1D6)))
            }
        }

        val mass = muscleMass(weight ?: 0.0, data.height, data.age)
        Group {
            if (mass == null) Line("Taxminiy mushak", "Vazn, bo‘y, yosh ›", onClick = onBody)
            else Line("Taxminiy mushak", "≈ ${mass.roundToInt()} kg", Ink, onBody)
        }

        Caption("Mushak darajalari")
        Group {
            val list = muscles.entries.sortedByDescending { it.value.points }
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
        val unknown = data.sets.map { it.exercise }.distinct().count { musclesOf(it, data.muscles).isEmpty() }
        if (unknown > 0) {
            Text("$unknown ta mashq mushakka bog‘lanmagan. Sozlamalarda mashqni bosib mushagini tanlang.",
                Modifier.padding(horizontal = 20.dp), color = Muted, fontSize = 13.sp)
        }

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
}
