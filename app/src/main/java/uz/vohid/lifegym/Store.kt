package uz.vohid.lifegym

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

data class SetLog(val date: String, val exercise: String, val weight: Double, val reps: Int)
data class Measure(val date: String, val weight: Double, val chest: Double, val waist: Double, val biceps: Double, val thigh: Double,
    val shoulders: Double = 0.0, val hips: Double = 0.0, val forearm: Double = 0.0, val calf: Double = 0.0,
)
data class Day(val name: String, val exercises: List<String>)
/** Faqat [date] kuni uchun o‘zgartirilgan ro‘yxat. [base] – o‘sha paytdagi reja: reja o‘zgarsa, bu bekor bo‘ladi. */
data class TodayPlan(val date: String, val base: List<String>, val exercises: List<String>)

data class Data(
    val sets: List<SetLog> = emptyList(),
    val measures: List<Measure> = emptyList(),
    val plan: List<Day> = defaultPlan,
    val restSeconds: Int = 90,
    val weeklyGoal: Int = 6,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val height: Int = 0,
    val age: Int = 0,
    /** Mashq nomi → [Muscle] nomi (foydalanuvchi tanlagan). */
    val muscles: Map<String, String> = emptyMap(),
    /** [Metric] nomi → maqsad qiymati. */
    val goals: Map<String, Double> = emptyMap(),
    val showGoal: Boolean = false,
    /** "system", "light" yoki "dark". */
    val theme: String = "system",
    val todayPlan: TodayPlan? = null,
)

val defaultPlan = listOf(
    Day("Ko‘krak va tritseps", listOf("Jim (yotib)", "Qiya jim", "Kabel kross", "Fransuz jimi", "Brusya")),
    Day("Orqa va biceps", listOf("Turnik", "Shtanga tortish", "Blok tortish", "Biceps shtanga", "Molot")),
    Day("Oyoq", listOf("O‘tirib turish", "Oyoq pressi", "Oyoq bukish", "Oyoq yozish", "Boldir")),
    Day("Yelka va press", listOf("Armiya jimi", "Yonga ko‘tarish", "Orqa delta", "Shrag", "Press")),
    Day("Ko‘krak va orqa", listOf("Jim (yotib)", "Turnik", "Qiya jim", "Shtanga tortish", "Blok tortish")),
    Day("Qo‘l va press", listOf("Biceps shtanga", "Fransuz jimi", "Molot", "Brusya", "Press")),
    Day("Dam olish", emptyList()),
)

/** Reja Dushanbadan Yakshanbagacha; eski qisqa rejaga yetishmagan kunlar qo‘shiladi. */
fun List<Day>.toWeek(): List<Day> = if (size >= defaultPlan.size) take(defaultPlan.size) else this + defaultPlan.drop(size)

fun Data.toJson(): String = JSONObject()
    .put("version", 1)
    .put("sets", JSONArray(sets.map {
        JSONObject().put("d", it.date).put("e", it.exercise).put("w", it.weight).put("r", it.reps)
    }))
    .put("measures", JSONArray(measures.map {
        JSONObject().put("d", it.date).put("w", it.weight).put("chest", it.chest)
            .put("waist", it.waist).put("biceps", it.biceps).put("thigh", it.thigh)
            .put("shoulders", it.shoulders).put("hips", it.hips).put("forearm", it.forearm).put("calf", it.calf)
    }))
    .put("plan", JSONArray(plan.map { JSONObject().put("n", it.name).put("e", JSONArray(it.exercises)) }))
    .put("rest", restSeconds).put("goal", weeklyGoal).put("sound", sound).put("vibrate", vibrate)
    .put("height", height).put("age", age).put("muscles", JSONObject(muscles))
    .put("goals", JSONObject(goals)).put("showGoal", showGoal).put("theme", theme)
    .putOpt("today", todayPlan?.let { JSONObject().put("d", it.date).put("b", JSONArray(it.base)).put("e", JSONArray(it.exercises)) })
    .toString()

private fun <T> JSONArray.map(f: (JSONObject) -> T): List<T> = (0 until length()).map { f(getJSONObject(it)) }

/** Noto‘g‘ri fayl bo‘lsa exception tashlaydi. */
fun parseData(text: String): Data {
    val o = JSONObject(text)
    require(o.getInt("version") == 1)
    return Data(
        sets = o.getJSONArray("sets").map {
            SetLog(LocalDate.parse(it.getString("d")).toString(), it.getString("e"), it.getDouble("w"), it.getInt("r"))
        },
        measures = o.getJSONArray("measures").map {
            Measure(LocalDate.parse(it.getString("d")).toString(), it.getDouble("w"), it.getDouble("chest"),
                it.getDouble("waist"), it.getDouble("biceps"), it.getDouble("thigh"),
                // Eski nusxalarda bu o‘lchamlar yo‘q.
                it.optDouble("shoulders", 0.0), it.optDouble("hips", 0.0), it.optDouble("forearm", 0.0), it.optDouble("calf", 0.0))
        },
        plan = o.getJSONArray("plan").map { d ->
            val e = d.getJSONArray("e")
            Day(d.getString("n"), (0 until e.length()).map { e.getString(it) })
        }.also { require(it.isNotEmpty()) }.toWeek(),
        restSeconds = o.getInt("rest"),
        // Eski 4 kunlik rejadagi standart maqsad 6 kunga ko‘tariladi.
        weeklyGoal = o.getInt("goal").let { if (it == 4 && o.getJSONArray("plan").length() < 7) 6 else it },
        sound = o.getBoolean("sound"),
        vibrate = o.getBoolean("vibrate"),
        // Eski nusxalarda bu maydonlar yo‘q.
        height = o.optInt("height"),
        age = o.optInt("age"),
        muscles = o.optJSONObject("muscles")?.let { m -> m.keys().asSequence().associateWith { m.getString(it) } }.orEmpty(),
        goals = o.optJSONObject("goals")?.let { g -> g.keys().asSequence().associateWith { g.getDouble(it) } }.orEmpty(),
        showGoal = o.optBoolean("showGoal"),
        theme = o.optString("theme", "system"),
        todayPlan = o.optJSONObject("today")?.let { t ->
            fun names(key: String) = t.getJSONArray(key).let { a -> (0 until a.length()).map { a.getString(it) } }
            TodayPlan(t.getString("d"), names("b"), names("e"))
        },
    )
}

class Store(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "data.json"))

    var data by mutableStateOf(load())
        private set

    private fun load(): Data {
        if (!file.baseFile.exists()) return Data()
        return try {
            parseData(file.readFully().decodeToString())
        } catch (e: Exception) {
            // Buzilgan faylni ustidan yozib yubormaslik uchun nusxasini saqlaymiz.
            file.baseFile.copyTo(File(file.baseFile.path + ".broken"), overwrite = true)
            Data()
        }
    }

    fun update(change: (Data) -> Data) {
        data = change(data)
        val out = file.startWrite()
        try {
            out.write(data.toJson().toByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
        }
    }
}
