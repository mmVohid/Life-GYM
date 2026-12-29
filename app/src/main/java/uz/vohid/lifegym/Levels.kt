package uz.vohid.lifegym

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

const val MAX_LEVEL = 40
const val DECAY_DAYS = 21L
const val WARN_DAYS = 3L

enum class Muscle(val title: String) {
    KOKRAK("Ko‘krak"), YELKA("Yelka"), BICEPS("Biceps"), TRICEPS("Triceps"), BILAK("Bilak"), PRESS("Press"),
    TRAPETS("Trapetsiya"), ORQA("Orqa"), BEL("Bel"), DUMBA("Dumba"), SON("Son"), BOLDIR("Boldir"),
}

val Muscle.size: Size
    get() = when (this) {
        Muscle.SON, Muscle.DUMBA, Muscle.ORQA, Muscle.KOKRAK -> Size.KATTA
        Muscle.YELKA, Muscle.TRICEPS, Muscle.TRAPETS, Muscle.PRESS, Muscle.BEL -> Size.ORTACHA
        Muscle.BICEPS, Muscle.BILAK, Muscle.BOLDIR -> Size.KICHIK
    }

/** Guruhdagi mushaklar, oynada ko‘rinadigan tartibda. */
fun musclesBySize(size: Size): List<Muscle> = listOf(
    Muscle.SON, Muscle.DUMBA, Muscle.ORQA, Muscle.KOKRAK, Muscle.YELKA, Muscle.TRICEPS, Muscle.TRAPETS,
    Muscle.PRESS, Muscle.BEL, Muscle.BICEPS, Muscle.BILAK, Muscle.BOLDIR,
).filter { it.size == size }

/** [level]-darajaga yetish uchun kerakli jami set: 1 → 5, 40 → 1253. */
fun setsFor(level: Int): Int = (level * (level + 7) / 1.5).roundToInt()

fun levelFor(points: Double): Int = (1..MAX_LEVEL).lastOrNull { points >= setsFor(it) } ?: 0

private fun works(m: Muscle, vararg extra: Muscle) = mapOf(m to 1.0) + extra.associateWith { 0.5 }

private val builtIn: Map<String, Map<Muscle, Double>> = mapOf(
    "Jim (yotib)" to works(Muscle.KOKRAK, Muscle.TRICEPS, Muscle.YELKA),
    "Qiya jim" to works(Muscle.KOKRAK, Muscle.YELKA, Muscle.TRICEPS),
    "Kabel kross" to works(Muscle.KOKRAK),
    "Fransuz jimi" to works(Muscle.TRICEPS),
    "Brusya" to works(Muscle.TRICEPS, Muscle.KOKRAK),
    "Turnik" to works(Muscle.ORQA, Muscle.BICEPS, Muscle.BILAK),
    "Shtanga tortish" to works(Muscle.ORQA, Muscle.BICEPS, Muscle.BEL),
    "Blok tortish" to works(Muscle.ORQA, Muscle.BICEPS),
    "Biceps shtanga" to works(Muscle.BICEPS, Muscle.BILAK),
    "Molot" to works(Muscle.BICEPS, Muscle.BILAK),
    "O‘tirib turish" to works(Muscle.SON, Muscle.DUMBA, Muscle.BEL),
    "Oyoq pressi" to works(Muscle.SON, Muscle.DUMBA),
    "Oyoq bukish" to works(Muscle.SON),
    "Oyoq yozish" to works(Muscle.SON),
    "Boldir" to works(Muscle.BOLDIR),
    "Armiya jimi" to works(Muscle.YELKA, Muscle.TRICEPS),
    "Yonga ko‘tarish" to works(Muscle.YELKA),
    "Orqa delta" to works(Muscle.YELKA, Muscle.TRAPETS),
    "Shrag" to works(Muscle.TRAPETS),
    "Press" to works(Muscle.PRESS),
)

/** Foydalanuvchi tanlovi ([custom]) ustun. Noma’lum mashq hech qaysi mushakka yozilmaydi. */
fun musclesOf(exercise: String, custom: Map<String, String>): Map<Muscle, Double> {
    val value = custom[exercise]
    val chosen = Muscle.entries.firstOrNull { it.name == value }
    // "=Eski nom" – nomi o‘zgartirilgan tayyor mashq.
    val source = if (value?.startsWith("=") == true) value.drop(1) else exercise
    return if (chosen != null) mapOf(chosen to 1.0) else builtIn[source].orEmpty()
}

/** [next] – keyingi darajagacha set; [dropsIn] – pasayishga necha kun qoldi (faqat oz qolganda). */
data class Progress(val level: Int, val points: Double, val dropsIn: Long?) {
    val next: Int get() = if (level >= MAX_LEVEL) 0 else kotlin.math.ceil(setsFor(level + 1) - points).toInt()
    val part: Float
        get() = if (level >= MAX_LEVEL) 1f
        else ((points - setsFor(level)) / (setsFor(level + 1) - setsFor(level))).toFloat().coerceIn(0f, 1f)
}

/** Har [DECAY_DAYS] kunlik tanaffus bitta darajani olib tashlaydi. */
private fun decayed(points: Double, idleDays: Long): Double {
    val drops = (idleDays / DECAY_DAYS).toInt()
    return if (drops <= 0) points else setsFor((levelFor(points) - drops).coerceAtLeast(0)).toDouble()
}

fun progress(sets: List<SetLog>, custom: Map<String, String>, today: LocalDate): Map<Muscle, Progress> {
    val points = mutableMapOf<Muscle, Double>()
    val last = mutableMapOf<Muscle, LocalDate>()
    sets.sortedBy { it.date }.forEach { set ->
        val date = LocalDate.parse(set.date)
        musclesOf(set.exercise, custom).forEach { (muscle, share) ->
            val idle = last[muscle]?.let { ChronoUnit.DAYS.between(it, date) } ?: 0
            points[muscle] = decayed(points[muscle] ?: 0.0, idle) + share
            last[muscle] = date
        }
    }
    return points.mapValues { (muscle, value) ->
        val idle = ChronoUnit.DAYS.between(last.getValue(muscle), today).coerceAtLeast(0)
        val now = decayed(value, idle)
        val level = levelFor(now)
        val left = DECAY_DAYS - idle % DECAY_DAYS
        Progress(level, now, left.takeIf { level > 0 && it <= WARN_DAYS })
    }
}

/** Barcha mushaklar darajasining o‘rtachasi (pastga yaxlitlanadi), eng kami 1. */
fun overallLevel(levels: Map<Muscle, Int>): Int = (levels.values.sum() / Muscle.entries.size).coerceAtLeast(1)
