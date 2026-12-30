package uz.vohid.lifegym

import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Qorong‘i rejim; ranglar shunga qarab o‘zgaradi. */
var darkTheme by mutableStateOf(false)

private fun pick(light: Long, dark: Long) = Color(if (darkTheme) dark else light)

val Bg get() = pick(0xFFF2F2F7, 0xFF000000)
/** Karta va ikkilamchi tugma foni. */
val Surface get() = pick(0xFFFFFFFF, 0xFF1C1C1E)
/** Tanlangan bo‘lak (Segmented). */
val Raised get() = pick(0xFFFFFFFF, 0xFF48484A)
val Ink get() = pick(0xFF1C1C1E, 0xFFFFFFFF)
/** [Ink] fonidagi matn. */
val OnInk get() = pick(0xFFFFFFFF, 0xFF1C1C1E)
val Muted get() = pick(0xFF636366, 0xFF98989F)
val Sep get() = pick(0xFFE5E5EA, 0xFF38383A)
val Red get() = pick(0xFFC4271D, 0xFFFF6B61)
/** Ikkala rejimda ham to‘q: pastki panel va motivatsiya kartasi. */
val Night = Color(0xFF1C1C1E)

val Inter = FontFamily(
    Font(R.font.inter_extralight, FontWeight.ExtraLight),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

fun num(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString().replace('.', ',')

/** Ripple o‘rniga iOS kabi xiralashish. */
@Composable
fun Modifier.tap(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    return alpha(if (pressed) .4f else 1f).clickable(source, indication = null, role = Role.Button, onClick = onClick)
}

/** Aylanadigan sahifa; [bottom] pastda qotib turadi. */
@Composable
fun Screen(bottom: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), content = content,
        )
        if (bottom != null) Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = bottom)
    }

@Composable
fun Title(sub: String, title: String) = Column(Modifier.padding(bottom = 8.dp)) {
    if (sub.isNotEmpty()) Text(sub, color = Muted, fontSize = 15.sp)
    Text(title, fontSize = 40.sp, fontWeight = FontWeight.Bold, lineHeight = 44.sp, letterSpacing = (-1.2).sp)
}

@Composable
fun Caption(text: String) = Text(text, Modifier.padding(start = 20.dp, top = 8.dp), color = Muted, fontSize = 13.sp)

@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Surface).padding(horizontal = 20.dp, vertical = 2.dp),
    content = content,
)

/** Bosilganda ochilib-yopiladigan bo‘lim. */
@Composable
fun Accordion(
    title: String, info: String, open: Boolean, onToggle: () -> Unit, infoColor: Color = Muted,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Surface).animateContentSize()
        .padding(horizontal = 20.dp, vertical = 2.dp),
) {
    Row(
        Modifier.fillMaxWidth().tap(onToggle).heightIn(min = 56.dp)
            .semantics { stateDescription = if (open) "Ochiq" else "Yopiq" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).padding(end = 12.dp), fontWeight = FontWeight.SemiBold)
        Text(info, color = infoColor, fontSize = 13.sp)
        Text(if (open) "⌃" else "⌄", Modifier.padding(start = 8.dp), color = Muted)
    }
    if (open) {
        Divider()
        content()
    }
}

@Composable
fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Sep))

@Composable
fun Line(left: String, right: String = "", color: Color = Muted, onClick: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.tap(onClick) else Modifier)
        .heightIn(min = 56.dp).padding(vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(left, Modifier.weight(1f).padding(end = 12.dp))
    Text(right, color = color, textAlign = TextAlign.End)
}

@Composable
fun TextLink(text: String, color: Color = Muted, size: Int = 15, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.tap(onClick).heightIn(min = 44.dp).widthIn(min = 44.dp), contentAlignment = Alignment.Center,
) { Text(text, color = color, fontSize = size.sp) }

@Composable
fun BigButton(text: String, color: Color = Ink, content: Color = OnInk, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().tap(onClick).height(56.dp).clip(CircleShape).background(color),
    contentAlignment = Alignment.Center,
) { Text(text, Modifier.padding(horizontal = 20.dp), color = content, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
    maxLines = 1, overflow = TextOverflow.Ellipsis) }

@Composable
fun Segmented(items: List<String>, selected: Int, dot: Int = -1, done: Set<Int> = emptySet(), onSelect: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Sep).padding(3.dp)) {
        items.forEachIndexed { i, name ->
            val state = listOfNotNull("bugun".takeIf { i == dot }, "bajarilgan".takeIf { i in done }).joinToString()
            Box(
                Modifier.weight(1f).semantics { if (state.isNotEmpty()) stateDescription = state }
                    .tap { onSelect(i) }.height(40.dp).clip(CircleShape)
                    .background(animateColorAsState(if (i == selected) Raised else Raised.copy(alpha = 0f), tween(250), label = "segment").value),
                contentAlignment = Alignment.Center,
            ) {
                Text(name, color = if (i == selected) Ink else Muted, fontSize = 13.sp, maxLines = 1,
                    fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal)
                if (i in done) Text("✓", Modifier.align(Alignment.BottomCenter), color = Ink, fontSize = 9.sp, lineHeight = 11.sp)
                else if (i == dot) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(4.dp).clip(CircleShape).background(Ink))
            }
        }
    }

@Composable
fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().tap { onChange(!on) }.heightIn(min = 56.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f))
    val x by animateDpAsState(if (on) 20.dp else 0.dp, label = "toggle")
    Box(Modifier.size(51.dp, 31.dp).clip(CircleShape).background(if (on) Ink else Sep).padding(2.dp)) {
        Box(Modifier.offset(x = x).size(27.dp).clip(CircleShape).background(if (on) OnInk else Color.White))
    }
}

/** Yorliq chapda, qiymat o‘ngda. */
@Composable
fun Field(
    label: String, value: String, keyboard: KeyboardType = KeyboardType.Text, hint: String = "", note: String = "", error: Boolean = false,
    onChange: (String) -> Unit,
) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.padding(end = 16.dp)) {
        Text(label)
        if (note.isNotEmpty()) Text(note, color = if (error) Red else Muted, fontSize = 12.sp)
    }
    BasicTextField(
        value, onChange, Modifier.weight(1f).padding(vertical = 16.dp), singleLine = true,
        textStyle = LocalTextStyle.current.copy(color = Ink, textAlign = TextAlign.End),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard), cursorBrush = SolidColor(Ink),
        decorationBox = { input ->
            Box(contentAlignment = Alignment.CenterEnd) {
                if (value.isEmpty()) Text(hint, color = Muted.copy(alpha = .7f))
                input()
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(
    onDismiss: () -> Unit, container: Color = Bg, text: Color = Ink, content: @Composable ColumnScope.() -> Unit,
) = ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = container, contentColor = text, tonalElevation = 0.dp,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
    )
}

@Composable
fun Chart(points: List<Double>) {
    if (points.size < 2) {
        Text("Grafik uchun kamida 2 kunlik yozuv kerak", Modifier.padding(vertical = 12.dp), color = Muted, fontSize = 13.sp)
        return
    }
    Canvas(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(80.dp)) {
        val min = points.min()
        val range = (points.max() - min).takeIf { it > 0 } ?: 1.0
        val pad = 5.dp.toPx()
        fun at(i: Int) = Offset(
            pad + (size.width - 2 * pad) * i / (points.size - 1),
            (size.height - pad - (size.height - 2 * pad) * ((points[i] - min) / range)).toFloat(),
        )
        val line = Path().apply {
            moveTo(at(0).x, at(0).y)
            for (i in 1 until points.size) lineTo(at(i).x, at(i).y)
        }
        drawPath(line, Ink, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Ink, 4.dp.toPx(), at(points.lastIndex))
    }
}
