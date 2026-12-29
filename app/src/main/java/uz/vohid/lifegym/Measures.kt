package uz.vohid.lifegym

/** Mushak kattaligi bo‘yicha guruhlar; [weekly] – haftalik set mo‘ljali. */
enum class Size(val title: String, val weekly: String) {
    KATTA("Katta", "10–20"), ORTACHA("O‘rtacha", "8–16"), KICHIK("Kichik", "6–14"),
}

/** Bitta ko‘rsatkich. 0 qiymati "kiritilmagan" degani. [size] – vazndan boshqalarida guruh. */
enum class Metric(
    val title: String, val unit: String, val size: Size?, val range: IntRange,
    val of: (Measure) -> Double, val with: (Measure, Double) -> Measure,
) {
    VAZN("Vazn", "kg", null, 30..250, { it.weight }, { m, v -> m.copy(weight = v) }),
    KOKRAK("Ko‘krak", "sm", Size.KATTA, 50..200, { it.chest }, { m, v -> m.copy(chest = v) }),
    SON("Son", "sm", Size.KATTA, 25..110, { it.thigh }, { m, v -> m.copy(thigh = v) }),
    DUMBA("Dumba", "sm", Size.KATTA, 50..200, { it.hips }, { m, v -> m.copy(hips = v) }),
    YELKA("Yelka", "sm", Size.ORTACHA, 70..200, { it.shoulders }, { m, v -> m.copy(shoulders = v) }),
    BEL("Bel", "sm", Size.ORTACHA, 40..200, { it.waist }, { m, v -> m.copy(waist = v) }),
    BICEPS("Biceps", "sm", Size.KICHIK, 15..70, { it.biceps }, { m, v -> m.copy(biceps = v) }),
    BILAK("Bilak", "sm", Size.KICHIK, 15..50, { it.forearm }, { m, v -> m.copy(forearm = v) }),
    BOLDIR("Boldir", "sm", Size.KICHIK, 20..65, { it.calf }, { m, v -> m.copy(calf = v) }),
}

val heightRange = 120..230

fun Metric.accepts(value: Double) = value >= range.first && value <= range.last

fun Metric.goalIn(data: Data): Double? = data.goals[name]?.takeIf { accepts(it) }

/** Bo‘sh matn xato emas; son bo‘lmasa yoki oraliqdan tashqarida bo‘lsa – xato. */
fun Metric.isWrong(text: String) = text.isNotBlank() && text.replace(',', '.').toDoubleOrNull()?.let { accepts(it) } != true

val Metric.hint: String get() = "${range.first}–${range.last} $unit oralig‘ida yozing"

/** Sana bo‘yicha o‘sish tartibida (sana, qiymat). */
fun history(list: List<Measure>, metric: Metric): List<Pair<String, Double>> =
    list.filter { metric.of(it) > 0 }.sortedBy { it.date }.map { it.date to metric.of(it) }

fun latest(list: List<Measure>, metric: Metric): Double? = history(list, metric).lastOrNull()?.second

/** [date] kunidagi faqat berilgan ko‘rsatkichlarni yozadi, qolganlariga tegmaydi. */
fun record(list: List<Measure>, date: String, values: Map<Metric, Double>): List<Measure> {
    if (values.isEmpty()) return list
    var entry = list.firstOrNull { it.date == date } ?: Measure(date, 0.0, 0.0, 0.0, 0.0, 0.0)
    values.forEach { (metric, value) -> entry = metric.with(entry, value) }
    val rest = list.filter { it.date != date }
    return if (Metric.entries.all { it.of(entry) <= 0 }) rest else rest + entry
}
