package uz.vohid.lifegym

/** Bitta ko‘rsatkich. 0 qiymati "kiritilmagan" degani. */
enum class Metric(val title: String, val unit: String, val of: (Measure) -> Double, val with: (Measure, Double) -> Measure) {
    VAZN("Vazn", "kg", { it.weight }, { m, v -> m.copy(weight = v) }),
    KOKRAK("Ko‘krak", "sm", { it.chest }, { m, v -> m.copy(chest = v) }),
    BEL("Bel", "sm", { it.waist }, { m, v -> m.copy(waist = v) }),
    BICEPS("Biceps", "sm", { it.biceps }, { m, v -> m.copy(biceps = v) }),
    SON("Son", "sm", { it.thigh }, { m, v -> m.copy(thigh = v) }),
}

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
