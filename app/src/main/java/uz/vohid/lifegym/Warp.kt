package uz.vohid.lifegym

import java.util.Locale

/** Chizma qismlarining kenglik koeffitsientlari; 1 – o‘rtacha. */
data class BodyShape(
    val chest: Float = 1f, val waist: Float = 1f, val biceps: Float = 1f, val thigh: Float = 1f,
    val shoulders: Float = 1f, val hips: Float = 1f, val forearm: Float = 1f, val calf: Float = 1f,
)

// 170 sm bo‘y uchun chizmaning o‘rtacha o‘lchamlari.
private fun factor(value: Double?, reference: Double, height: Int): Float {
    if (value == null || value <= 0) return 1f
    val scaled = reference * (if (height in 120..230) height else 170) / 170.0
    return (1 + (value / scaled - 1) * 1.1).toFloat().coerceIn(0.8f, 1.3f)
}

fun shapeOf(values: (Metric) -> Double?, height: Int) = BodyShape(
    chest = factor(values(Metric.KOKRAK), 98.0, height),
    waist = factor(values(Metric.BEL), 80.0, height),
    biceps = factor(values(Metric.BICEPS), 32.0, height),
    thigh = factor(values(Metric.SON), 55.0, height),
    shoulders = factor(values(Metric.YELKA), 112.0, height),
    hips = factor(values(Metric.DUMBA), 95.0, height),
    forearm = factor(values(Metric.BILAK), 27.0, height),
    calf = factor(values(Metric.BOLDIR), 36.0, height),
)

private fun lerp(y: Float, vararg points: Pair<Float, Float>): Float {
    if (y <= points[0].first) return points[0].second
    for (i in 1 until points.size) {
        val (y1, v1) = points[i - 1]
        val (y2, v2) = points[i]
        if (y <= y2) return v1 + (v2 - v1) * (y - y1) / (y2 - y1)
    }
    return points.last().second
}

/** Chap yarmidagi bitta nuqtaning yangi x qiymati. */
private fun warpX(x: Float, y: Float, s: BodyShape): Float {
    val shift = (s.chest - 1) * 39 + (s.shoulders - 1) * 20 * lerp(y, 96f to 1f, 128f to 0f)
    val inner = lerp(y, 128f to 62f, 178f to 50f, 270f to 48f)
    val top = (s.hips + s.thigh) / 2
    val result = when {
        y in 96f..270f && x < inner -> { // qo‘l
            val axis = lerp(y, 100f to 52f, 175f to 42f, 250f to 22f)
            val k = lerp(y, 96f to 1f, 115f to s.biceps, 150f to s.biceps, 175f to s.forearm, 200f to s.forearm, 225f to 1f)
            axis + (x - axis) * k - shift
        }
        y < 96f && x < 62f -> x - shift * lerp(y, 70f to 0f, 96f to 1f)
        y <= 215f -> 100 - (100 - x) * lerp(
            y, 72f to 1f, 90f to s.shoulders, 110f to s.chest, 132f to s.chest, 172f to s.waist, 202f to s.hips, 215f to top,
        )
        else -> {
            val k = lerp(y, 215f to top, 240f to s.thigh, 295f to s.thigh, 322f to 1f, 345f to s.calf, 378f to s.calf, 405f to 1f)
            // Ichki tomon kamroq kengayadi, aks holda ikki oyoq qo‘shilib ketadi.
            80 + (x - 80) * if (x > 80 && k > 1) 1 + (k - 1) * 0.3f else k
        }
    }
    return result.coerceAtMost(100f)
}

private val point = Regex("(-?[\\d.]+) (-?[\\d.]+)")

/** Faqat M, L, C, Z (absolyut) buyruqli yo‘llar uchun. */
fun warp(path: String, shape: BodyShape): String = point.replace(path) {
    val x = it.groupValues[1].toFloat()
    val y = it.groupValues[2].toFloat()
    String.format(Locale.US, "%.2f %.2f", warpX(x, y, shape), y)
}
