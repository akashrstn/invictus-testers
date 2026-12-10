package uk.family.physio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class LogicTest {
    private fun ex(reps: Int = 3, hold: Int = 0, sides: Boolean = false, repSec: Int = 4) =
        Exercise("x", "പേര്", "Name", "ചെയ്യുക", "Do it", "lying", reps, hold, sides, repSec)

    @Test fun reminderLaterToday() {
        val now = LocalDateTime.of(2026, 12, 10, 8, 30)
        assertEquals(LocalDateTime.of(2026, 12, 10, 9, 0), Reminders.nextTrigger(now, LocalTime.of(9, 0)))
    }

    @Test fun reminderAlreadyPassedGoesToTomorrow() {
        val now = LocalDateTime.of(2026, 12, 10, 9, 0) // exactly at the time: fired already
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 0), Reminders.nextTrigger(now, LocalTime.of(9, 0)))
    }

    @Test fun reminderAcrossMonthEnd() {
        val now = LocalDateTime.of(2026, 12, 31, 19, 0)
        assertEquals(LocalDateTime.of(2027, 1, 1, 18, 0), Reminders.nextTrigger(now, LocalTime.of(18, 0)))
    }

    @Test fun eveningReminderSkippedWhenAllDone() {
        assertFalse(Reminders.shouldNotify(0, 7, 7))
        assertFalse(Reminders.shouldNotify(1, 7, 7))
        assertTrue(Reminders.shouldNotify(1, 3, 7))
    }

    @Test fun simpleRepsGiveIntroCountsAndWellDone() {
        val cues = GuidedSession.build(ex(reps = 3))
        assertEquals(listOf("intro_x", "num_1", "num_2", "num_3", "well_done"), cues.map { it.key })
        assertEquals("മൂന്ന്", cues[3].speech)
        assertEquals("3-ൽ 2", cues[2].caption)
        assertEquals(4000L, cues[1].waitMs)
    }

    @Test fun holdExercisesCountDownThenRelax() {
        val cues = GuidedSession.build(ex(reps = 2, hold = 5))
        assertEquals(listOf("intro_x", "num_1", "relax", "num_2", "relax", "well_done"), cues.map { it.key })
        assertTrue(cues[1].countdown)
        assertEquals(5000L, cues[1].waitMs)
    }

    @Test fun twoSidedDoesLeftThenRight() {
        val cues = GuidedSession.build(ex(reps = 2, sides = true))
        assertEquals(
            listOf("intro_x", "side_left", "num_1", "num_2", "side_right", "num_1", "num_2", "well_done"),
            cues.map { it.key })
        assertEquals(Ml.LEFT, cues[2].side)
        assertEquals(Ml.RIGHT, cues[5].side)
    }

    @Test fun malayalamNumbers() {
        assertEquals("ഒന്ന്", Ml.number(1))
        assertEquals("പത്ത്", Ml.number(10))
        assertEquals("25", Ml.number(25))
    }

    @Test fun praiseRotates() {
        val a = GuidedSession.build(ex(), 0).last().speech
        val b = GuidedSession.build(ex(), 1).last().speech
        assertTrue(a != b)
        assertEquals(a, GuidedSession.build(ex(), Ml.PRAISE.size).last().speech)
    }
}
