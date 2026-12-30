package uz.vohid.lifegym

import java.time.LocalDate

fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    if (from !in indices || to !in indices) this else toMutableList().apply { add(to, removeAt(from)) }

/**
 * Mashq nomini rejada ham, yozilgan setlarda ham almashtiradi.
 * Yangi nom band bo‘lsa, hech narsa o‘zgarmaydi (ikki tarix qo‘shilib ketmasin).
 */
fun Data.renameExercise(old: String, new: String): Data {
    if (new.isBlank() || new == old || isTaken(new)) return this
    val muscle = muscles[old] ?: "=$old"
    return copy(
        plan = plan.map { day -> day.copy(exercises = day.exercises.map { if (it == old) new else it }) },
        sets = sets.map { if (it.exercise == old) it.copy(exercise = new) else it },
        muscles = muscles - old + (new to muscle),
    )
}

fun Data.isTaken(name: String) = plan.any { name in it.exercises } || sets.any { it.exercise == name }

/** [date] kuni [day] uchun ko‘rsatiladigan mashqlar. */
fun Data.exercisesFor(day: Int, date: String): List<String> {
    val base = plan[day].exercises
    val own = todayPlan
    return if (own != null && own.date == date && own.base == base && day == weekdayOf(date)) own.exercises else base
}

fun weekdayOf(date: String) = LocalDate.parse(date).dayOfWeek.value - 1

fun Data.saveForToday(date: String, list: List<String>): Data {
    val base = plan[weekdayOf(date)].exercises
    return copy(todayPlan = if (list == base) null else TodayPlan(date, base, list))
}

fun Data.saveForWeek(day: Int, list: List<String>): Data =
    copy(plan = plan.mapIndexed { i, x -> if (i == day) x.copy(exercises = list) else x }, todayPlan = todayPlan?.takeUnless { weekdayOf(it.date) == day })
