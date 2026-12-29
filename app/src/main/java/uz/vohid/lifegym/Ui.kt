package uz.vohid.lifegym

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Card = Color(0xFF1C1C1E)
val Card2 = Color(0xFF3A3A3C)
val Muted = Color(0xFF98989F)
val Pink = Color(0xFFFF375F)
val Green = Color(0xFFA6FF00)
val Blue = Color(0xFF00E5FF)

fun num(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

@Composable
fun Title(sub: String, title: String) = Column {
    Text(sub, color = Muted, fontSize = 13.sp)
    Text(title, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
}

@Composable
fun Box22(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Card).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
)

@Composable
fun Line(left: String, right: String, color: Color = Color.White, onClick: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick).padding(vertical = 8.dp) else Modifier),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(left, Modifier.weight(1f))
    Text(right, color = color, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
}

@Composable
fun BigButton(text: String, color: Color = Color.White, content: Color = Color.Black, onClick: () -> Unit) = Button(
    onClick, Modifier.fillMaxWidth().height(54.dp),
    colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = content),
) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }

@Composable
fun Chips(items: List<String>, selected: Int, onSelect: (Int) -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, name ->
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp))
                    .background(if (i == selected) Color.White else Card).clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(name, color = if (i == selected) Color.Black else Muted, fontSize = 14.sp) }
        }
    }

@Composable
fun Rings(values: List<Pair<Float, Color>>, modifier: Modifier) = Canvas(modifier) {
    val stroke = size.minDimension * 0.095f
    values.forEachIndexed { i, (part, color) ->
        val inset = stroke / 2 + i * stroke * 1.2f
        val box = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
        val style = Stroke(stroke, cap = StrokeCap.Round)
        drawArc(color.copy(alpha = .2f), 0f, 360f, false, Offset(inset, inset), box, style = style)
        if (part > 0f) drawArc(color, -90f, 360f * part.coerceAtMost(1f), false, Offset(inset, inset), box, style = style)
    }
}

@Composable
fun Chart(points: List<Double>, color: Color) {
    if (points.size < 2) {
        Text("Grafik uchun kamida 2 kunlik yozuv kerak", color = Muted, fontSize = 13.sp)
        return
    }
    Canvas(Modifier.fillMaxWidth().height(90.dp)) {
        val min = points.min()
        val range = (points.max() - min).takeIf { it > 0 } ?: 1.0
        val pad = 4.dp.toPx()
        fun at(i: Int) = Offset(
            pad + (size.width - 2 * pad) * i / (points.size - 1),
            (size.height - pad - (size.height - 2 * pad) * ((points[i] - min) / range)).toFloat(),
        )
        val line = Path().apply {
            moveTo(at(0).x, at(0).y)
            for (i in 1 until points.size) lineTo(at(i).x, at(i).y)
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(size.width - pad, size.height)
            lineTo(pad, size.height)
            close()
        }
        drawPath(fill, color.copy(alpha = .15f))
        drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}
