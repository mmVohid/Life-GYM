package uz.vohid.lifegym

import android.graphics.Region
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as CanvasSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.hypot

private val SheetColor get() = Color(if (darkTheme) 0xFF101012 else 0xFFFFFFFF)
private val Skin get() = Color(if (darkTheme) 0xFF232326 else 0xFFE0E0E5)
private val Idle get() = Color(if (darkTheme) 0xFF3A3A3D else 0xFFCBCBD1)
private val Picked get() = Color(if (darkTheme) 0xFF6E6E73 else 0xFFA9A9B0)
private val Low get() = Color(if (darkTheme) 0xFFAEAEB2 else 0xFF85858C)

/** Lvl oynasi: katta Lvl, bosiladigan tana va uch guruh chizig‘i. */
@Composable
fun LevelSheet(muscles: Map<Muscle, Progress>, unknown: Int, onDismiss: () -> Unit) =
    Sheet(onDismiss, SheetColor, Ink) {
        val levels = muscles.mapValues { it.value.level }
        var turns by rememberSaveable { mutableIntStateOf(0) }
        var picked by rememberSaveable {
            mutableStateOf(muscles.entries.filter { it.key in frontMuscles }.maxByOrNull { it.value.points }?.key)
        }
        var group by rememberSaveable { mutableStateOf<Size?>(null) }
        val angle by animateFloatAsState(turns * 180f, tween(500), label = "turn")
        val turned = ((angle % 360f) + 360f) % 360f
        val back = turned > 90f && turned < 270f

        Row {
            Text("${overallLevel(levels)}", fontSize = 96.sp, lineHeight = 96.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (-4).sp)
            Text("Lvl", Modifier.padding(start = 8.dp, top = 16.dp), color = Muted, fontSize = 13.sp)
        }

        Figure(
            muscles, back, turned, picked, group,
            onPick = { picked = it },
            onTurn = { turns += it; picked = null },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Size.entries.forEach { size ->
                val items = musclesBySize(size)
                val trained = items.count { (levels[it] ?: 0) > 0 }
                val dropping = items.any { muscles[it]?.dropsIn != null }
                val active = group == size
                Column(Modifier.weight(1f).tap { group = if (active) null else size }.heightIn(min = 48.dp)) {
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Sep)) {
                        Box(Modifier.fillMaxWidth(trained.toFloat() / items.size).height(3.dp)
                            .background(if (dropping) Red else Ink))
                    }
                    Text(
                        "${size.title} $trained/${items.size}", Modifier.padding(top = 8.dp), maxLines = 1,
                        color = if (active) Ink else Muted, fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
        group?.let { Text("${it.title} mushaklar: haftasiga ${it.weekly} set", color = Muted, fontSize = 12.sp) }
        if (unknown > 0) {
            Text("$unknown ta mashq mushakka bog‘lanmagan. Sozlamalardagi rejada mushagini tanlang.", color = Muted, fontSize = 12.sp)
        }
    }

private val shapes by lazy {
    listOf(false, true).associateWith { back -> musclePaths(back).mapValues { (_, list) -> list.map(::path) } }
}
private val frontMuscles by lazy { musclePaths(false).keys }
private val body by lazy { path(SILHOUETTE) }

/** Bosilgan nuqtadagi (200×440 tizimida) mushak; aniq tushmasa, eng yaqini. */
private fun muscleAt(x: Float, y: Float, back: Boolean): Muscle? {
    val left = if (x > 100) 200 - x else x
    val paths = shapes.getValue(back)
    val exact = paths.entries.firstOrNull { (_, list) ->
        list.any { p ->
            Region().apply { setPath(p.asAndroidPath(), Region(0, 0, 200, 440)) }.contains(left.toInt(), y.toInt())
        }
    }
    if (exact != null) return exact.key
    return paths.entries.flatMap { (muscle, list) ->
        list.map { p ->
            val b = p.getBounds()
            muscle to hypot(maxOf(b.left - left, 0f, left - b.right), maxOf(b.top - y, 0f, y - b.bottom))
        }
    }.filter { it.second <= 10f }.minByOrNull { it.second }?.first
}

/** Belgi chizig‘i boshlanadigan nuqta: eng katta bo‘lakning markazi, tananing o‘ng yarmida. */
private fun anchor(muscle: Muscle, back: Boolean): Offset? {
    val bounds = shapes.getValue(back)[muscle]?.map(Path::getBounds)?.maxByOrNull { it.width * it.height } ?: return null
    return Offset(200 - bounds.center.x, bounds.center.y)
}

@Composable
private fun Figure(
    muscles: Map<Muscle, Progress>, back: Boolean, turned: Float, picked: Muscle?, group: Size?,
    onPick: (Muscle?) -> Unit, onTurn: (Int) -> Unit,
) {
    val side by rememberUpdatedState(back)
    var dragged by remember { mutableFloatStateOf(0f) }
    val info = picked?.let { it to (muscles[it] ?: Progress(0, 0.0, null)) }
    val point = if (turned == 0f || turned == 180f) picked?.let { anchor(it, back) } else null

    Box(
        Modifier.fillMaxWidth().height(400.dp).pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { dragged = 0f },
                onDragEnd = { if (abs(dragged) > 40.dp.toPx()) onTurn(if (dragged > 0) 1 else -1) },
            ) { _, amount -> dragged += amount }
        },
    ) {
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        val factor = minOf(size.width / 200f, size.height / 440f)
                        val x = (tap.x - (size.width - 200 * factor) / 2) / factor
                        val y = (tap.y - (size.height - 440 * factor) / 2) / factor
                        onPick(muscleAt(x, y, side))
                    }
                }
                .semantics {
                    contentDescription = if (back) "Tana, orqa tomoni" else "Tana, old tomoni"
                    customActions = shapes.getValue(back).keys.map { m ->
                        CustomAccessibilityAction(m.title) { onPick(m); true }
                    } + CustomAccessibilityAction("Aylantirish") { onTurn(1); true }
                }
                .graphicsLayer {
                    rotationY = if (back) turned - 180f else if (turned >= 270f) turned - 360f else turned
                    cameraDistance = 14f * density
                },
        ) {
            val factor = minOf(size.width / 200f, size.height / 440f)
            translate((size.width - 200 * factor) / 2, (size.height - 440 * factor) / 2) {
                scale(factor, factor, pivot = Offset.Zero) {
                    drawOval(Skin, Offset(82f, 10f), CanvasSize(36f, 46f))
                    for (mirror in listOf(1f, -1f)) {
                        scale(mirror, 1f, pivot = Offset(100f, 0f)) {
                            drawPath(body, Skin)
                            shapes.getValue(back).forEach { (muscle, paths) ->
                                val level = muscles[muscle]?.level ?: 0
                                val inGroup = group == null || muscle.size == group
                                var color = if (level == 0) Idle else lerp(Low, Ink, (level - 1) / (MAX_LEVEL - 1f))
                                if (level == 0 && group != null && inGroup) color = Picked
                                if (!inGroup) color = lerp(color, Skin, .75f)
                                paths.forEach { drawPath(it, color) }
                            }
                        }
                    }
                }
            }
        }
        if (info != null && point != null) {
            val (muscle, p) = info
            val color = if (p.dropsIn != null) Red else Muted
            Canvas(Modifier.fillMaxSize()) {
                val factor = minOf(size.width / 200f, size.height / 440f)
                val from = Offset(
                    (size.width - 200 * factor) / 2 + point.x * factor,
                    (size.height - 440 * factor) / 2 + point.y * factor,
                )
                val knee = Offset(size.width - 92.dp.toPx(), 56.dp.toPx())
                drawLine(color, from, knee, 1.dp.toPx())
                drawLine(color, knee, Offset(size.width, knee.y), 1.dp.toPx())
                drawCircle(SheetColor, 5.dp.toPx(), from)
                drawCircle(color, 3.dp.toPx(), from)
            }
            Column(Modifier.align(Alignment.TopEnd).width(92.dp).padding(top = 32.dp), horizontalAlignment = Alignment.End) {
                Text("${muscle.title} ${p.level}", maxLines = 1, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        p.dropsIn != null -> "${p.dropsIn} kundan keyin tushadi"
                        p.level >= MAX_LEVEL -> "eng yuqori"
                        else -> "yana ${p.next} set"
                    },
                    Modifier.padding(top = 12.dp), color = color, fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.End,
                )
            }
        }
    }
}
