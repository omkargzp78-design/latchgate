package com.omkar.latchgate

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private data class WidgetSnapshot(
    val locked: Boolean = false,
    val scheduled: List<Habit> = emptyList(),
    val doneCount: Int = 0,
    val streak: Int = 0,
    val passes: Int = 0,
    val minutes: Int = 0,
    val accentArgb: Int = 0xFF22C55E.toInt(),
    val focusLabel: String? = null
)

private const val ACTION_COMPLETE_HABIT = "com.omkar.latchgate.widget.COMPLETE_HABIT"
private const val ACTION_REFRESH = "com.omkar.latchgate.widget.REFRESH"
private const val EXTRA_HABIT_ID = "habit_id"

private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

object WidgetUpdater {
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val progressIds = manager.getAppWidgetIds(ComponentName(appContext, ProgressWidget::class.java))
        val checklistIds = manager.getAppWidgetIds(ComponentName(appContext, ChecklistWidget::class.java))
        if (progressIds.isEmpty() && checklistIds.isEmpty()) return
        widgetScope.launch {
            val snapshot = loadSnapshot(appContext)
            progressIds.forEach { id ->
                runCatching { manager.updateAppWidget(id, buildProgressViews(appContext, snapshot)) }
            }
            checklistIds.forEach { id ->
                runCatching { manager.updateAppWidget(id, buildChecklistViews(appContext, snapshot)) }
            }
        }
    }

    internal suspend fun refreshNow(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val progressIds = manager.getAppWidgetIds(ComponentName(appContext, ProgressWidget::class.java))
        val checklistIds = manager.getAppWidgetIds(ComponentName(appContext, ChecklistWidget::class.java))
        if (progressIds.isEmpty() && checklistIds.isEmpty()) return
        val snapshot = loadSnapshot(appContext)
        progressIds.forEach { id ->
            runCatching { manager.updateAppWidget(id, buildProgressViews(appContext, snapshot)) }
        }
        checklistIds.forEach { id ->
            runCatching { manager.updateAppWidget(id, buildChecklistViews(appContext, snapshot)) }
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        return try {
            val app = context.applicationContext as LatchApp
            val repo = app.repository.await()
            val today = LocalDate.now()
            val start = dayStart(today)
            repo.dao.reset(start)
            val prefs = repo.preferences.first()
            val habits = repo.dao.allHabits()
            val scheduled = habits.filter { scheduledOn(it.daysMask, today) }
            val done = scheduled.count { it.isCompletedToday }
            val passes = repo.dao.passCount()
            val minutes = repo.dao.minuteCount()
            val rewardDays = repo.dao.earnedLedger().map {
                Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
            }
            val habitDays = repo.dao.completionsSinceList(today.minusYears(1).toString())
                .mapNotNull { parseDateKey(it.dateKey) }
            val streak = computeGlobalStreak((rewardDays + habitDays).toSet(), today)
            val now = System.currentTimeMillis()
            val pomo = prefs.pomodoro()
            val quickEnd = prefs.number("end")
            val focusText = when {
                pomo.isActive -> {
                    val m = ((pomo.remainingMillis(now) + 59_999L) / 60_000L).coerceAtLeast(1L)
                    if (pomo.isPaused) "Paused · ${m}m"
                    else if (pomo.phase == FocusPhase.FOCUS) "Focus · ${m}m left"
                    else "Break · ${m}m left"
                }
                quickEnd > now -> {
                    val m = ((quickEnd - now + 59_999L) / 60_000L).coerceAtLeast(1L)
                    "Focus · ${m}m left"
                }
                else -> null
            }
            WidgetSnapshot(
                locked = false,
                scheduled = scheduled,
                doneCount = done,
                streak = streak,
                passes = passes,
                minutes = minutes,
                accentArgb = accentArgbFor(prefs),
                focusLabel = focusText
            )
        } catch (_: Exception) {
            WidgetSnapshot(locked = true)
        }
    }
}

private fun openAppIntent(context: Context, tab: String, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_START_TAB, tab)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return PendingIntent.getActivity(
        context, requestCode, intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

private fun refreshIntent(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, WidgetActionReceiver::class.java).setAction(ACTION_REFRESH)
    return PendingIntent.getBroadcast(
        context, requestCode, intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

private fun completeHabitIntent(context: Context, habitId: Long, requestCode: Int): PendingIntent {
    val intent = Intent(context, WidgetActionReceiver::class.java)
        .setAction(ACTION_COMPLETE_HABIT)
        .putExtra(EXTRA_HABIT_ID, habitId)
    return PendingIntent.getBroadcast(
        context, requestCode, intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

private fun drawProgressRingBitmap(context: Context, done: Int, total: Int, streak: Int, accentArgb: Int, locked: Boolean): Bitmap {
    val sizePx = (124 * context.resources.displayMetrics.density).toInt().coerceIn(220, 420)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val stroke = sizePx * 0.085f
    val inset = stroke * 1.1f
    val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)

    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = Color.argb(46, Color.red(accentArgb), Color.green(accentArgb), Color.blue(accentArgb))
    }
    canvas.drawArc(rect, -90f, 360f, false, trackPaint)

    val progress = when {
        locked -> 0f
        total <= 0 -> 0f
        else -> (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
    if (progress > 0f) {
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = stroke * 1.9f
            color = Color.argb(32, Color.red(accentArgb), Color.green(accentArgb), Color.blue(accentArgb))
        }
        canvas.drawArc(rect, -90f, 360f * progress, false, haloPaint)

        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = stroke
            color = accentArgb
        }
        canvas.drawArc(rect, -90f, 360f * progress, false, arcPaint)
    }

    val centerText = when {
        locked -> "—"
        total <= 0 -> "Rest"
        else -> "$done/$total"
    }
    val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F5F5F7")
        textSize = sizePx * if (total <= 0 && !locked) 0.19f else 0.23f
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (streak > 0 && !locked) accentArgb else Color.parseColor("#9999A4")
        textSize = sizePx * 0.10f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(centerText, sizePx / 2f, sizePx * 0.52f, valuePaint)
    canvas.drawText(if (locked) "Locked" else "${streak}d streak", sizePx / 2f, sizePx * 0.67f, subPaint)
    return bitmap
}

private fun buildProgressViews(context: Context, s: WidgetSnapshot): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_progress)
    views.setImageViewBitmap(
        R.id.widget_progress_ring,
        drawProgressRingBitmap(context, s.doneCount, s.scheduled.size, s.streak, s.accentArgb, s.locked)
    )
    if (s.locked) {
        views.setTextViewText(R.id.widget_progress_passes, "Unlock phone")
        views.setTextColor(R.id.widget_progress_passes, Color.parseColor("#9999A4"))
        views.setTextViewText(R.id.widget_progress_sub, "to view LatchGate")
    } else {
        views.setTextViewText(R.id.widget_progress_passes, "${s.passes}p · ${s.minutes}m")
        views.setTextColor(R.id.widget_progress_passes, s.accentArgb)
        views.setTextViewText(R.id.widget_progress_sub, s.focusLabel ?: "Tap to open")
    }
    views.setOnClickPendingIntent(R.id.widget_progress_root, openAppIntent(context, "Today", 1001))
    views.setOnClickPendingIntent(R.id.widget_progress_refresh, refreshIntent(context, 1002))
    return views
}

private val rowIds = intArrayOf(
    R.id.widget_row_0, R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3, R.id.widget_row_4
)
private val dotIds = intArrayOf(
    R.id.widget_dot_0, R.id.widget_dot_1, R.id.widget_dot_2, R.id.widget_dot_3, R.id.widget_dot_4
)
private val titleIds = intArrayOf(
    R.id.widget_title_0, R.id.widget_title_1, R.id.widget_title_2, R.id.widget_title_3, R.id.widget_title_4
)
private val statusIds = intArrayOf(
    R.id.widget_status_0, R.id.widget_status_1, R.id.widget_status_2, R.id.widget_status_3, R.id.widget_status_4
)

private fun buildChecklistViews(context: Context, s: WidgetSnapshot): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_checklist)
    views.setOnClickPendingIntent(R.id.widget_checklist_root, openAppIntent(context, "Today", 2001))
    views.setOnClickPendingIntent(R.id.widget_check_refresh, refreshIntent(context, 2002))

    if (s.locked) {
        views.setTextViewText(R.id.widget_check_count, "—")
        views.setTextViewText(R.id.widget_check_passes, "Locked")
        views.setTextColor(R.id.widget_check_passes, Color.parseColor("#9999A4"))
        views.setViewVisibility(R.id.widget_check_empty, View.VISIBLE)
        views.setTextViewText(R.id.widget_check_empty, "Unlock phone to view LatchGate")
        rowIds.forEach { views.setViewVisibility(it, View.GONE) }
        views.setViewVisibility(R.id.widget_check_more, View.GONE)
        return views
    }

    views.setTextViewText(R.id.widget_check_count, "${s.doneCount}/${s.scheduled.size}")
    views.setTextViewText(R.id.widget_check_passes, "${s.passes}p · ${s.minutes}m")
    views.setTextColor(R.id.widget_check_passes, s.accentArgb)

    if (s.scheduled.isEmpty()) {
        views.setViewVisibility(R.id.widget_check_empty, View.VISIBLE)
        views.setTextViewText(R.id.widget_check_empty, "No habits scheduled today · Tap to add")
        views.setOnClickPendingIntent(R.id.widget_check_empty, openAppIntent(context, "Habits", 2003))
        rowIds.forEach { views.setViewVisibility(it, View.GONE) }
        views.setViewVisibility(R.id.widget_check_more, View.GONE)
        return views
    }

    views.setViewVisibility(R.id.widget_check_empty, View.GONE)
    val visible = s.scheduled.take(rowIds.size)
    rowIds.indices.forEach { i ->
        if (i >= visible.size) {
            views.setViewVisibility(rowIds[i], View.GONE)
        } else {
            val h = visible[i]
            val hColor = habitColorArgb(h.colorIndex)
            views.setViewVisibility(rowIds[i], View.VISIBLE)
            views.setInt(dotIds[i], "setColorFilter", if (h.isCompletedToday) hColor else Color.argb(140, Color.red(hColor), Color.green(hColor), Color.blue(hColor)))
            views.setTextViewText(titleIds[i], h.title)
            views.setTextColor(titleIds[i], Color.parseColor(if (h.isCompletedToday) "#9999A4" else "#F5F5F7"))
            val status = when {
                h.isCompletedToday -> "✓"
                h.category == Category.FOCUS_TIMER -> "${h.targetValue}m ▶"
                h.category == Category.GOOD_APP -> "${h.currentValue}/${h.targetValue}m"
                h.targetValue > 1 -> "${h.currentValue}/${h.targetValue}"
                else -> "+${h.rewardMinutes}m"
            }
            views.setTextViewText(statusIds[i], status)
            views.setTextColor(statusIds[i], if (h.isCompletedToday) hColor else s.accentArgb)

            val clickIntent = when {
                h.isCompletedToday -> openAppIntent(context, "Today", 2100 + i)
                h.category == Category.MANUAL || h.category == Category.HEALTH || h.category == Category.DEV_CUSTOM ->
                    completeHabitIntent(context, h.id, 2200 + i)
                h.category == Category.GOOD_APP -> {
                    val launch = context.packageManager.getLaunchIntentForPackage(h.targetPackageName.orEmpty())
                    if (launch != null) {
                        PendingIntent.getActivity(
                            context, 2300 + i, launch,
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                        )
                    } else openAppIntent(context, "Today", 2100 + i)
                }
                else -> openAppIntent(context, "Today", 2100 + i)
            }
            views.setOnClickPendingIntent(rowIds[i], clickIntent)
        }
    }

    val remaining = s.scheduled.size - visible.size
    if (remaining > 0) {
        views.setViewVisibility(R.id.widget_check_more, View.VISIBLE)
        views.setTextViewText(R.id.widget_check_more, "+$remaining more in LatchGate")
        views.setOnClickPendingIntent(R.id.widget_check_more, openAppIntent(context, "Today", 2004))
    } else {
        views.setViewVisibility(R.id.widget_check_more, View.GONE)
    }
    return views
}

class ProgressWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refresh(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) {
        WidgetUpdater.refresh(context)
    }
}

class ChecklistWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refresh(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) {
        WidgetUpdater.refresh(context)
    }
}

/** Non-exported receiver handling explicit immutable PendingIntents from LatchGate widgets only. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pending = goAsync()
        widgetScope.launch {
            try {
                when (action) {
                    ACTION_COMPLETE_HABIT -> {
                        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, 0L)
                        if (habitId > 0L) {
                            val app = context.applicationContext as LatchApp
                            val repo = app.repository.await()
                            val habit = repo.dao.byId(habitId)
                            if (habit != null && habit.category in listOf(Category.MANUAL, Category.HEALTH, Category.DEV_CUSTOM)) {
                                repo.dao.advance(habitId, null, dayStart())
                            }
                        }
                    }
                    ACTION_REFRESH -> Unit
                }
                WidgetUpdater.refreshNow(context)
            } catch (_: Exception) {
                WidgetUpdater.refreshNow(context)
            } finally {
                pending.finish()
            }
        }
    }
}
