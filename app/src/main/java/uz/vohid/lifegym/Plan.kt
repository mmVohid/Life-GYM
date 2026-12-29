package uz.vohid.lifegym

const val MAX_DAYS = 7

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
