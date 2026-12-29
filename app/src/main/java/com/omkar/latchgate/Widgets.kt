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
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong

private data class WidgetSnapshot(
    val locked: Boolean = false,
    val privacyMode: Boolean = false,
    val scheduled: List<Habit> = emptyList(),
    val doneCount: Int = 0,
    val streak: Int = 0,
    val consistency7d: Int = 0,
    val heatmapCounts: Map<LocalDate, Int> = emptyMap(),
    val maxDayCount: Int = 1,
    val passes: Int = 0,
    val minutes: Int = 0,
    val accentArgb: Int = 0xFF22C55E.toInt(),
    val paused: Boolean = false,
    val monitoring: Boolean = false,
    val activeScheduleName: String? = null,
    val activeSessionLabel: String? = null,
    val focusLabel: String? = null,
    val focusPhaseText: String = "DEEP FOCUS",
    val focusTimeText: String = "Ready",
    val focusCycleText: String = "",
    val focusButtonText: String = "Start",
    val focusCanToggle: Boolean = true
)

private const val ACTION_COMPLETE_HABIT = "com.omkar.latchgate.widget.COMPLETE_HABIT"
private const val ACTION_REFRESH = "com.omkar.latchgate.widget.REFRESH"
private const val ACTION_TOGGLE_PAUSE = "com.omkar.latchgate.widget.TOGGLE_PAUSE"
private const val ACTION_FOCUS_TOGGLE = "com.omkar.latchgate.widget.FOCUS_TOGGLE"
private const val EXTRA_HABIT_ID = "habit_id"

private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val lastWidgetActionMs = AtomicLong(0L)

object WidgetUpdater {
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = widgetIds(appContext, manager)
        if (ids.none { it.isNotEmpty() }) return
        widgetScope.launch { pushAll(appContext, manager, ids) }
    }

    internal suspend fun refreshNow(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = widgetIds(appContext, manager)
        if (ids.none { it.isNotEmpty() }) return
        pushAll(appContext, manager, ids)
    }

    private fun widgetIds(ctx: Context, mgr: AppWidgetManager): List<IntArray> = listOf(
        mgr.getAppWidgetIds(ComponentName(ctx, ProgressWidget::class.java)),
        mgr.getAppWidgetIds(ComponentName(ctx, ChecklistWidget::class.java)),
        mgr.getAppWidgetIds(ComponentName(ctx, FocusTimerWidget::class.java)),
        mgr.getAppWidgetIds(ComponentName(ctx, ShieldStatusWidget::class.java)),
        mgr.getAppWidgetIds(ComponentName(ctx, HabitCalendarWidget::class.java)),
        mgr.getAppWidgetIds(ComponentName(ctx, PassWalletWidget::class.java))
    )

    private suspend fun pushAll(ctx: Context, mgr: AppWidgetManager, ids: List<IntArray>) {
        val s = loadSnapshot(ctx)
        ids[0].forEach { id -> runCatching { mgr.updateAppWidget(id, buildProgressViews(ctx, s)) } }
        ids[1].forEach { id -> runCatching { mgr.updateAppWidget(id, buildChecklistViews(ctx, s)) } }
        ids[2].forEach { id -> runCatching { mgr.updateAppWidget(id, buildFocusViews(ctx, s)) } }
        ids[3].forEach { id -> runCatching { mgr.updateAppWidget(id, buildShieldViews(ctx, s)) } }
        ids[4].forEach { id -> runCatching { mgr.updateAppWidget(id, buildCalendarViews(ctx, s)) } }
        ids[5].forEach { id -> runCatching { mgr.updateAppWidget(id, buildWalletViews(ctx, s)) } }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        return try {
            val app = context.applicationContext as LatchApp
            val repo = app.repository.await()
            val today = LocalDate.now()
            val nowDt = LocalDateTime.now()
            val start = dayStart(today)
            repo.dao.reset(start)
            val prefs = repo.preferences.first()
            val privacy = prefs.on("widgetPrivacy")
            val habits = repo.dao.allHabits()
            val scheduled = habits.filter { scheduledOn(it.daysMask, today) }
            val done = scheduled.count { it.isCompletedToday }
            val passes = repo.dao.passCount()
            val minutes = repo.dao.minuteCount()
            val rewardDays = repo.dao.earnedLedger().map {
                Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
            }
            val comps = repo.dao.completionsSinceList(today.minusWeeks(11).toString())
            val habitDays = comps.mapNotNull { parseDateKey(it.dateKey) }
            val heatmapCounts = habitDays.groupingBy { it }.eachCount()
            val maxDayCount = heatmapCounts.values.maxOrNull()?.coerceAtLeast(1) ?: 1
            val streak = computeGlobalStreak((rewardDays + habitDays).toSet(), today)

            val datesByHabit = comps.mapNotNull { c -> parseDateKey(c.dateKey)?.let { c.habitId to it } }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, list) -> list.toSet() }
            val consistency = computeOverallConsistencyPercent(
                habits.map { HabitConsistencyInput(it.daysMask, datesByHabit[it.id].orEmpty()) },
                today, 7
            )

            val rules = repo.dao.allRules()
            val activeRule = rules.firstOrNull { it.remaining(context) > 0L }
            val activeSession = activeRule?.let { r ->
                val leftMin = ((r.remaining(context) + 59_999L) / 60_000L).coerceAtLeast(1L)
                if (privacy) "Session · ${leftMin}m" else "${r.appName} · ${leftMin}m"
            }

            val activeSchedule = prefs.routines().firstOrNull { it.enabled && it.active(nowDt) }?.name

            val now = System.currentTimeMillis()
            val pomo = prefs.pomodoro()
            val quickEnd = prefs.number("end")
            val focusText: String?
            val focusPhase: String
            val focusTime: String
            val focusCycle: String
            val focusBtn: String
            val canToggle: Boolean

            when {
                pomo.isActive -> {
                    val remMs = pomo.remainingMillis(now)
                    val s = (remMs + 999L) / 1000L
                    val m = ((remMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                    focusText = if (pomo.isPaused) "Paused · ${m}m"
                        else if (pomo.phase == FocusPhase.FOCUS) "Focus · ${m}m left"
                        else "Break · ${m}m left"
                    focusPhase = when (pomo.phase) {
                        FocusPhase.FOCUS -> if (pomo.isPaused) "PAUSED" else "FOCUS"
                        FocusPhase.SHORT_BREAK -> "SHORT BREAK"
                        else -> "LONG BREAK"
                    }
                    focusTime = "%02d:%02d".format(s / 60, s % 60)
                    focusCycle = "C${pomo.currentCycle}/${pomo.totalCycles}"
                    focusBtn = if (pomo.isPaused) "Resume" else "Pause"
                    canToggle = true
                }
                quickEnd > now -> {
                    val s = (quickEnd - now + 999L) / 1000L
                    val m = ((quickEnd - now + 59_999L) / 60_000L).coerceAtLeast(1L)
                    focusText = "Focus · ${m}m left"
                    focusPhase = "QUICK FOCUS"
                    focusTime = "%02d:%02d".format(s / 60, s % 60)
                    focusCycle = "1/1"
                    focusBtn = "Open"
                    canToggle = false
                }
                else -> {
                    focusText = null
                    focusPhase = "DEEP FOCUS"
                    focusTime = "Ready"
                    val defMin = prefs.number("pomoFocus").toInt().takeIf { it in 1..180 } ?: 25
                    val defCycles = prefs.number("pomoCycles").toInt().takeIf { it in 1..12 } ?: 4
                    focusCycle = "${defMin}m × $defCycles"
                    focusBtn = "Start"
                    canToggle = true
                }
            }

            WidgetSnapshot(
                locked = false,
                privacyMode = privacy,
                scheduled = scheduled,
                doneCount = done,
                streak = streak,
                consistency7d = consistency,
                heatmapCounts = heatmapCounts,
                maxDayCount = maxDayCount,
                passes = passes,
                minutes = minutes,
                accentArgb = accentArgbFor(prefs),
                paused = prefs.paused,
                monitoring = Signals.running.value,
                activeScheduleName = activeSchedule,
                activeSessionLabel = activeSession,
                focusLabel = focusText,
                focusPhaseText = focusPhase,
                focusTimeText = focusTime,
                focusCycleText = focusCycle,
                focusButtonText = focusBtn,
                focusCanToggle = canToggle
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

private fun openDeepFocusIntent(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_OPEN_DEEP_FOCUS, true)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return PendingIntent.getActivity(
        context, requestCode, intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

private fun actionIntent(context: Context, action: String, requestCode: Int, habitId: Long? = null): PendingIntent {
    val intent = Intent(context, WidgetActionReceiver::class.java).setAction(action)
    if (habitId != null) intent.putExtra(EXTRA_HABIT_ID, habitId)
    return PendingIntent.getBroadcast(
        context, requestCode, intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

private fun drawProgressRingBitmap(context: Context, done: Int, total: Int, streak: Int, accentArgb: Int, locked: Boolean, privacy: Boolean): Bitmap {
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
        locked || privacy || total <= 0 -> 0f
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
        privacy -> "•••"
        total <= 0 -> "Rest"
        else -> "$done/$total"
    }
    val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F5F5F7")
        textSize = sizePx * if (total <= 0 && !locked && !privacy) 0.19f else 0.23f
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (streak > 0 && !locked && !privacy) accentArgb else Color.parseColor("#9999A4")
        textSize = sizePx * 0.10f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(centerText, sizePx / 2f, sizePx * 0.52f, valuePaint)
    canvas.drawText(
        when {
            locked -> "Locked"
            privacy -> "Hidden"
            else -> "${streak}d streak"
        },
        sizePx / 2f, sizePx * 0.67f, subPaint
    )
    return bitmap
}

private fun drawMiniHeatmapBitmap(context: Context, counts: Map<LocalDate, Int>, maxCount: Int, accentArgb: Int, hidden: Boolean): Bitmap {
    val weeks = 10
    val d = context.resources.displayMetrics.density
    val w = (260 * d).toInt().coerceIn(360, 900)
    val h = (110 * d).toInt().coerceIn(140, 380)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val gap = w * 0.015f
    val cellW = (w - gap * (weeks - 1)) / weeks.toFloat()
    val cellH = (h - gap * 6f) / 7f
    val cellSize = minOf(cellW, cellH)
    val totalW = cellSize * weeks + gap * (weeks - 1)
    val totalH = cellSize * 7 + gap * 6
    val offsetX = (w - totalW) / 2f
    val offsetY = (h - totalH) / 2f
    val radius = cellSize * 0.22f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val today = LocalDate.now()
    val startMonday = today.minusDays(((today.dayOfWeek.value - 1) + (weeks - 1) * 7).toLong())

    for (col in 0 until weeks) {
        for (row in 0 until 7) {
            val date = startMonday.plusDays((col * 7 + row).toLong())
            val x = offsetX + col * (cellSize + gap)
            val y = offsetY + row * (cellSize + gap)
            val rect = RectF(x, y, x + cellSize, y + cellSize)
            if (date.isAfter(today)) continue
            val c = if (hidden) 0 else (counts[date] ?: 0)
            paint.color = when {
                c <= 0 -> Color.parseColor("#16161C")
                else -> {
                    val level = (c.toFloat() / maxCount).coerceIn(0.28f, 1f)
                    Color.argb((70 + 185 * level).toInt(), Color.red(accentArgb), Color.green(accentArgb), Color.blue(accentArgb))
                }
            }
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
    }
    return bitmap
}

private fun buildProgressViews(context: Context, s: WidgetSnapshot): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_progress)
    views.setImageViewBitmap(
        R.id.widget_progress_ring,
        drawProgressRingBitmap(context, s.doneCount, s.scheduled.size, s.streak, s.accentArgb, s.locked, s.privacyMode)
    )
    if (s.locked) {
        views.setTextViewText(R.id.widget_progress_passes, "Unlock phone")
        views.setTextColor(R.id.widget_progress_passes, Color.parseColor("#9999A4"))
        views.setTextViewText(R.id.widget_progress_sub, "to view LatchGate")
    } else if (s.privacyMode) {
        views.setTextViewText(R.id.widget_progress_passes, "Privacy mode")
        views.setTextColor(R.id.widget_progress_passes, Color.parseColor("#9999A4"))
        views.setTextViewText(R.id.widget_progress_sub, "Tap to open")
    } else {
        views.setTextViewText(R.id.widget_progress_passes, "${s.passes}p · ${s.minutes}m")
        views.setTextColor(R.id.widget_progress_passes, s.accentArgb)
        views.setTextViewText(R.id.widget_progress_sub, s.focusLabel ?: "Tap to open")
    }
    views.setOnClickPendingIntent(R.id.widget_progress_root, openAppIntent(context, "Today", 1001))
    views.setOnClickPendingIntent(R.id.widget_progress_refresh, actionIntent(context, ACTION_REFRESH, 1002))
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
    views.setOnClickPendingIntent(R.id.widget_check_refresh, actionIntent(context, ACTION_REFRESH, 2002))

    if (s.locked || s.privacyMode) {
        views.setTextViewText(R.id.widget_check_count, "—")
        views.setTextViewText(R.id.widget_check_passes, if (s.locked) "Locked" else "Hidden")
        views.setTextColor(R.id.widget_check_passes, Color.parseColor("#9999A4"))
        views.setViewVisibility(R.id.widget_check_empty, View.VISIBLE)
        views.setTextViewText(
            R.id.widget_check_empty,
            if (s.locked) "Unlock phone to view LatchGate" else "Privacy mode on · Tap to open"
        )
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
                    actionIntent(context, ACTION_COMPLETE_HABIT, 2200 + i, h.id)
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

private fun buildFocusViews(context: Context, s: WidgetSnapshot): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_focus)
    views.setOnClickPendingIntent(R.id.widget_focus_root, openDeepFocusIntent(context, 3001))
    if (s.locked) {
        views.setTextViewText(R.id.widget_focus_phase, "DEEP FOCUS")
        views.setTextViewText(R.id.widget_focus_time, "Locked")
        views.setTextViewText(R.id.widget_focus_cycle, "")
        views.setTextViewText(R.id.widget_focus_action, "Open")
        views.setTextColor(R.id.widget_focus_action, Color.parseColor("#9999A4"))
        views.setOnClickPendingIntent(R.id.widget_focus_action, openDeepFocusIntent(context, 3002))
        return views
    }
    views.setTextViewText(R.id.widget_focus_phase, s.focusPhaseText)
    views.setTextViewText(R.id.widget_focus_time, if (s.privacyMode && s.focusTimeText != "Ready") "Active" else s.focusTimeText)
    views.setTextViewText(R.id.widget_focus_cycle, if (s.privacyMode) "" else s.focusCycleText)
    views.setTextViewText(R.id.widget_focus_action, s.focusButtonText)
    views.setTextColor(R.id.widget_focus_action, s.accentArgb)
    views.setOnClickPendingIntent(
        R.id.widget_focus_action,
        if (s.focusCanToggle) actionIntent(context, ACTION_FOCUS_TOGGLE, 3003) else openDeepFocusIntent(context, 3002)
    )
    return views
}

private fun buildShieldViews(context: Context, s: WidgetSnapshot): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_shield)
    views.setOnClickPendingIntent(R.id.widget_shield_root, openAppIntent(context, "Shields", 4001))
    if (s.locked) {
        views.setTextViewText(R.id.widget_shield_status, "Shields")
        views.setTextColor(R.id.widget_shield_status, Color.parseColor("#9999A4"))
        views.setTextViewText(R.id.widget_shield_sub, "Unlock phone")
        views.setTextViewText(R.id.widget_shield_toggle, "Open")
        views.setTextColor(R.id.widget_shield_toggle, Color.parseColor("#9999A4"))
        views.setOnClickPendingIntent(R.id.widget_shield_toggle, openAppIntent(context, "Shields", 4002))
        return views
    }
    val statusText = when {
        s.paused -> "Paused"
        s.monitoring -> "Active"
        else -> "Ready"
    }
    val statusColor = when {
        s.paused -> Color.parseColor("#F59E0B")
        s.monitoring -> s.accentArgb
        else -> Color.parseColor("#F5F5F7")
    }
    views.setTextViewText(R.id.widget_shield_status, statusText)
    views.setTextColor(R.id.widget_shield_status, statusColor)
    views.setTextViewText(
        R.id.widget_shield_sub,
        when {
            s.privacyMode -> "Shield status"
            s.activeScheduleName != null -> s.activeScheduleName
            else -> "No active schedule"
        }
    )
    views.setTextViewText(R.id.widget_shield_toggle, if (s.paused) "Resume" else "Pause")
    views.setTextColor(R.id.widget_shield_toggle, if (s.paused) Color.parseColor("#F59E0B") else s.accentArgb)
    views.setOnClickPendingIntent(R.id.widget_shield_toggle, actionIntent(context, ACTION_TOGGLE_PAUSE, 4003))
    return views
}

private fun buildCalendarViews(context: Context, s: WidgetSnapshot): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_calendar)
    views.setOnClickPendingIntent(R.id.widget_calendar_root, openAppIntent(context, "Insights", 5001))
    val hidden = s.locked || s.privacyMode
    views.setImageViewBitmap(
        R.id.widget_cal_heatmap,
        drawMiniHeatmapBitmap(context, s.heatmapCounts, s.maxDayCount, s.accentArgb, hidden)
    )
    if (s.locked) {
        views.setTextViewText(R.id.widget_cal_meta, "Locked")
        views.setTextColor(R.id.widget_cal_meta, Color.parseColor("#9999A4"))
        views.setTextViewText(R.id.widget_cal_footer, "Unlock phone to view LatchGate")
    } else if (s.privacyMode) {
        views.setTextViewText(R.id.widget_cal_meta, "Hidden")
        views.setTextColor(R.id.widget_cal_meta, Color.parseColor("#9999A4"))
        views.setTextViewText(R.id.widget_cal_footer, "Privacy mode on · Tap to open")
    } else {
        views.setTextViewText(R.id.widget_cal_meta, "${s.streak}d · ${s.consistency7d}%")
        views.setTextColor(R.id.widget_cal_meta, s.accentArgb)
        views.setTextViewText(R.id.widget_cal_footer, "Last 10 weeks · Tap to open Insights")
    }
    return views
}

private fun buildWalletViews(context: Context, s: WidgetSnapshot): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_wallet)
    views.setOnClickPendingIntent(R.id.widget_wallet_root, openAppIntent(context, "Today", 6001))
    if (s.locked || s.privacyMode) {
        views.setTextViewText(R.id.widget_wallet_passes, "••")
        views.setTextColor(R.id.widget_wallet_passes, Color.parseColor("#9999A4"))
        views.setTextViewText(R.id.widget_wallet_minutes, if (s.locked) "Unlock phone" else "Privacy mode on")
        views.setTextViewText(R.id.widget_wallet_session, "Tap to open")
        return views
    }
    views.setTextViewText(R.id.widget_wallet_passes, s.passes.toString())
    views.setTextColor(R.id.widget_wallet_passes, s.accentArgb)
    views.setTextViewText(
        R.id.widget_wallet_minutes,
        "${if (s.passes == 1) "Pass" else "Passes"} · ${s.minutes} min"
    )
    views.setTextViewText(R.id.widget_wallet_session, s.activeSessionLabel ?: "No active pass")
    return views
}

class ProgressWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = WidgetUpdater.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) = WidgetUpdater.refresh(context)
}

class ChecklistWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = WidgetUpdater.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) = WidgetUpdater.refresh(context)
}

class FocusTimerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = WidgetUpdater.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) = WidgetUpdater.refresh(context)
}

class ShieldStatusWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = WidgetUpdater.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) = WidgetUpdater.refresh(context)
}

class HabitCalendarWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = WidgetUpdater.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) = WidgetUpdater.refresh(context)
}

class PassWalletWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = WidgetUpdater.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) = WidgetUpdater.refresh(context)
}

/** Non-exported receiver handling explicit immutable PendingIntents from LatchGate widgets only. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val now = System.currentTimeMillis()
        // Prevent accidental duplicate taps inside 600ms.
        val prev = lastWidgetActionMs.get()
        if (action != ACTION_REFRESH && now - prev < 600L) return
        lastWidgetActionMs.set(now)

        val pending = goAsync()
        widgetScope.launch {
            try {
                val app = context.applicationContext as LatchApp
                val repo = app.repository.await()
                when (action) {
                    ACTION_COMPLETE_HABIT -> {
                        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, 0L)
                        if (habitId > 0L) {
                            val habit = repo.dao.byId(habitId)
                            if (habit != null && habit.category in listOf(Category.MANUAL, Category.HEALTH, Category.DEV_CUSTOM)) {
                                repo.dao.advance(habitId, null, dayStart())
                                repo.syncReminders()
                            }
                        }
                    }
                    ACTION_TOGGLE_PAUSE -> {
                        repo.update { it.copy(paused = !it.paused) }
                        TileSync.refresh(context.applicationContext)
                    }
                    ACTION_FOCUS_TOGGLE -> {
                        val prefs = repo.preferences.first()
                        val pomo = prefs.pomodoro()
                        if (pomo.isActive) {
                            repo.togglePomodoroPause(context.applicationContext)
                        } else {
                            val defFocus = prefs.number("pomoFocus").toInt().takeIf { it in 1..180 } ?: 25
                            val defShort = prefs.number("pomoShort").toInt().takeIf { it in 1..60 } ?: 5
                            val defLong = prefs.number("pomoLong").toInt().takeIf { it in 1..90 } ?: 15
                            val defCycles = prefs.number("pomoCycles").toInt().takeIf { it in 1..12 } ?: 4
                            repo.beginPomodoro(context.applicationContext, defFocus, defShort, defLong, defCycles, "Focus session")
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
