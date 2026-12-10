package uk.family.physio

/** One exercise. Pure data so the guided-session logic can be unit tested. */
data class Exercise(
    val id: String,
    val nameMl: String,
    val nameEn: String,
    val howMl: String,
    val howEn: String,
    val position: String,
    val reps: Int,
    val holdSec: Int,
    val sides: Boolean,
    val repSec: Int,
    /** Numbered how-to steps shown on the exercise screen (Malayalam), and English for the family. */
    val steps: List<String> = emptyList(),
    val stepsEn: List<String> = emptyList(),
    /** "Be careful" lines (Malayalam / English). */
    val cautions: List<String> = emptyList(),
    val cautionsEn: List<String> = emptyList(),
    /** Which library level this dose came from. */
    val level: Level = Level.NORMAL,
)

/**
 * One spoken step of a guided session.
 * [key] names an optional recorded clip (assets/audio/<key>.mp3); [speech] is the TTS fallback.
 * After speaking, the runner waits [waitMs]. If [countdown] is true the big number counts
 * down the seconds of the wait (hold exercises); otherwise it shows [big].
 */
data class Cue(
    val key: String,
    val speech: String,
    val big: String,
    val caption: String,
    val side: String?,
    val waitMs: Long,
    val countdown: Boolean = false,
)

object Ml {
    private val numbers = listOf(
        "ഒന്ന്", "രണ്ട്", "മൂന്ന്", "നാല്", "അഞ്ച്", "ആറ്", "ഏഴ്", "എട്ട്", "ഒമ്പത്", "പത്ത്",
        "പതിനൊന്ന്", "പന്ത്രണ്ട്", "പതിമൂന്ന്", "പതിനാല്", "പതിനഞ്ച്",
        "പതിനാറ്", "പതിനേഴ്", "പതിനെട്ട്", "പത്തൊമ്പത്", "ഇരുപത്",
    )
    fun number(n: Int): String = numbers.getOrNull(n - 1) ?: n.toString()

    const val LEFT = "ഇടത് കാൽ"
    const val RIGHT = "വലത് കാൽ"
    const val GET_READY = "തയ്യാറാകൂ"
    const val HOLD = "അങ്ങനെ തന്നെ വെക്കൂ"
    const val RELAX = "അയച്ചു വിടൂ"
    const val WELL_DONE = "നന്നായി ചെയ്തു"
    /** Warm praise, rotated after each exercise so it doesn't feel mechanical. */
    val PRAISE = listOf("നന്നായി ചെയ്തു!", "വളരെ നന്നായി!", "ഗംഭീരം!", "അങ്ങനെ തന്നെ!", "ഒന്നുകൂടി കഴിഞ്ഞു!")
    const val ALL_DONE = "ഇന്നത്തെ എല്ലാ വ്യായാമങ്ങളും കഴിഞ്ഞു. നന്നായി ചെയ്തു!"

    /** "10-ൽ 6" = 6 of 10 */
    fun of(n: Int, total: Int) = "$total-ൽ $n"
    fun repsLabel(e: Exercise): String {
        val base = if (e.sides) "ഓരോ കാലിനും ${e.reps} തവണ" else "${e.reps} തവണ"
        return if (e.holdSec > 0) "$base · ${e.holdSec} സെക്കൻഡ് പിടിക്കുക" else base
    }
}

object GuidedSession {
    const val RELAX_MS = 2500L
    const val SIDE_PAUSE_MS = 4000L
    /** Time to put the phone down and get into position. Shown as a countdown. */
    const val GET_READY_MS = 10_000L

    fun build(e: Exercise, praiseIndex: Int = 0): List<Cue> {
        val cues = mutableListOf<Cue>()
        cues += Cue("intro_${e.id}", "${e.nameMl}. ${e.howMl}", "", Ml.GET_READY, null, GET_READY_MS, countdown = true)
        val sides: List<Pair<String?, String?>> =
            if (e.sides) listOf("side_left" to Ml.LEFT, "side_right" to Ml.RIGHT) else listOf(null to null)
        for ((sideKey, sideText) in sides) {
            if (sideKey != null && sideText != null) {
                cues += Cue(sideKey, sideText, "", sideText, sideText, SIDE_PAUSE_MS, countdown = true)
            }
            for (i in 1..e.reps) {
                val caption = Ml.of(i, e.reps)
                if (e.holdSec > 0) {
                    cues += Cue("num_$i", "${Ml.number(i)}. ${Ml.HOLD}", "$i", caption, sideText,
                        e.holdSec * 1000L, countdown = true)
                    cues += Cue("relax", Ml.RELAX, "$i", caption, sideText, RELAX_MS)
                } else {
                    cues += Cue("num_$i", Ml.number(i), "$i", caption, sideText,
                        maxOf(1, e.repSec) * 1000L)
                }
            }
        }
        val praise = Ml.PRAISE[Math.floorMod(praiseIndex, Ml.PRAISE.size)]
        cues += Cue("well_done", praise, "✓", praise, null, 1200)
        return cues
    }
}
