package uk.family.physio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

class DataTest {
    private val lib: List<LibraryExercise> by lazy {
        parseLibrary(File("src/main/assets/library.json").readText(Charsets.UTF_8))
    }

    @Test fun libraryParsesWithAllLevels() {
        assertEquals(
            listOf("ankle_pumps", "buttock_squeeze", "heel_slides", "leg_slide_out",
                "sit_to_stand", "standing_side_raise", "standing_march"),
            lib.map { it.id })
        for (e in lib) {
            assertEquals(e.id, Level.values().toSet(), e.levels.keys)
            assertTrue(e.id, e.steps.size in 2..4)
            assertEquals(e.id, e.steps.size, e.stepsEn.size)
            assertTrue(e.id, e.cautions.size in 1..2)
            assertEquals(e.id, e.cautions.size, e.cautionsEn.size)
            assertTrue(e.id, e.placeholder)
            assertTrue(e.id, e.nameMl.isNotBlank() && e.nameEn.isNotBlank())
            assertTrue(e.id, e.position in setOf("lying", "sitting", "standing"))
            val easy = e.levels.getValue(Level.EASY)
            val normal = e.levels.getValue(Level.NORMAL)
            val harder = e.levels.getValue(Level.HARDER)
            assertTrue(e.id, easy.reps < normal.reps && normal.reps < harder.reps)
        }
        val heel = lib.first { it.id == "heel_slides" }
        assertEquals(Dose(reps = 10, holdSec = 0, sides = true, repSec = 5), heel.levels[Level.NORMAL])
        val squeeze = lib.first { it.id == "buttock_squeeze" }
        assertEquals(5, squeeze.levels.getValue(Level.NORMAL).holdSec)
        // Safety wording kept.
        assertTrue(lib.first { it.id == "standing_march" }.cautionsEn.any { "hip height" in it })
        assertTrue(lib.first { it.id == "standing_march" }.stepsEn.any { "worktop" in it })
        assertTrue(lib.first { it.id == "sit_to_stand" }.stepsEn.any { "sit up slowly" in it })
    }

    @Test fun defaultPlanIsEverythingAtNormalInOrder() {
        val ex = resolveExercises(lib, mergePlan(lib, null))
        assertEquals(lib.map { it.id }, ex.map { it.id })
        assertTrue(ex.all { it.level == Level.NORMAL })
        val heel = ex.first { it.id == "heel_slides" }
        assertEquals(10, heel.reps)
        assertTrue(heel.sides)
        assertEquals(heel.steps.joinToString(" "), heel.howMl)
        assertEquals(heel.stepsEn.joinToString(" "), heel.howEn)
        assertFalse(heel.cautions.isEmpty())
    }

    @Test fun disabledSkippedCustomWinsOrderKept() {
        val plan = listOf(
            PlanEntry("standing_march", enabled = true, level = Level.EASY),
            PlanEntry("ankle_pumps", enabled = false, level = Level.NORMAL),
            PlanEntry("heel_slides", enabled = true, level = Level.HARDER, custom = Dose(7, 2, false, 6)),
            PlanEntry("not_in_library", enabled = true, level = Level.NORMAL),
        )
        val ex = resolveExercises(lib, plan)
        assertEquals(listOf("standing_march", "heel_slides"), ex.map { it.id })
        assertEquals(lib.first { it.id == "standing_march" }.levels.getValue(Level.EASY).reps, ex[0].reps)
        assertEquals(Level.EASY, ex[0].level)
        assertEquals(7, ex[1].reps)
        assertEquals(2, ex[1].holdSec)
        assertFalse(ex[1].sides)
        assertEquals(6, ex[1].repSec)
        assertEquals(Level.HARDER, ex[1].level)
    }

    @Test fun planRoundTripsAndMergeAddsNewExercisesOff() {
        val plan = listOf(
            PlanEntry("heel_slides", true, Level.HARDER, Dose(8, 0, true, 5)),
            PlanEntry("ankle_pumps", false, Level.EASY),
        )
        assertEquals(plan, parsePlan(planToJson(plan)))
        val merged = mergePlan(lib, plan)
        assertEquals(lib.size, merged.size)
        assertEquals(plan, merged.take(2))
        assertTrue(merged.drop(2).none { it.enabled })
    }

    @Test fun feelingsRoundTripAndPrune() {
        val today = LocalDate.of(2026, 12, 10)
        val list = listOf(
            FeelingEntry(today.minusDays(400), null, Feeling.SAME),
            FeelingEntry(today.minusDays(1), "heel_slides", Feeling.WORSE),
            FeelingEntry(today, null, Feeling.BETTER),
        )
        assertEquals(list, parseFeelings(feelingsToJson(list)))
        assertEquals(list.drop(1), pruneFeelings(list, today))
        assertTrue(parseFeelings("not json").isEmpty())
    }

    @Test fun timesRoundTrip() {
        val t = listOf(LocalTime.of(9, 0), LocalTime.of(18, 30))
        assertEquals("09:00,18:30", timesToString(t))
        assertEquals(t, parseTimes("18:30, 09:00,bad"))
        assertTrue(parseTimes("").isEmpty())
    }

    @Test fun reportCountsDaysExercisesAndWorseDates() {
        val from = LocalDate.of(2026, 12, 1)
        val to = LocalDate.of(2026, 12, 4) // 4 days
        val ex = resolveExercises(lib, listOf(
            PlanEntry("heel_slides", true, Level.NORMAL),
            PlanEntry("buttock_squeeze", true, Level.NORMAL),
        ))
        val done = mapOf(
            from to setOf("heel_slides", "buttock_squeeze"),           // all
            from.plusDays(1) to setOf("heel_slides"),                  // some
            from.plusDays(2) to setOf("ankle_pumps"),                  // not in plan: none
            from.minusDays(1) to setOf("heel_slides", "buttock_squeeze"), // outside range
        )
        val feelings = listOf(
            FeelingEntry(from, null, Feeling.BETTER),
            FeelingEntry(from.plusDays(1), null, Feeling.WORSE),
            FeelingEntry(from.plusDays(3), "heel_slides", Feeling.WORSE),
            FeelingEntry(from.plusDays(3), null, Feeling.SAME),
            FeelingEntry(from.minusDays(5), null, Feeling.WORSE), // outside range
        )
        val r = TextReportBuilder().build(from, to, ex, done, feelings)
        assertTrue(r, r.startsWith("Home exercise summary"))
        assertTrue(r, "1 Dec 2026 to 4 Dec 2026 (4 days)" in r)
        assertTrue(r, "Days with all exercises done: 1" in r)
        assertTrue(r, "Days with some exercises done: 1" in r)
        assertTrue(r, "Days with no exercises done: 2" in r)
        assertTrue(r, "Heel slides: 10 each leg, done 2 of 4 days" in r)
        assertTrue(r, "Buttock squeeze: 10 times, hold 5 sec, done 1 of 4 days" in r)
        assertTrue(r, "Better: 1, Same: 1, Worse: 2" in r)
        assertTrue(r, "Felt worse on: 2 Dec 2026, 4 Dec 2026" in r)
        assertFalse(r, "26 Nov" in r)
        assertTrue(r, "please review the exercises and doses" in r)
    }

    @Test fun reportWithNoFeelings() {
        val d = LocalDate.of(2026, 12, 1)
        val r = TextReportBuilder().build(d, d, emptyList(), emptyMap(), emptyList())
        assertTrue(r, "No answers recorded." in r)
        assertTrue(r, "Days with no exercises done: 1" in r)
    }
}
