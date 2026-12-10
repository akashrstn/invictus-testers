package uk.family.physio

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------------------------------------
// Pure parsing and logic (no Android types), unit tested in DataTest.
// ---------------------------------------------------------------------------------------------

private fun JSONArray?.strings(): List<String> {
    if (this == null) return emptyList()
    return (0 until length()).map { optString(it) }.filter { it.isNotBlank() }
}

private fun parseLevel(s: String?): Level? = Level.values().firstOrNull { it.name == s }

private fun parseDose(o: JSONObject): Dose = Dose(
    reps = o.optInt("reps", 10),
    holdSec = o.optInt("holdSec", 0),
    sides = o.optBoolean("sides", false),
    repSec = o.optInt("repSec", 4),
)

private fun doseToJson(d: Dose): JSONObject = JSONObject()
    .put("reps", d.reps)
    .put("holdSec", d.holdSec)
    .put("sides", d.sides)
    .put("repSec", d.repSec)

/** Parses assets/library.json. */
internal fun parseLibrary(json: String): List<LibraryExercise> {
    val arr = JSONObject(json).getJSONArray("exercises")
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val levels = mutableMapOf<Level, Dose>()
        val lv = o.optJSONObject("levels")
        if (lv != null) {
            for (level in Level.values()) {
                val d = lv.optJSONObject(level.name)
                if (d != null) levels[level] = parseDose(d)
            }
        }
        LibraryExercise(
            id = o.getString("id"),
            nameMl = o.getString("nameMl"),
            nameEn = o.optString("nameEn", ""),
            position = o.optString("position", "lying"),
            steps = o.optJSONArray("steps").strings(),
            stepsEn = o.optJSONArray("stepsEn").strings(),
            cautions = o.optJSONArray("cautions").strings(),
            cautionsEn = o.optJSONArray("cautionsEn").strings(),
            levels = levels,
            placeholder = o.optBoolean("placeholder", true),
        )
    }
}

/** Every library exercise, enabled, at NORMAL, in library order. */
internal fun defaultPlan(lib: List<LibraryExercise>): List<PlanEntry> =
    lib.map { PlanEntry(it.id, enabled = true, level = Level.NORMAL) }

internal fun planToJson(plan: List<PlanEntry>): String {
    val arr = JSONArray()
    for (p in plan) {
        val o = JSONObject()
            .put("id", p.id)
            .put("enabled", p.enabled)
            .put("level", p.level.name)
        val c = p.custom
        if (c != null) o.put("custom", doseToJson(c))
        arr.put(o)
    }
    return arr.toString()
}

internal fun parsePlan(json: String): List<PlanEntry> {
    val arr = JSONArray(json)
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val c = o.optJSONObject("custom")
        PlanEntry(
            id = o.getString("id"),
            enabled = o.optBoolean("enabled", true),
            level = parseLevel(o.optString("level")) ?: Level.NORMAL,
            custom = if (c != null) parseDose(c) else null,
        )
    }
}

/**
 * Keeps the saved plan's order and choices, drops entries no longer in the library
 * (and duplicates), and appends library exercises the plan doesn't know yet, switched off.
 * With no saved plan, returns the default plan.
 */
internal fun mergePlan(lib: List<LibraryExercise>, saved: List<PlanEntry>?): List<PlanEntry> {
    if (saved == null) return defaultPlan(lib)
    val ids = lib.map { it.id }.toSet()
    val seen = mutableSetOf<String>()
    val kept = saved.filter { it.id in ids && seen.add(it.id) }
    val added = lib.filter { it.id !in seen }.map { PlanEntry(it.id, enabled = false, level = Level.NORMAL) }
    return kept + added
}

/** The dose for one plan entry: custom, else its level, else NORMAL, else a gentle fallback. */
fun resolveDose(lib: LibraryExercise, entry: PlanEntry): Dose =
    entry.custom ?: lib.levels[entry.level] ?: lib.levels[Level.NORMAL]
        ?: lib.levels.values.firstOrNull() ?: Dose(reps = 5, holdSec = 0, sides = false, repSec = 4)

/** Enabled entries, in plan order, turned into Exercises with the dose resolved. */
internal fun resolveExercises(lib: List<LibraryExercise>, plan: List<PlanEntry>): List<Exercise> {
    val byId = lib.associateBy { it.id }
    return plan.filter { it.enabled }.mapNotNull { p ->
        val l = byId[p.id] ?: return@mapNotNull null
        val d = resolveDose(l, p)
        Exercise(
            id = l.id,
            nameMl = l.nameMl,
            nameEn = l.nameEn,
            howMl = l.steps.joinToString(" "),
            howEn = l.stepsEn.joinToString(" "),
            position = l.position,
            reps = d.reps,
            holdSec = d.holdSec,
            sides = d.sides,
            repSec = d.repSec,
            steps = l.steps,
            stepsEn = l.stepsEn,
            cautions = l.cautions,
            cautionsEn = l.cautionsEn,
            level = p.level,
        )
    }
}

internal fun feelingsToJson(list: List<FeelingEntry>): String {
    val arr = JSONArray()
    for (f in list) {
        val o = JSONObject().put("date", f.date.toString()).put("feeling", f.feeling.name)
        if (f.exerciseId != null) o.put("ex", f.exerciseId)
        arr.put(o)
    }
    return arr.toString()
}

internal fun parseFeelings(json: String?): List<FeelingEntry> {
    if (json.isNullOrBlank()) return emptyList()
    val arr = try { JSONArray(json) } catch (e: Exception) { return emptyList() }
    val out = mutableListOf<FeelingEntry>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val date = try { LocalDate.parse(o.optString("date")) } catch (e: Exception) { null } ?: continue
        val feeling = Feeling.values().firstOrNull { it.name == o.optString("feeling") } ?: continue
        val ex = if (o.has("ex") && !o.isNull("ex")) o.optString("ex") else null
        out += FeelingEntry(date, ex, feeling)
    }
    return out
}

/** Keeps only the last 365 days (counting back from [today]). */
internal fun pruneFeelings(list: List<FeelingEntry>, today: LocalDate): List<FeelingEntry> {
    val oldest = today.minusDays(364)
    return list.filter { !it.date.isBefore(oldest) }
}

internal fun timesToString(times: List<LocalTime>): String =
    times.joinToString(",") { String.format(Locale.US, "%02d:%02d", it.hour, it.minute) }

internal fun parseTimes(s: String): List<LocalTime> =
    s.split(",").map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull {
        try { LocalTime.parse(it) } catch (e: Exception) { null }
    }.distinct().sorted()

// ---------------------------------------------------------------------------------------------
// Android-backed repositories.
// ---------------------------------------------------------------------------------------------

/** Library from assets/library.json (cached), plan in SharedPreferences as JSON. */
class JsonPlanRepo(ctx: Context) : PlanRepo {
    private val app = ctx.applicationContext
    private val prefs = app.getSharedPreferences("plan", Context.MODE_PRIVATE)

    override fun library(): List<LibraryExercise> = cache ?: synchronized(Companion) {
        cache ?: parseLibrary(app.assets.open("library.json").bufferedReader().use { it.readText() })
            .also { cache = it }
    }

    override fun plan(): List<PlanEntry> {
        val raw = prefs.getString(KEY, null)
        val saved = if (raw == null) null else try { parsePlan(raw) } catch (e: Exception) { null }
        return mergePlan(library(), saved)
    }

    override fun savePlan(plan: List<PlanEntry>) {
        prefs.edit().putString(KEY, planToJson(plan)).apply()
    }

    override fun todaysExercises(): List<Exercise> = resolveExercises(library(), plan())

    companion object {
        private const val KEY = "plan_json"
        @Volatile private var cache: List<LibraryExercise>? = null
    }
}

/** Videos copied into filesDir/videos/<id>.mp4; web links in SharedPreferences. */
class FileMediaRepo(ctx: Context) : MediaRepo {
    private val app = ctx.applicationContext
    private val prefs = app.getSharedPreferences("media", Context.MODE_PRIVATE)
    private val dir = File(app.filesDir, "videos")

    private fun fileFor(id: String) = File(dir, "$id.mp4")

    override fun videoFor(id: String): Uri? {
        val f = fileFor(id)
        return if (f.exists() && f.length() > 0) Uri.fromFile(f) else null
    }

    /** Blocking file copy: call it off the main thread for long videos. */
    override fun importVideo(id: String, source: Uri): Boolean {
        dir.mkdirs()
        val tmp = File(dir, "$id.mp4.tmp")
        return try {
            val input = app.contentResolver.openInputStream(source) ?: return false
            input.use { ins -> tmp.outputStream().use { out -> ins.copyTo(out) } }
            if (tmp.length() == 0L) {
                tmp.delete()
                return false
            }
            val target = fileFor(id)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            true
        } catch (e: Exception) {
            tmp.delete()
            false
        }
    }

    override fun removeVideo(id: String) {
        fileFor(id).delete()
    }

    override fun linkFor(id: String): String? = prefs.getString("link_$id", null)?.takeIf { it.isNotBlank() }

    override fun setLink(id: String, url: String?) {
        val e = prefs.edit()
        if (url.isNullOrBlank()) e.remove("link_$id") else e.putString("link_$id", url.trim())
        e.apply()
    }
}

/** How-did-that-feel answers, as a JSON array in SharedPreferences, last 365 days only. */
class PrefsFeelingLog(ctx: Context) : FeelingLog {
    private val prefs = ctx.applicationContext.getSharedPreferences("feelings", Context.MODE_PRIVATE)

    private fun all(): List<FeelingEntry> = parseFeelings(prefs.getString(KEY, null))

    override fun record(entry: FeelingEntry) {
        synchronized(this) {
            val list = pruneFeelings(all() + entry, LocalDate.now())
            prefs.edit().putString(KEY, feelingsToJson(list)).apply()
        }
    }

    override fun between(from: LocalDate, to: LocalDate): List<FeelingEntry> =
        all().filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.sortedBy { it.date }

    private companion object { const val KEY = "feelings_json" }
}

/** Reminder times ("HH:mm" list) and family phone numbers. */
class PrefsSettingsRepo(ctx: Context) : SettingsRepo {
    private val prefs = ctx.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override fun load(): FamilySettings {
        val defaults = FamilySettings()
        val raw = prefs.getString("times", null)
        return FamilySettings(
            reminderTimes = if (raw == null) defaults.reminderTimes else parseTimes(raw),
            whatsAppNumber = prefs.getString("whatsapp", null)?.takeIf { it.isNotBlank() },
            callNumber = prefs.getString("call", null)?.takeIf { it.isNotBlank() },
        )
    }

    override fun save(s: FamilySettings) {
        val e = prefs.edit().putString("times", timesToString(s.reminderTimes))
        if (s.whatsAppNumber.isNullOrBlank()) e.remove("whatsapp") else e.putString("whatsapp", s.whatsAppNumber.trim())
        if (s.callNumber.isNullOrBlank()) e.remove("call") else e.putString("call", s.callNumber.trim())
        e.apply()
    }
}

/** Plain-English one-page summary for a GP or physio. */
class TextReportBuilder : ReportBuilder {
    private val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    override fun build(
        from: LocalDate, to: LocalDate,
        exercises: List<Exercise>,
        doneByDay: Map<LocalDate, Set<String>>,
        feelings: List<FeelingEntry>,
    ): String {
        val days = mutableListOf<LocalDate>()
        var d = from
        while (!d.isAfter(to)) { days += d; d = d.plusDays(1) }
        val ids = exercises.map { it.id }.toSet()

        var all = 0; var some = 0; var none = 0
        for (day in days) {
            val done = (doneByDay[day] ?: emptySet()).intersect(ids)
            when {
                ids.isNotEmpty() && done.size == ids.size -> all++
                done.isNotEmpty() -> some++
                else -> none++
            }
        }

        val sb = StringBuilder()
        sb.append("Home exercise summary\n")
        sb.append("${dateFmt.format(from)} to ${dateFmt.format(to)} (${days.size} days)\n\n")
        sb.append("Days with all exercises done: $all\n")
        sb.append("Days with some exercises done: $some\n")
        sb.append("Days with no exercises done: $none\n\n")

        sb.append("Exercises (current dose per session):\n")
        if (exercises.isEmpty()) sb.append("- None in the plan.\n")
        for (e in exercises) {
            val count = days.count { doneByDay[it]?.contains(e.id) == true }
            sb.append("- ${e.nameEn.ifBlank { e.id }}: ${doseText(e)}, done $count of ${days.size} days")
            sb.append(" (${e.level.name.lowercase(Locale.ENGLISH)} level)\n")
        }

        val inRange = feelings.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
        sb.append("\nHow it felt after exercising (her answers):\n")
        if (inRange.isEmpty()) {
            sb.append("No answers recorded.\n")
        } else {
            val better = inRange.count { it.feeling == Feeling.BETTER }
            val same = inRange.count { it.feeling == Feeling.SAME }
            val worse = inRange.count { it.feeling == Feeling.WORSE }
            sb.append("Better: $better, Same: $same, Worse: $worse\n")
            val worseDates = inRange.filter { it.feeling == Feeling.WORSE }.map { it.date }.distinct().sorted()
            if (worseDates.isNotEmpty()) {
                sb.append("Felt worse on: ${worseDates.joinToString(", ") { dateFmt.format(it) }}\n")
            }
        }

        sb.append("\nThis is a family-made app; please review the exercises and doses.\n")
        return sb.toString()
    }

    private fun doseText(e: Exercise): String {
        val base = if (e.sides) "${e.reps} each leg" else "${e.reps} times"
        return if (e.holdSec > 0) "$base, hold ${e.holdSec} sec" else base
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
