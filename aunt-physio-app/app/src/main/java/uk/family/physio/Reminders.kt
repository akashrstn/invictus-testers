package uk.family.physio

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Reminder times. PLACEHOLDER: change these to suit her day. */
val REMINDER_TIMES: List<LocalTime> = listOf(LocalTime.of(9, 0), LocalTime.of(18, 0))

object Reminders {
    const val CHANNEL = "exercise_reminders"
    private const val EXTRA_SLOT = "slot"

    /** Next time [at] occurs strictly after [now]. Pure, unit tested. */
    fun nextTrigger(now: LocalDateTime, at: LocalTime): LocalDateTime {
        val today = LocalDateTime.of(now.toLocalDate(), at)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** Morning reminder always; later ones only if she hasn't finished. Pure, unit tested. */
    fun shouldNotify(slot: Int, doneCount: Int, total: Int): Boolean =
        slot == 0 || doneCount < total

    fun scheduleAll(ctx: Context) {
        REMINDER_TIMES.indices.forEach { schedule(ctx, it) }
    }

    fun schedule(ctx: Context, slot: Int) {
        val at = REMINDER_TIMES.getOrNull(slot) ?: return
        val whenLocal = nextTrigger(LocalDateTime.now(), at)
        val millis = whenLocal.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, slot,
            Intent(ctx, ReminderReceiver::class.java).putExtra(EXTRA_SLOT, slot),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val exactOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exactOk) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "വ്യായാമം ഓർമ്മിപ്പിക്കൽ", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Exercise reminders" }
            )
        }
    }

    fun show(ctx: Context, slot: Int) {
        val exercises = ExerciseRepo.load(ctx)
        val done = DoneStore(ctx).doneOn(LocalDate.now()).count { id -> exercises.any { it.id == id } }
        if (!shouldNotify(slot, done, exercises.size)) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 100, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = if (done == 0) "ഇന്നത്തെ വ്യായാമങ്ങൾ ചെയ്യാം. ഇവിടെ തൊടുക."
        else "ഇന്ന് ${Ml.of(done, exercises.size)} കഴിഞ്ഞു. ബാക്കി ചെയ്യാം."
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("വ്യായാമം ചെയ്യാൻ സമയമായി")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(1000 + slot, n) } catch (_: SecurityException) {}
    }

    class ReminderReceiver : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val slot = intent.getIntExtra(EXTRA_SLOT, 0)
            show(ctx, slot)
            schedule(ctx, slot) // same time tomorrow
        }
    }

    /** Re-arms reminders after a restart, an app update, or a clock/time-zone change. */
    class RescheduleReceiver : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) = scheduleAll(ctx)
    }
}
