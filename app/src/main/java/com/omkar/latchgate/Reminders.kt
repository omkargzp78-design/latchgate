package com.omkar.latchgate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

private const val CHANNEL_REMINDERS = "reminders"
private const val ACTION_REM_DONE = "com.omkar.latchgate.reminder.DONE"
private const val ACTION_REM_SNOOZE = "com.omkar.latchgate.reminder.SNOOZE"
private const val ACTION_REM_SKIP = "com.omkar.latchgate.reminder.SKIP"
private const val EXTRA_REMINDER_ID = "reminder_id"
private const val EXTRA_HABIT_ID = "habit_id"
private const val EXTRA_SNOOZE_MINS = "snooze_mins"

object ReminderScheduler {
    fun quietHours(prefs: Preferences): QuietHours = QuietHours.parse(prefs.option("quietHours"))
    fun remindersEnabled(prefs: Preferences): Boolean = prefs.option("remindersEnabled") != "false"

    suspend fun rescheduleAll(context: Context, repo: Repository) {
        val wm = WorkManager.getInstance(context.applicationContext)
        val prefs = repo.preferences.first()
        val masterOn = remindersEnabled(prefs)
        val quiet = quietHours(prefs)
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val habitsById = repo.dao.allHabits().associateBy { it.id }
        val reminders = repo.dao.allReminders()

        reminders.forEach { rem ->
            val workName = "reminder_${rem.id}"
            val habit = habitsById[rem.habitId]
            if (!masterOn || habit == null || rem.enabled != 1) {
                wm.cancelUniqueWork(workName)
                return@forEach
            }
            val next = nextReminderTriggerMillis(
                minuteOfDay = rem.minuteOfDay,
                daysMask = rem.daysMask,
                enabled = rem.enabled == 1,
                skippedDateKey = rem.skippedDateKey,
                snoozedUntilMillis = rem.snoozedUntil,
                isCompletedToday = habit.isCompletedToday && habit.lastSyncedAt >= dayStart(),
                quietHours = quiet,
                nowMillis = now,
                zone = zone
            )
            if (next == null) {
                wm.cancelUniqueWork(workName)
            } else {
                val delayMs = (next - now).coerceAtLeast(10_000L)
                val req = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf(EXTRA_REMINDER_ID to rem.id))
                    .build()
                wm.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, req)
            }
        }
    }

    fun cancelReminder(context: Context, reminderId: Long) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork("reminder_$reminderId")
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(1000 + reminderId.toInt()) }
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val remId = inputData.getLong(EXTRA_REMINDER_ID, 0L)
        if (remId <= 0L) return Result.success()
        val repo = (applicationContext as LatchApp).repository.await()
        val prefs = repo.preferences.first()
        if (!ReminderScheduler.remindersEnabled(prefs)) return Result.success()

        val rem = repo.dao.reminderById(remId) ?: return Result.success()
        val habit = repo.dao.byId(rem.habitId) ?: return Result.success()
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(now).atZone(zone)
        val todayKey = zdt.toLocalDate().toString()
        val quiet = ReminderScheduler.quietHours(prefs)

        val suppressed = rem.enabled != 1 ||
            rem.skippedDateKey == todayKey ||
            (habit.isCompletedToday && habit.lastSyncedAt >= dayStart()) ||
            quiet.inQuietHours(zdt.hour * 60 + zdt.minute)

        if (!suppressed) {
            showReminderNotification(applicationContext, rem, habit)
        }
        // Clear expired snooze and schedule next occurrence.
        if (rem.snoozedUntil in 1..now) repo.dao.snoozeReminder(rem.id, 0L)
        ReminderScheduler.rescheduleAll(applicationContext, repo)
        return Result.success()
    }

    private fun showReminderNotification(ctx: Context, rem: HabitReminder, habit: Habit) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return
        runCatching {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_REMINDERS, "Habit reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val open = PendingIntent.getActivity(
                ctx, (6000 + rem.id).toInt(),
                Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_START_TAB, "Today"),
                flags
            )
            val done = PendingIntent.getBroadcast(
                ctx, (6100 + rem.id).toInt(),
                Intent(ctx, ReminderActionReceiver::class.java)
                    .setAction(ACTION_REM_DONE)
                    .putExtra(EXTRA_REMINDER_ID, rem.id)
                    .putExtra(EXTRA_HABIT_ID, habit.id),
                flags
            )
            val snooze = PendingIntent.getBroadcast(
                ctx, (6200 + rem.id).toInt(),
                Intent(ctx, ReminderActionReceiver::class.java)
                    .setAction(ACTION_REM_SNOOZE)
                    .putExtra(EXTRA_REMINDER_ID, rem.id)
                    .putExtra(EXTRA_SNOOZE_MINS, 30),
                flags
            )
            val skip = PendingIntent.getBroadcast(
                ctx, (6300 + rem.id).toInt(),
                Intent(ctx, ReminderActionReceiver::class.java)
                    .setAction(ACTION_REM_SKIP)
                    .putExtra(EXTRA_REMINDER_ID, rem.id),
                flags
            )
            val n = Notification.Builder(ctx, CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.latch)
                .setContentTitle(habit.title)
                .setContentText("Scheduled habit reminder · tap to open")
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "Done", done).build())
                .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "Snooze 30m", snooze).build())
                .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "Skip", skip).build())
                .build()
            nm.notify(1000 + rem.id.toInt(), n)
        }
    }
}

private val remActionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Non-exported receiver handling explicit immutable PendingIntents from habit reminder notifications. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val remId = intent.getLongExtra(EXTRA_REMINDER_ID, 0L)
        val pending = goAsync()
        remActionScope.launch {
            try {
                val repo = (context.applicationContext as LatchApp).repository.await()
                val nm = context.getSystemService(NotificationManager::class.java)
                nm.cancel(1000 + remId.toInt())
                when (action) {
                    ACTION_REM_DONE -> {
                        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, 0L)
                        if (habitId > 0L) {
                            repo.dao.advance(habitId, null, dayStart())
                            repo.syncWidgets()
                        }
                    }
                    ACTION_REM_SNOOZE -> {
                        val mins = intent.getIntExtra(EXTRA_SNOOZE_MINS, 30)
                        if (remId > 0L) repo.dao.snoozeReminder(remId, snoozeTargetMillis(System.currentTimeMillis(), mins))
                    }
                    ACTION_REM_SKIP -> {
                        if (remId > 0L) repo.dao.skipReminder(remId, LocalDate.now().toString())
                    }
                }
                ReminderScheduler.rescheduleAll(context.applicationContext, repo)
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}
