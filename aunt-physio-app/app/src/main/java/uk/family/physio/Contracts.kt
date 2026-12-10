package uk.family.physio

import android.net.Uri
import java.time.LocalDate
import java.time.LocalTime

// Contracts shared by the data layer, her screens and the family settings.
// Owned by the lead; agents implement or consume these, they don't change them.

enum class Level { EASY, NORMAL, HARDER }

/** How much of an exercise to do. */
data class Dose(val reps: Int, val holdSec: Int, val sides: Boolean, val repSec: Int)

/** One entry in the built-in library (assets/library.json). */
data class LibraryExercise(
    val id: String,
    val nameMl: String,
    val nameEn: String,
    val position: String,            // lying | sitting | standing
    val steps: List<String>,         // Malayalam, one short sentence each
    val stepsEn: List<String>,
    val cautions: List<String>,      // Malayalam "be careful" lines
    val cautionsEn: List<String>,
    val levels: Map<Level, Dose>,
    val placeholder: Boolean,        // true until a physio has checked it
)

/** The family's choice for one library exercise, in her order. */
data class PlanEntry(
    val id: String,
    val enabled: Boolean,
    val level: Level,
    val custom: Dose? = null,        // overrides the level's dose when set
)

enum class Feeling { BETTER, SAME, WORSE }

data class FeelingEntry(val date: LocalDate, val exerciseId: String?, val feeling: Feeling)

data class FamilySettings(
    val reminderTimes: List<LocalTime> = listOf(LocalTime.of(9, 0), LocalTime.of(18, 0)),
    val whatsAppNumber: String? = null,   // international format without +, e.g. 447700900123
    val callNumber: String? = null,       // tel: number for the Call family button
)

interface PlanRepo {
    fun library(): List<LibraryExercise>
    fun plan(): List<PlanEntry>
    fun savePlan(plan: List<PlanEntry>)
    /** Enabled exercises, in plan order, with the dose resolved (custom, else level). */
    fun todaysExercises(): List<Exercise>
}

interface MediaRepo {
    /** Video copied into app storage for this exercise, if any. */
    fun videoFor(id: String): Uri?
    /** Copy a picked video (content:// uri) into app storage, replacing any old one. */
    fun importVideo(id: String, source: Uri): Boolean
    fun removeVideo(id: String)
    /** Optional web link (NHS page, YouTube) opened outside the app. */
    fun linkFor(id: String): String?
    fun setLink(id: String, url: String?)
}

interface FeelingLog {
    fun record(entry: FeelingEntry)
    fun between(from: LocalDate, to: LocalDate): List<FeelingEntry>
}

interface SettingsRepo {
    fun load(): FamilySettings
    fun save(s: FamilySettings)
}

/** Builds the English one-page summary for a GP or physio. Pure: unit tested. */
interface ReportBuilder {
    fun build(
        from: LocalDate, to: LocalDate,
        exercises: List<Exercise>,
        doneByDay: Map<LocalDate, Set<String>>,
        feelings: List<FeelingEntry>,
    ): String
}

/** Everything the UI needs, created once in MainActivity. */
class AppServices(
    val plan: PlanRepo,
    val media: MediaRepo,
    val feelings: FeelingLog,
    val settings: SettingsRepo,
    val done: DoneStore,
    val report: ReportBuilder,
    val voice: Voice,
)
