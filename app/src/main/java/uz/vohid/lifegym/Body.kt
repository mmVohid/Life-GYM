package uz.vohid.lifegym

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

// Chizma 200×440 o‘lchamda; chap yarmi berilgan, o‘ng yarmi ko‘zgu aksi.
internal const val SILHOUETTE = "M100 55L90 55C90 66 88 70 80 73C70 77 60 77 53 83C43 90 40 103 40 115C39 130 36 142 33 154C30 164 29 172 27 182C23 195 19 208 17 222C13 227 9 237 10 246C11 253 15 254 17 249L18 242C18 250 19 259 24 258C29 256 31 246 31 236L29 227C35 214 42 199 45 186C47 178 49 170 51 164C55 154 59 142 61 128C64 140 68 160 69 178C69 188 67 196 65 206C60 222 59 246 61 266C63 284 66 298 68 310C69 318 67 326 66 334C63 348 64 364 68 382C71 394 73 404 73 412C72 418 66 424 62 428C60 433 64 434 70 434L84 434C88 432 87 424 85 416C85 404 88 388 90 372C93 356 92 340 90 330C89 322 89 316 90 308C93 292 96 272 98 252C99 238 99 230 100 224Z"

private val front: Map<Muscle, List<String>> = mapOf(
    Muscle.TRAPETS to listOf(
        "M89 63C88 70 82 75 71 78L91 80C92 74 91 68 89 63Z",
    ),
    Muscle.YELKA to listOf(
        "M69 80C55 80 45 90 43 104C42 112 43 119 45 124C50 118 55 112 58 105C61 95 65 88 73 83Z",
    ),
    Muscle.KOKRAK to listOf(
        "M98.5 84C90 81 81 82 74 85C67 91 62 99 60 109C64 121 73 128 84 127C92 126 97 122 98.5 118Z",
    ),
    Muscle.BICEPS to listOf(
        "M56 111C50 116 45 125 43 135C41 145 38 152 37 157C42 163 47 162 50 158C54 148 58 136 59 124C59 119 58 114 56 111Z",
    ),
    Muscle.BILAK to listOf(
        "M35 164C31 172 30 178 28 186C24 198 21 208 19 220L27 223C33 212 39 199 43 187C46 178 48 170 48 165C44 169 39 168 35 164Z",
    ),
    Muscle.PRESS to listOf(
        "M63 125C66 133 72 138 76 142C74 160 76 178 79 195L71 186C70 168 67 144 63 125Z",
        "M98.5 131C92 130 85 131 80 134C78 139 78 143 79 147C86 146 93 146 98.5 147Z",
        "M98.5 150C92 149 85 149 79 151C78 156 79 161 79 165C86 164 93 164 98.5 165Z",
        "M98.5 168C92 167 85 167 80 169C79 175 80 179 81 182C87 182 93 182 98.5 183Z",
        "M98.5 186C93 185 87 185 81 186C83 198 90 208 98.5 215Z",
    ),
    Muscle.SON to listOf(
        "M68 205C62 222 61 246 63 266C65 282 68 294 72 300C72 278 73 250 77 224C74 217 71 210 68 205Z",
        "M79 219C76 244 74 270 76 296C79 301 82 301 84 296C89 274 91 250 89 232C86 227 82 223 79 219Z",
        "M93 234C93 254 90 274 86 298C88 305 92 306 93 299C95 286 97 268 97 252C97 244 96 238 93 234Z",
    ),
    Muscle.BOLDIR to listOf(
        "M69 326C66 340 66 356 69 372C71 386 74 396 76 404C78 382 77 352 74 326Z",
        "M81 328C81 350 81 378 80 402C84 392 87 376 89 362C90 350 89 338 86 328Z",
    ),
)

private val back: Map<Muscle, List<String>> = mapOf(
    Muscle.TRAPETS to listOf(
        "M98.5 60L91 64C90 72 82 76 70 80C80 86 88 96 92 110C95 122 97 134 98.5 143Z",
    ),
    Muscle.YELKA to listOf(
        "M67 82C55 80 45 90 43 104C42 112 43 118 45 124C52 114 60 104 72 96C71 90 69 85 67 82Z",
    ),
    Muscle.ORQA to listOf(
        "M74 87C72 92 73 96 75 98C69 102 63 106 60 112C66 119 76 120 88 114C85 102 81 93 74 87Z",
        "M61 118C62 136 68 160 76 178C83 172 91 162 97 150C96 138 93 126 90 118C80 124 69 123 61 118Z",
    ),
    Muscle.TRICEPS to listOf(
        "M55 112C48 118 43 128 41 138C39 148 37 153 36 158C38 160 40 161 42 161C43 148 47 134 54 124Z",
        "M57 116C57 130 52 146 45 161C47 161 49 160 50 158C55 148 59 134 59 123Z",
    ),
    Muscle.BILAK to listOf(
        "M35 164C31 172 30 178 28 186C24 198 21 208 19 220L27 223C33 212 39 199 43 187C46 178 48 170 48 165C44 169 39 168 35 164Z",
    ),
    Muscle.BEL to listOf(
        "M98.5 154C93 165 86 174 77 181C78 187 78 192 77 196C85 193 93 193 98.5 196Z",
    ),
    Muscle.DUMBA to listOf(
        "M98.5 199C90 196 79 197 70 202C65 211 63 222 65 232C73 243 88 243 97 235C98.5 222 98.5 210 98.5 199Z",
    ),
    Muscle.SON to listOf(
        "M66 239C62 256 64 278 69 298L78 300C78 280 77 260 78 243C74 243 70 242 66 239Z",
        "M81 244C80 262 80 280 82 300L89 299C93 282 96 262 97 240C92 245 86 246 81 244Z",
    ),
    Muscle.BOLDIR to listOf(
        "M70 314C64 328 63 344 67 356C70 362 75 361 77 355C79 342 78 326 75 314Z",
        "M81 314C78 328 78 344 80 355C83 362 88 361 90 352C93 340 92 326 86 314Z",
        "M70 368C71 382 73 396 76 406L80 406C83 392 86 378 87 368C82 374 75 374 70 368Z",
    ),
)

internal fun path(d: String): Path = PathParser().parsePathString(d).toPath()

internal fun musclePaths(backSide: Boolean): Map<Muscle, List<String>> = if (backSide) back else front

private val Skin get() = Color(if (darkTheme) 0xFF2C2C2E else 0xFFE0E0E5)
private val Idle get() = Color(if (darkTheme) 0xFF48484A else 0xFFCBCBD1)
private val Low get() = Color(if (darkTheme) 0xFF8E8E93 else 0xFFA9A9B0)

private class Figure(val skin: Path, val muscles: Map<Muscle, List<Path>>)

private fun figure(shape: BodyShape, backSide: Boolean) = Figure(
    path(warp(SILHOUETTE, shape)),
    (if (backSide) back else front).mapValues { (_, list) -> list.map { path(warp(it, shape)) } },
)

/**
 * [levels] bo‘yicha mushaklar to‘qlashadi, [shape] o‘lchamlarga qarab kengayadi.
 * [goal] berilsa, maqsad tanasi punktir bilan chiziladi.
 */
@Composable
fun BodyFigure(
    levels: Map<Muscle, Int>, modifier: Modifier, backSide: Boolean = false,
    shape: BodyShape = BodyShape(), goal: BodyShape? = null,
) {
    val body = remember(shape, backSide) { figure(shape, backSide) }
    // Z olib tashlanadi: aks holda o‘rtada ham chiziq chiqadi.
    val outline = remember(goal) { goal?.let { path("M" + warp(SILHOUETTE, it).substringAfter("L").removeSuffix("Z")) } }
    Canvas(modifier.semantics { contentDescription = if (backSide) "Tana, orqa tomoni" else "Tana, old tomoni" }) {
        val factor = minOf(size.width / 200f, size.height / 440f)
        translate((size.width - 200f * factor) / 2f, (size.height - 440f * factor) / 2f) { scale(factor, factor, pivot = Offset.Zero) {
            drawOval(Skin, Offset(82f, 10f), Size(36f, 46f))
            for (mirror in listOf(1f, -1f)) {
                scale(mirror, 1f, pivot = Offset(100f, 0f)) {
                    drawPath(body.skin, Skin)
                    body.muscles.forEach { (muscle, paths) ->
                        val level = levels[muscle] ?: 0
                        val color = if (level == 0) Idle else lerp(Low, Ink, (level - 1) / (MAX_LEVEL - 1f))
                        paths.forEach {
                            drawPath(it, color)
                            if (level > 0) drawPath(it, color, style = Stroke(level * 2.1f / MAX_LEVEL, join = StrokeJoin.Round))
                        }
                    }
                    if (outline != null) {
                        drawPath(outline, Ink, style = Stroke(1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                    }
                }
            }
        } }
    }
}
