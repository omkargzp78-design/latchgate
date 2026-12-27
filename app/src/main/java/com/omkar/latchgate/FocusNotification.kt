package com.omkar.latchgate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val CHANNEL_DEEP_FOCUS = "deep_focus"
private const val NOTIFICATION_ID_FOCUS = 43
private const val ACTION_FOCUS_TOGGLE_PAUSE = "com.omkar.latchgate.focus.TOGGLE_PAUSE"
private const val ACTION_FOCUS_CANCEL = "com.omkar.latchgate.focus.CANCEL"

object FocusNotification {
    fun update(context: Context, prefs: Preferences) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val now = System.currentTimeMillis()
        val pomo = prefs.pomodoro()
        val quickEnd = prefs.number("end")

        val isPomo = pomo.isActive
        val isQuick = !isPomo && quickEnd > now
        if (!isPomo && !isQuick) {
            clear(context)
            return
        }
        if (!manager.areNotificationsEnabled()) return

        runCatching {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_DEEP_FOCUS, "Focus timer", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                }
            )
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val openIntent = Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_DEEP_FOCUS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val openPending = PendingIntent.getActivity(context, 4301, openIntent, flags)

            val cancelPending = PendingIntent.getBroadcast(
                context, 4302,
                Intent(context, FocusActionReceiver::class.java).setAction(ACTION_FOCUS_CANCEL),
                flags
            )

            val title: String
            val text: String
            val builder = Notification.Builder(context, CHANNEL_DEEP_FOCUS)
                .setSmallIcon(R.drawable.latch)
                .setContentIntent(openPending)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_PROGRESS)

            if (isPomo) {
                val phaseLabel = when (pomo.phase) {
                    FocusPhase.FOCUS -> "Focus"
                    FocusPhase.SHORT_BREAK -> "Short break"
                    else -> "Long break"
                }
                title = "${pomo.label} · C${pomo.currentCycle}/${pomo.totalCycles}"
                if (pomo.isPaused) {
                    val secs = (pomo.pausedRemainingMillis + 999L) / 1000L
                    text = "$phaseLabel paused · %02d:%02d left".format(secs / 60, secs % 60)
                    builder.setUsesChronometer(false)
                } else {
                    text = "$phaseLabel active"
                    builder.setWhen(pomo.phaseEndMillis)
                        .setShowWhen(true)
                        .setUsesChronometer(true)
                        .setChronometerCountDown(true)
                }
                val togglePending = PendingIntent.getBroadcast(
                    context, 4303,
                    Intent(context, FocusActionReceiver::class.java).setAction(ACTION_FOCUS_TOGGLE_PAUSE),
                    flags
                )
                builder.addAction(
                    Notification.Action.Builder(
                        null as android.graphics.drawable.Icon?,
                        if (pomo.isPaused) "Resume" else "Pause",
                        togglePending
                    ).build()
                )
            } else {
                title = "Focus session"
                text = "Tap to open Deep Focus"
                builder.setWhen(quickEnd)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            }
            builder.setContentTitle(title)
                .setContentText(text)
                .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "End", cancelPending).build())

            manager.notify(NOTIFICATION_ID_FOCUS, builder.build())
        }
    }

    fun clear(context: Context) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID_FOCUS) }
    }
}

private val focusActionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Non-exported receiver handling explicit immutable PendingIntents from the focus notification only. */
class FocusActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pending = goAsync()
        focusActionScope.launch {
            try {
                val repo = (context.applicationContext as LatchApp).repository.await()
                when (action) {
                    ACTION_FOCUS_TOGGLE_PAUSE -> repo.togglePomodoroPause(context.applicationContext)
                    ACTION_FOCUS_CANCEL -> {
                        repo.endPomodoro(context.applicationContext)
                        repo.cancelFocus(context.applicationContext)
                    }
                }
            } catch (_: Exception) {
                FocusNotification.clear(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
