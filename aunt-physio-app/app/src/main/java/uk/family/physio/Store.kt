package uk.family.physio

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

object ExerciseRepo {
    @Volatile private var cache: List<Exercise>? = null

    fun load(ctx: Context): List<Exercise> = cache ?: synchronized(this) {
        cache ?: parse(ctx.assets.open("exercises.json").bufferedReader().use { it.readText() })
            .also { cache = it }
    }

    fun parse(json: String): List<Exercise> {
        val arr = JSONObject(json).getJSONArray("exercises")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Exercise(
                id = o.getString("id"),
                nameMl = o.getString("nameMl"),
                nameEn = o.optString("nameEn"),
                howMl = o.getString("howMl"),
                howEn = o.optString("howEn"),
                position = o.optString("position", "lying"),
                reps = o.optInt("reps", 10),
                holdSec = o.optInt("holdSec", 0),
                sides = o.optBoolean("sides", false),
                repSec = o.optInt("repSec", 4),
            )
        }
    }
}

/** Which exercises were done on which day. Kept on the phone only. */
class DoneStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("done", Context.MODE_PRIVATE)
    private fun key(d: LocalDate) = "done_$d"

    fun doneOn(d: LocalDate): Set<String> = prefs.getStringSet(key(d), emptySet())!!.toSet()

    fun setDone(d: LocalDate, id: String, done: Boolean) {
        val s = doneOn(d).toMutableSet()
        if (done) s += id else s -= id
        prefs.edit().putStringSet(key(d), s).apply()
    }

    fun firstRunDone(): Boolean = prefs.getBoolean("first_run_done", false)
    fun setFirstRunDone() = prefs.edit().putBoolean("first_run_done", true).apply()
}
